import json
from collections import defaultdict
from datetime import date, datetime, timedelta, timezone
from typing import Any

from sqlalchemy.orm import Session

from app.models.activity import ActivityRecord
from app.models.hydration import HydrationRecord
from app.models.meal import MealRecord
from app.models.sleep import SleepRecord
from app.models.day_tag import DayTag
from app.models.user_state import UserState
from app.services.day_tags_service import excluded_days
from app.services.analytics.group_insights import build_group_insights
from app.services.analytics.stats import MIN_ANALYSIS_DAYS, normalize_bedtime_hour


def safe_mean(values: list[float | int | None]) -> float:
    filtered = [float(v) for v in values if v is not None]
    if not filtered:
        return 0.0
    return sum(filtered) / len(filtered)


def clamp_confidence(value: float) -> float:
    return max(0.0, min(1.0, round(value, 2)))


def normalize_bool(value: Any) -> bool:
    if isinstance(value, bool):
        return value
    if value in (1, "1", "true", "True", "yes", "Yes"):
        return True
    return False


def datetime_to_hour_decimal(dt: datetime | None) -> float | None:
    if dt is None:
        return None
    return dt.hour + dt.minute / 60.0


def build_evidence(metric: str, value: float, unit: str | None = None, note: str | None = None) -> dict:
    return {
        "metric": metric,
        "value": round(float(value), 2),
        "unit": unit,
        "note": note,
    }


def estimate_confidence(
    sample_size_a: int,
    sample_size_b: int,
    effect_size: float,
    effect_threshold: float,
    base: float = 0.55,
) -> float:
    """
    Простая эвристика уверенности:
    - чем больше данных, тем выше confidence
    - чем сильнее эффект относительно порога, тем выше confidence
    """
    sample_score = min((sample_size_a + sample_size_b) / 10.0, 1.0) * 0.25
    if effect_threshold <= 0:
        effect_score = 0.0
    else:
        effect_score = min(abs(effect_size) / effect_threshold, 1.5) * 0.2

    return clamp_confidence(base + sample_score + effect_score)


