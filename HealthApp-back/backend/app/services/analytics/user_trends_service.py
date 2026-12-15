"""Сводные тренды пользователя за период (для аналитики и инсайтов)."""

from __future__ import annotations

import re
from datetime import date, timedelta
from statistics import mean

from sqlalchemy.orm import Session

from app.models.daily_health_summary import DailyHealthSummary
from app.models.profile import UserProfile
from app.schemas.analytics import AnalyticsTrends


_SOURCE_MARKERS = {
    "sleep": ("total_sleep_hours", "sleep_records"),
    "hydration": ("total_water_ml", "hydration_records"),
    "activity": ("total_steps", "activity_records"),
    "nutrition": ("total_calories", "meal_records"),
}
_ALL_SOURCE_MARKERS = (
    "sleep_records", "hydration_records", "meal_records", "activity_records", "state_records",
)
_MARKER_PATTERN = re.compile(
    r"(?:^|;\s*)(" + "|".join(_ALL_SOURCE_MARKERS) + r")\s*=\s*(\d+)(?=;|$)"
)


def _avg(values: list[float]) -> float | None:
    return round(mean(values), 2) if values else None


def _source_counts(row: DailyHealthSummary) -> dict[str, int] | None:
    """Return persisted source counts; None means a legacy row without markers."""
    matches = _MARKER_PATTERN.findall(row.notes or "")
    return {name: int(count) for name, count in matches} if matches else None


def _metric_available(row: DailyHealthSummary, metric: str) -> bool:
    attr, marker = _SOURCE_MARKERS[metric]
    counts = _source_counts(row)
    if counts is not None:
        return counts.get(marker, 0) > 0
    # Legacy summaries predate source markers. Positive values are the only
    # safe fallback because zero cannot be distinguished from missing data.
    value = getattr(row, attr, None)
    return value is not None and float(value) > 0


def _has_any_data(row: DailyHealthSummary) -> bool:
    counts = _source_counts(row)
    if counts is not None:
        return any(count > 0 for count in counts.values())
    if row.total_state_score is not None:
        return True
    return any(_metric_available(row, metric) for metric in _SOURCE_MARKERS)


def _positive_target(value: float | int | None) -> float | None:
    if value is None:
        return None
    target = float(value)
    return target if target > 0 else None


def _collect(group: list[DailyHealthSummary], metric: str) -> list[float]:
    attr, _ = _SOURCE_MARKERS[metric]
    return [
        float(getattr(row, attr))
        for row in group
        if _metric_available(row, metric) and getattr(row, attr, None) is not None
    ]


