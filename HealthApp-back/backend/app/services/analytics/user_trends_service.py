"""Observed diary trends, independent of backfilled daily summary placeholders."""

from __future__ import annotations

from datetime import date, datetime, time, timedelta, timezone
from math import isfinite
from statistics import mean

from sqlalchemy import case, func, or_
from sqlalchemy.orm import Session

from app.models.activity import ActivityRecord
from app.models.hydration import HydrationRecord
from app.models.meal import MealRecord
from app.models.profile import UserProfile
from app.models.sleep import SleepRecord
from app.models.user_state import UserState
from app.schemas.analytics import AnalyticsTrendCoverage, AnalyticsTrends, MetricTrendCoverage
from app.services.observed_steps import observed_steps_by_day


def _rounded(value: float) -> float:
    rounded = round(value, 2)
    return rounded if rounded != 0 else value


def _avg(values: list[float]) -> float | None:
    return _rounded(mean(values)) if values else None


def _day(value) -> date:
    return value if isinstance(value, date) else date.fromisoformat(value)


def _known(value) -> bool:
    return value is not None and isfinite(value) and value >= 0


def _recorded_days(db: Session, user_id: int, first: date, last: date):
    """Aggregate only bounded owner rows; SQL date buckets follow diary UTC boundaries."""
    start = datetime.combine(first, time.min, tzinfo=timezone.utc)
    exclusive_end = datetime.combine(last + timedelta(days=1), time.min, tzinfo=timezone.utc)
    is_postgres = db.get_bind().dialect.name == "postgresql"

    def by_day(owner, stamp, *aggregates):
        utc_day = func.date(func.timezone("UTC", stamp) if is_postgres else stamp)
        return db.query(utc_day, *aggregates).filter(
            owner == user_id, stamp >= start, stamp < exclusive_end,
        ).group_by(utc_day)

    sleep = {
        _day(day): float(hours) for day, hours in by_day(
            SleepRecord.user_id, SleepRecord.sleep_end, func.sum(SleepRecord.duration_hours),
        ) if _known(hours)
    }
    water = {
        _day(day): float(ml) for day, ml in by_day(
            HydrationRecord.user_id, HydrationRecord.record_time,
            func.sum(HydrationRecord.amount_ml * func.coalesce(HydrationRecord.hydration_factor, 1.0)),
        ) if _known(ml)
    }

    # Legacy unlinked HC rows may represent synthetic step walks rather than a workout.
    # Neither their duration nor their steps can be claimed as observed evidence.
    walking = or_(
        func.lower(ActivityRecord.activity_type).in_(("walk", "walking", "ходьба")),
        ActivityRecord.activity_type.in_(("Ходьба", "ХОДЬБА")),  # SQLite lower() is ASCII only
    )
    valid_steps = ActivityRecord.steps >= 0
    activity_rows = by_day(
        ActivityRecord.user_id, ActivityRecord.start_time, func.sum(ActivityRecord.duration_minutes),
        func.max(case((valid_steps & walking, ActivityRecord.steps))),
        func.max(case((valid_steps, ActivityRecord.steps))),
    ).filter(or_(ActivityRecord.source != "health_connect", ActivityRecord.health_connect_id.is_not(None)))
    activity: dict[date, float] = {}
    steps: dict[date, float] = {}
    for value, duration, walk_steps, any_steps in activity_rows:
        day = _day(value)
        if _known(duration):
            activity[day] = float(duration)
        fallback_steps = walk_steps if walk_steps is not None else any_steps
        if _known(fallback_steps):
            steps[day] = float(fallback_steps)
    # A linked Health Connect day aggregate (including a measured zero) is authoritative.
    steps.update({day: float(count) for day, count in observed_steps_by_day(db, user_id, first, last).items()})

    meal_days: set[date] = set()
    calories: dict[date, float] = {}
    for value, meals, known_meals, kcal in by_day(
        MealRecord.user_id, MealRecord.meal_time, func.count(), func.count(MealRecord.calories),
        func.sum(MealRecord.calories),
    ):
        day = _day(value)
        meal_days.add(day)
        # One unknown meal makes the logged daily total incomplete, even with other known meals.
        if meals == known_meals and _known(kcal):
            calories[day] = float(kcal)

    state_days = {_day(value) for (value,) in by_day(UserState.user_id, UserState.record_time)}
    values = {"sleep_hours": sleep, "water_ml": water, "activity_minutes": activity, "steps": steps, "calories": calories}
    return values, meal_days | state_days | sleep.keys() | water.keys() | activity.keys() | steps.keys()


