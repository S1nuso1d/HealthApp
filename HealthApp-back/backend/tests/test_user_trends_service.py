from datetime import date, datetime, timedelta

from app.models.daily_health_summary import DailyHealthSummary
from app.models.profile import UserProfile
from app.services.analytics.user_trends_service import compute_user_trends


def _add_summary(
    db_session, user_id: int, summary_date: date, *, notes: str | None,
    sleep: float = 0, water: int = 0, steps: int = 0, calories: float = 0,
    updated_at: datetime | None = None,
) -> DailyHealthSummary:
    row = DailyHealthSummary(
        user_id=user_id, summary_date=summary_date, notes=notes,
        total_sleep_hours=sleep, total_water_ml=water, total_steps=steps,
        total_calories=calories, updated_at=updated_at,
    )
    db_session.add(row)
    db_session.commit()
    db_session.refresh(row)
    return row


def _set_all_targets(db_session, user_id: int) -> None:
    profile = db_session.query(UserProfile).filter(UserProfile.user_id == user_id).first()
    if profile is None:
        profile = UserProfile(user_id=user_id)
        db_session.add(profile)
    profile.target_sleep_hours = 8
    profile.target_water_ml = 2500
    profile.target_steps = 10000
    profile.target_daily_calories = 2000
    db_session.commit()


def test_partial_metrics_are_averaged_only_when_their_source_exists(db_session, test_user):
    _add_summary(
        db_session, test_user.id, date.today(),
        notes="sleep_records=1; hydration_records=1", sleep=7.5, water=1200,
    )
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.days_with_data == 1
    assert trends.avg_sleep_hours == 7.5
    assert trends.avg_water_ml == 1200
    assert trends.avg_steps is None
    assert trends.avg_calories is None
    assert trends.goal_evaluable_days == 0
    assert trends.goals_met_days == 0


def test_recorded_zero_is_data_and_can_be_evaluated(db_session, test_user):
    _set_all_targets(db_session, test_user.id)
    _add_summary(
        db_session, test_user.id, date.today(),
        notes="sleep_records=1; hydration_records=1; activity_records=1; meal_records=1",
        sleep=0, water=0, steps=0, calories=0,
    )
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.days_with_data == 1
    assert trends.avg_sleep_hours == 0
    assert trends.avg_water_ml == 0
    assert trends.avg_steps == 0
    assert trends.avg_calories == 0
    assert trends.goal_evaluable_days == 1
    assert trends.goals_met_days == 0


def test_goal_completion_is_not_inferred_without_personal_targets(db_session, test_user):
    _add_summary(
        db_session, test_user.id, date.today(),
        notes="sleep_records=1; hydration_records=1; activity_records=1; meal_records=1",
        sleep=8, water=3000, steps=12000, calories=2200,
    )
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.days_with_data == 1
    assert trends.goal_evaluable_days == 0
    assert trends.goals_met_days == 0


def test_duplicate_daily_summaries_use_the_latest_row(db_session, test_user):
    today = date.today()
    _add_summary(
        db_session, test_user.id, today, notes="sleep_records=1", sleep=6,
        updated_at=datetime(2026, 1, 1, 10, 0),
    )
    _add_summary(
        db_session, test_user.id, today, notes="sleep_records=1", sleep=8,
        updated_at=datetime(2026, 1, 2, 10, 0),
    )
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.days_with_data == 1
    assert trends.avg_sleep_hours == 8


def test_period_comparison_uses_calendar_midpoint_not_row_count(db_session, test_user):
    today = date.today()
    start = today - timedelta(days=6)
    for offset in range(7):
        _add_summary(
            db_session, test_user.id, start + timedelta(days=offset),
            notes="sleep_records=1", sleep=4 if offset < 3 else 8,
        )
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.avg_sleep_hours == 6.29
    assert trends.sleep_delta_vs_prev == 4


def test_legacy_rows_without_markers_keep_positive_value_compatibility(db_session, test_user):
    _add_summary(db_session, test_user.id, date.today(), notes=None, sleep=7)
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.days_with_data == 1
    assert trends.avg_sleep_hours == 7
    assert trends.avg_water_ml is None


def test_no_summaries_returns_empty_trends(db_session, test_user):
    trends = compute_user_trends(db_session, test_user.id, days=7)
    assert trends.days_with_data == 0
    assert trends.avg_sleep_hours is None
    assert trends.goal_evaluable_days == 0
    assert trends.goals_met_days == 0