def compute_user_trends(db: Session, user_id: int, days: int = 7) -> AnalyticsTrends:
    period_days = max(1, int(days))
    end_date = date.today()
    start_date = end_date - timedelta(days=period_days - 1)
    rows = (
        db.query(DailyHealthSummary)
        .filter(
            DailyHealthSummary.user_id == user_id,
            DailyHealthSummary.summary_date >= start_date,
            DailyHealthSummary.summary_date <= end_date,
        )
        .order_by(
            DailyHealthSummary.summary_date.asc(),
            DailyHealthSummary.updated_at.desc().nullslast(),
            DailyHealthSummary.id.desc(),
        )
        .all()
    )

    # Historical databases may contain duplicates for a date. Keep the latest
    # updated row, using the id as a deterministic tie-breaker.
    latest_by_date: dict[date, DailyHealthSummary] = {}
    for row in rows:
        latest_by_date.setdefault(row.summary_date, row)
    summaries = [latest_by_date[day] for day in sorted(latest_by_date)]

    profile = db.query(UserProfile).filter(UserProfile.user_id == user_id).first()
    targets = {
        "sleep": _positive_target(profile.target_sleep_hours if profile else None),
        "hydration": _positive_target(profile.target_water_ml if profile else None),
        "activity": _positive_target(profile.target_steps if profile else None),
        "nutrition": _positive_target(profile.target_daily_calories if profile else None),
    }
    goals_configured = all(value is not None for value in targets.values())

    if not summaries:
        return AnalyticsTrends(days_with_data=0, goal_evaluable_days=0)

    # Compare calendar halves, not arbitrary halves of the rows returned.
    midpoint = start_date + timedelta(days=period_days // 2)
    first_half = [row for row in summaries if row.summary_date < midpoint]
    second_half = [row for row in summaries if row.summary_date >= midpoint]

    sleep_first, sleep_second = _avg(_collect(first_half, "sleep")), _avg(_collect(second_half, "sleep"))
    water_first, water_second = _avg(_collect(first_half, "hydration")), _avg(_collect(second_half, "hydration"))
    steps_first, steps_second = _avg(_collect(first_half, "activity")), _avg(_collect(second_half, "activity"))

    goal_evaluable_days = 0
    goals_met_days = 0
    if goals_configured:
        for row in summaries:
            if not all(_metric_available(row, metric) for metric in _SOURCE_MARKERS):
                continue
            goal_evaluable_days += 1
            if (
                float(row.total_sleep_hours or 0) >= targets["sleep"] * 0.9
                and float(row.total_water_ml or 0) >= targets["hydration"]
                and float(row.total_steps or 0) >= targets["activity"]
                and float(row.total_calories or 0) >= targets["nutrition"] * 0.85
            ):
                goals_met_days += 1

    return AnalyticsTrends(
        avg_sleep_hours=_avg(_collect(summaries, "sleep")),
        avg_water_ml=_avg(_collect(summaries, "hydration")),
        avg_steps=_avg(_collect(summaries, "activity")),
        avg_calories=_avg(_collect(summaries, "nutrition")),
        sleep_delta_vs_prev=round(sleep_second - sleep_first, 2) if sleep_first is not None and sleep_second is not None else None,
        water_delta_vs_prev=round(water_second - water_first, 2) if water_first is not None and water_second is not None else None,
        steps_delta_vs_prev=round(steps_second - steps_first, 2) if steps_first is not None and steps_second is not None else None,
        goals_met_days=goals_met_days,
        goal_evaluable_days=goal_evaluable_days,
        days_with_data=sum(1 for row in summaries if _has_any_data(row)),
    )


def build_trend_insight_candidates(trends: AnalyticsTrends) -> list[dict]:
    """Короткие инсайты по динамике метрик."""
    items: list[dict] = []

    if trends.sleep_delta_vs_prev is not None and trends.sleep_delta_vs_prev <= -0.75:
        items.append({
            "insight_type": "sleep_trend_decline", "category": "sleep",
            "title": "Сон стал короче",
            "description": (
                f"За вторую половину периода сон в среднем на {abs(trends.sleep_delta_vs_prev):.1f} ч "
                "короче, чем в первой. Стоит сдвинуть отбой и снизить кофеин после 16:00."
            ),
            "confidence": 0.76, "severity": "medium", "impact": "negative",
        })
    if trends.water_delta_vs_prev is not None and trends.water_delta_vs_prev <= -400:
        items.append({
            "insight_type": "hydration_trend_decline", "category": "hydration",
            "title": "Вода: спад по неделе",
            "description": (
                f"Средний объём воды снизился примерно на {abs(int(trends.water_delta_vs_prev))} мл "
                "во второй половине периода. Поставьте 2–3 напоминания в дневнике гидратации."
            ),
            "confidence": 0.74, "severity": "medium", "impact": "negative",
        })
    if trends.steps_delta_vs_prev is not None and trends.steps_delta_vs_prev >= 1500:
        items.append({
            "insight_type": "activity_trend_up", "category": "activity",
            "title": "Активность растёт",
            "description": (
                f"Шаги во второй половине периода выше примерно на {int(trends.steps_delta_vs_prev)} "
                "в среднем — хороший импульс, закрепите режим короткими прогулками."
            ),
            "confidence": 0.7, "severity": "low", "impact": "positive",
        })
    if trends.goals_met_days >= 3 and trends.goal_evaluable_days >= 5:
        items.append({
            "insight_type": "goals_consistency", "category": "state",
            "title": "Стабильный прогресс по целям",
            "description": (
                f"За период {trends.goals_met_days} из {trends.goal_evaluable_days} дней, "
                "когда все четыре показателя были доступны, выполнены ключевые цели."
            ),
            "confidence": 0.8, "severity": "low", "impact": "positive",
        })
    return items