def compute_user_trends(
    db: Session,
    user_id: int,
    days: int = 7,
    *,
    overview_end_date: date | None = None,
) -> AnalyticsTrends:
    # Preserve the overview's today-inclusive window for legacy averages and meta.
    overview_end = overview_end_date or date.today()
    overview_start = overview_end - timedelta(days=days - 1)
    # Do not let an unfinished today drive a comparison against complete days.
    current_end = datetime.now(timezone.utc).date() - timedelta(days=1)
    current_start = current_end - timedelta(days=days - 1)
    previous_end = current_start - timedelta(days=1)
    previous_start = previous_end - timedelta(days=days - 1)
    values, recorded_days = _recorded_days(
        db, user_id, min(previous_start, overview_start), max(current_end, overview_end),
    )
    minimum = max(2, (days + 1) // 2)

    def within(series: dict[date, float], begin: date, end: date) -> list[float]:
        return [v for day, v in series.items() if begin <= day <= end]

    metrics = {}
    averages = {}
    for metric, series in values.items():
        current = within(series, current_start, current_end)
        previous = within(series, previous_start, previous_end)
        current_average, previous_average = _avg(current), _avg(previous)
        delta = _rounded(mean(current) - mean(previous)) if min(len(current), len(previous)) >= minimum else None
        metrics[metric] = MetricTrendCoverage(
            metric=metric, current_recorded_days=len(current), previous_recorded_days=len(previous),
            current_average=current_average, previous_average=previous_average, delta=delta,
        )
        averages[metric] = _avg(within(series, overview_start, overview_end))

    profile = db.query(UserProfile).filter(UserProfile.user_id == user_id).first()
    goals = {
        "water_ml": (profile.target_water_ml if profile else None) or 2500,
        "sleep_hours": ((profile.target_sleep_hours if profile else None) or 8.0) * 0.9,
        "steps": (profile.target_steps if profile else None) or 10_000,
        "calories": ((profile.target_daily_calories if profile else None) or 2200) * 0.85,
    }
    overview_days = {day for day in recorded_days if overview_start <= day <= overview_end}
    goals_met = sum(
        all(day in values[metric] and values[metric][day] >= target for metric, target in goals.items())
        for day in overview_days
    )
    return AnalyticsTrends(
        avg_sleep_hours=averages["sleep_hours"], avg_water_ml=averages["water_ml"],
        avg_steps=averages["steps"], avg_calories=averages["calories"],
        sleep_delta_vs_prev=metrics["sleep_hours"].delta, water_delta_vs_prev=metrics["water_ml"].delta,
        steps_delta_vs_prev=metrics["steps"].delta, goals_met_days=goals_met, days_with_data=len(overview_days),
        coverage=AnalyticsTrendCoverage(
            current_start_date=current_start, current_end_date=current_end,
            previous_start_date=previous_start, previous_end_date=previous_end,
            period_days=days, min_recorded_days=minimum, metrics=list(metrics.values()),
        ),
    )


def build_trend_insight_candidates(trends: AnalyticsTrends) -> list[dict]:
    """Describe sufficiently covered, recorded changes without inferring the cause."""
    items: list[dict] = []
    coverage = trends.coverage
    if coverage is not None:
        thresholds = {
            "sleep_hours": ("sleep_trend_decline", "sleep", "В записях стало меньше сна", "ч", -0.75),
            "water_ml": ("hydration_trend_decline", "hydration", "Учтено меньше жидкости", "мл", -400),
            "steps": ("activity_trend_up", "activity", "В записях стало больше шагов", "шагов", 1500),
        }
        for item in coverage.metrics:
            config = thresholds.get(item.metric)
            if config is None or item.delta is None:
                continue
            code, category, title, unit, threshold = config
            if (threshold < 0 and item.delta > threshold) or (threshold > 0 and item.delta < threshold):
                continue
            observed = min(item.current_recorded_days, item.previous_recorded_days)
            if observed < coverage.min_recorded_days:
                continue
            items.append({
                "insight_type": code,
                "category": category,
                "title": title,
                "description": (
                    f"Среднее по дням с записями за последние {coverage.period_days} полных дней "
                    f"изменилось на {item.delta:+g} {unit} относительно предыдущего такого же периода. "
                    f"Записано дней: {item.current_recorded_days} и {item.previous_recorded_days} соответственно."
                ),
                # Descriptive coverage index, not a medical confidence estimate.
                "confidence": round(0.6 * observed / coverage.period_days, 2),
                "severity": "low",
                "impact": "neutral",
            })

    if trends.goals_met_days >= 3 and trends.days_with_data >= 5:
        items.append({
            "insight_type": "goals_consistency",
            "category": "state",
            "title": "Дни с выполненными целями",
            "description": (
                f"По записям цели выполнены в {trends.goals_met_days} из {trends.days_with_data} дней с данными."
            ),
            "confidence": 0.6,
            "severity": "low",
            "impact": "neutral",
        })

    return items