class CorrelationAnalyzer:
    @staticmethod
    def build_day_rows(
        db: Session,
        user_id: int,
        period_days: int = 14,
    ) -> list[dict]:
        """Дневные строки для анализа: по одной на день, без дней с пометкой «болею/поездка/стресс».

        Строки используют и поиск закономерностей, и «Итоги недели».
        """
        now = datetime.now(timezone.utc)
        # Для статистики нужно достаточно дней: на окне в 7 дней в каждой группе
        # остаётся 1–2 дня, и любой «вывод» — шум. Окно инсайта (window_days) не меняем.
        analysis_days = max(period_days, MIN_ANALYSIS_DAYS)
        period_start = now - timedelta(days=analysis_days)

        sleeps = (
            db.query(SleepRecord)
            .filter(
                SleepRecord.user_id == user_id,
                SleepRecord.sleep_end >= period_start,
            )
            .order_by(SleepRecord.sleep_end.asc())
            .all()
        )

        meals = (
            db.query(MealRecord)
            .filter(
                MealRecord.user_id == user_id,
                MealRecord.meal_time >= period_start,
            )
            .order_by(MealRecord.meal_time.asc())
            .all()
        )

        hydration_records = (
            db.query(HydrationRecord)
            .filter(
                HydrationRecord.user_id == user_id,
                HydrationRecord.record_time >= period_start,
            )
            .order_by(HydrationRecord.record_time.asc())
            .all()
        )

        activities = (
            db.query(ActivityRecord)
            .filter(
                ActivityRecord.user_id == user_id,
                ActivityRecord.start_time >= period_start,
            )
            .order_by(ActivityRecord.start_time.asc())
            .all()
        )

        states = (
            db.query(UserState)
            .filter(
                UserState.user_id == user_id,
                UserState.record_time >= period_start,
            )
            .order_by(UserState.record_time.asc())
            .all()
        )

        # --- Агрегация по дням ---
        daily_sleep: dict[str, dict] = {}
        daily_meals: dict[str, dict] = defaultdict(
            lambda: {
                "total_caffeine_mg": 0.0,
                "late_caffeine": False,
                "late_meal": False,
                "late_meal_count": 0,
                "meal_count": 0,
                "calories": 0.0,
                "protein_g": 0.0,
                "last_meal_hour": None,
            }
        )
        daily_hydration: dict[str, dict] = defaultdict(
            lambda: {
                "hydration_ml": 0.0,
                "water_only_ml": 0.0,
                "late_drink": False,
            }
        )
        daily_activity: dict[str, dict] = defaultdict(
            lambda: {
                "total_duration_minutes": 0,
                "steps": 0,
                "high_evening_activity": False,
                "evening_light_activity": False,
                "activity_count": 0,
                "last_activity_hour": None,
            }
        )
        daily_state: dict[str, dict] = defaultdict(
            lambda: {
                "energy": [],
                "mood": [],
                "stress": [],
                "focus": [],
                "wellbeing": [],
            }
        )

        # Сон
        for s in sleeps:
            if float(s.duration_hours or 0.0) <= 0:
                continue
            day_key = s.sleep_end.date().isoformat()
            daily_sleep[day_key] = {
                "duration_hours": float(s.duration_hours or 0.0),
                "quality_score": float(s.quality_score) if s.quality_score is not None else None,
                # 23:30 и 00:30 — час разницы, а не 23: ночные часы переносим через полночь
                "sleep_start_hour": normalize_bedtime_hour(datetime_to_hour_decimal(s.sleep_start)),
                "sleep_end_hour": datetime_to_hour_decimal(s.sleep_end),
            }

        # Питание
        for m in meals:
            day_key = m.meal_time.date().isoformat()
            daily_meals[day_key]["meal_count"] += 1
            daily_meals[day_key]["total_caffeine_mg"] += float(m.caffeine_mg or 0.0)
            daily_meals[day_key]["calories"] += float(m.calories or 0.0)
            daily_meals[day_key]["protein_g"] += float(m.protein_g or 0.0)
            meal_hour = datetime_to_hour_decimal(m.meal_time)
            prev_hour = daily_meals[day_key]["last_meal_hour"]
            if meal_hour is not None and (prev_hour is None or meal_hour > prev_hour):
                daily_meals[day_key]["last_meal_hour"] = meal_hour

            is_late_caffeine = False
            if float(m.caffeine_mg or 0.0) >= 30:
                if m.meal_time.hour >= 16:
                    is_late_caffeine = True
                if m.minutes_before_sleep is not None and m.minutes_before_sleep < 360:
                    is_late_caffeine = True

            if is_late_caffeine:
                daily_meals[day_key]["late_caffeine"] = True

            is_late_meal = normalize_bool(getattr(m, "is_late_meal", False))
            if m.minutes_before_sleep is not None and m.minutes_before_sleep < 120:
                is_late_meal = True

            if is_late_meal:
                daily_meals[day_key]["late_meal"] = True
                daily_meals[day_key]["late_meal_count"] += 1

        # Гидратация
        for h in hydration_records:
            day_key = h.record_time.date().isoformat()
            hydration_factor = float(h.hydration_factor) if h.hydration_factor is not None else 1.0
            effective_ml = float(h.amount_ml or 0.0) * hydration_factor

            daily_hydration[day_key]["hydration_ml"] += effective_ml

            if (h.drink_type or "").lower() == "water":
                daily_hydration[day_key]["water_only_ml"] += float(h.amount_ml or 0.0)

            if normalize_bool(getattr(h, "is_late_drink", False)) or h.record_time.hour >= 21:
                daily_hydration[day_key]["late_drink"] = True

        # Активность
        for a in activities:
            day_key = a.start_time.date().isoformat()
            daily_activity[day_key]["activity_count"] += 1
            daily_activity[day_key]["total_duration_minutes"] += int(a.duration_minutes or 0)
            daily_activity[day_key]["steps"] += int(a.steps or 0)

            start_hour = a.start_time.hour if a.start_time is not None else None
            if start_hour is not None:
                prev_act = daily_activity[day_key]["last_activity_hour"]
                if prev_act is None or start_hour > prev_act:
                    daily_activity[day_key]["last_activity_hour"] = start_hour

            intensity = (a.intensity or "").lower()
            is_high_evening = False
            if normalize_bool(getattr(a, "is_evening_activity", False)) and intensity == "high":
                is_high_evening = True
            if a.minutes_before_sleep is not None and a.minutes_before_sleep < 180 and intensity == "high":
                is_high_evening = True
            if start_hour is not None and start_hour >= 18 and intensity == "high":
                is_high_evening = True
            if is_high_evening:
                daily_activity[day_key]["high_evening_activity"] = True
            elif start_hour is not None and start_hour >= 18:
                daily_activity[day_key]["evening_light_activity"] = True

        # Субъективное состояние
        for st in states:
            day_key = st.record_time.date().isoformat()
            if st.energy is not None:
                daily_state[day_key]["energy"].append(float(st.energy))
            if st.mood is not None:
                daily_state[day_key]["mood"].append(float(st.mood))
            if st.stress is not None:
                daily_state[day_key]["stress"].append(float(st.stress))
            if st.focus is not None:
                daily_state[day_key]["focus"].append(float(st.focus))

            wellbeing_value = getattr(st, "wellbeing", None)
            if wellbeing_value is not None:
                daily_state[day_key]["wellbeing"].append(float(wellbeing_value))

        # Нормализованные дневные таблицы
        all_days = sorted(
            set(daily_sleep.keys())
            | set(daily_meals.keys())
            | set(daily_hydration.keys())
            | set(daily_activity.keys())
            | set(daily_state.keys())
        )

        # Дни с пометкой «болею / в поездке / стресс» не должны искажать закономерности
        tagged = {
            t.day
            for t in db.query(DayTag)
            .filter(DayTag.user_id == user_id, DayTag.day >= period_start.date())
            .all()
        }
        if tagged:
            skip = {d.isoformat() for d in excluded_days(tagged)}
            all_days = [d for d in all_days if d not in skip]

        day_rows: list[dict] = []
        for day_key in all_days:
            sleep_data = daily_sleep.get(day_key, {})
            meal_data = daily_meals.get(day_key, {})
            hydration_data = daily_hydration.get(day_key, {})
            activity_data = daily_activity.get(day_key, {})
            state_data = daily_state.get(day_key, {})
            next_key = (date.fromisoformat(day_key) + timedelta(days=1)).isoformat()
            next_sleep = daily_sleep.get(next_key)
            if next_sleep is not None and float(next_sleep.get("duration_hours") or 0.0) <= 0:
                next_sleep = None

            row = {
                "day": day_key,
                # None = за этот день нет записи сна (раньше подставлялся 0 часов)
                "sleep_duration": sleep_data.get("duration_hours"),
                "sleep_quality": sleep_data.get("quality_score"),
                "sleep_start_hour": sleep_data.get("sleep_start_hour"),
                # Сон, закончившийся на следующее утро: именно он зависит от вечерних привычек
                "next_sleep_duration": next_sleep.get("duration_hours") if next_sleep else None,
                "next_sleep_quality": next_sleep.get("quality_score") if next_sleep else None,
                "next_sleep_start_hour": next_sleep.get("sleep_start_hour") if next_sleep else None,
                "late_caffeine": meal_data.get("late_caffeine", False),
                "total_caffeine_mg": meal_data.get("total_caffeine_mg", 0.0),
                "late_meal": meal_data.get("late_meal", False),
                "late_meal_count": meal_data.get("late_meal_count", 0),
                "meal_count": meal_data.get("meal_count", 0),
                "calories": meal_data.get("calories", 0.0),
                "protein_g": meal_data.get("protein_g", 0.0),
                "last_meal_hour": meal_data.get("last_meal_hour"),
                "hydration_ml": hydration_data.get("hydration_ml", 0.0),
                "water_only_ml": hydration_data.get("water_only_ml", 0.0),
                "late_drink": hydration_data.get("late_drink", False),
                "activity_minutes": activity_data.get("total_duration_minutes", 0),
                "steps": activity_data.get("steps", 0),
                "high_evening_activity": activity_data.get("high_evening_activity", False),
                "evening_light_activity": activity_data.get("evening_light_activity", False),
                "last_activity_hour": activity_data.get("last_activity_hour"),
                "energy": safe_mean(state_data.get("energy", [])),
                "mood": safe_mean(state_data.get("mood", [])),
                "stress": safe_mean(state_data.get("stress", [])),
                "focus": safe_mean(state_data.get("focus", [])),
                "wellbeing": safe_mean(state_data.get("wellbeing", [])),
            }
            day_rows.append(row)

        return day_rows

    @staticmethod
    def analyze_correlations(
        db: Session,
        user_id: int,
        period_days: int = 14,
    ) -> list[dict]:
        """
        Возвращает список correlation-insights в виде словарей:
        {
            "insight_type": ...,
            "category": "correlation",
            "title": ...,
            "description": ...,
            "confidence": ...,
            "severity": ...,
            "impact": ...,
            "evidence_json": "...",
            "window_days": period_days,
        }
        """
        day_rows = CorrelationAnalyzer.build_day_rows(db, user_id, period_days)
        if len(day_rows) < 4:
            return []

        # Статистически проверенные сравнения «дни с фактором / без» (см. group_insights.py)
        insights: list[dict] = build_group_insights(day_rows, period_days)

        from app.services.analytics.cross_factor_service import discover_cross_factor_insights

        existing_types = {item["insight_type"] for item in insights}
        for extra in discover_cross_factor_insights(day_rows, period_days):
            if extra["insight_type"] not in existing_types:
                insights.append(extra)
                existing_types.add(extra["insight_type"])

        return insights