from datetime import date, datetime, time, timedelta, timezone

from app.core.security import create_access_token
from app.models.activity import ActivityRecord
from app.models.daily_health_summary import DailyHealthSummary
from app.models.health_connect import HealthConnectRecord
from app.models.health_sample import HealthSample
from app.models.hydration import HydrationRecord
from app.models.meal import MealRecord
from app.models.sleep import SleepRecord
from app.models.user import User


def _overview(client, user, days=4):
    auth = create_access_token({"sub": str(user.id)})
    response = client.get("/analytics/overview", headers={"Authorization": f"Bearer {auth}"}, params={"days": days})
    assert response.status_code == 200
    return response.json()


def _at(day):
    return datetime.combine(day, time(10), tzinfo=timezone.utc)


def _water(user, day, ml):
    return HydrationRecord(user_id=user.id, record_time=_at(day), amount_ml=ml)


def _activity(user, day, duration=20, steps=None, source="manual", activity="walk"):
    start = _at(day)
    return ActivityRecord(
        user_id=user.id, start_time=start, end_time=start + timedelta(minutes=20),
        activity_type=activity, duration_minutes=duration, steps=steps, source=source,
    )


def _meal(user, day, calories):
    return MealRecord(user_id=user.id, meal_time=_at(day), name="Synthetic food", meal_type="lunch", calories=calories)


def _sleep(user, day):
    end = _at(day)
    return SleepRecord(user_id=user.id, sleep_start=end - timedelta(hours=8), sleep_end=end, duration_hours=8)


def _observed_steps(db, user, day, count):
    link = HealthConnectRecord(
        user_id=user.id, source_type="health_connect", source_provider="android",
        record_type="StepsDaily", external_id=day.isoformat(), entity_type="health_samples",
        modified_at="2026-01-01T10:00:00.000000000Z", deleted=False,
    )
    db.add(link)
    db.flush()
    db.add(HealthSample(
        user_id=user.id, health_connect_id=link.id, recorded_at=_at(day), metric="steps_daily",
        value1=count, text_value=day.isoformat(), source="health_connect",
    ))


def _evidence(data):
    coverage = data["trends"]["coverage"]
    return coverage, {row["metric"]: row for row in coverage["metrics"]}


def test_overview_compares_adjacent_completed_windows_and_suppresses_sparse_delta(client, db_session, test_user):
    today = date.today()
    other = User(email="trends-other@example.com", hashed_password="synthetic")
    db_session.add(other)
    db_session.flush()

    def days_ago(n):
        return today - timedelta(days=n)
    db_session.add_all([
        _water(test_user, days_ago(8), 100), _water(test_user, days_ago(5), 300),
        _water(test_user, days_ago(4), 500), _water(test_user, days_ago(1), 700),
        _water(test_user, today, 50), _water(other, days_ago(3), 9999),
        _sleep(test_user, days_ago(1)), _sleep(test_user, days_ago(7)),
        *[DailyHealthSummary(user_id=test_user.id, summary_date=days_ago(n)) for n in range(8)],
    ])
    db_session.commit()
    data = _overview(client, test_user)
    coverage, metrics = _evidence(data)
    assert (coverage["previous_start_date"], coverage["previous_end_date"]) == (days_ago(8).isoformat(), days_ago(5).isoformat())
    assert (coverage["current_start_date"], coverage["current_end_date"]) == (days_ago(4).isoformat(), days_ago(1).isoformat())
    assert coverage["period_days"] == 4 and coverage["min_recorded_days"] == 2
    assert metrics["water_ml"] == dict(metric="water_ml", current_recorded_days=2, previous_recorded_days=2,
                                      current_average=600.0, previous_average=200.0, delta=400.0)
    assert metrics["sleep_hours"]["current_recorded_days"] == 1
    assert metrics["sleep_hours"]["previous_recorded_days"] == 1
    assert metrics["sleep_hours"]["delta"] is data["trends"]["sleep_delta_vs_prev"] is None
    assert data["trends"]["water_delta_vs_prev"] == 400
    assert data["trends"]["avg_water_ml"] == 375  # today and yesterday only in this legacy window
    assert data["meta"]["data_points"] == 2
    assert data["meta"]["has_enough_data"] is False
    assert metrics["steps"]["current_average"] is None


def test_overview_distinguishes_recorded_zero_missing_and_partial_meals(client, db_session, test_user):
    today = date.today()
    a, b, c = [today - timedelta(days=i) for i in (1, 2, 3)]
    db_session.add_all([
        _activity(test_user, a, steps=800),
        _activity(test_user, b, steps=300), _activity(test_user, b, steps=500, activity="Ходьба"),
        _activity(test_user, b, steps=1000, activity="run"),
        _activity(test_user, c, duration=0, steps=None),
        _activity(test_user, c, steps=9999, source="health_connect"),
        _meal(test_user, a, 0), _meal(test_user, b, 400), _meal(test_user, b, None),
        _meal(test_user, c, None),
    ])
    _observed_steps(db_session, test_user, a, 0)
    db_session.commit()
    _, metrics = _evidence(_overview(client, test_user))
    assert metrics["steps"]["current_recorded_days"] == 2
    assert metrics["steps"]["current_average"] == 250
    assert metrics["steps"]["previous_average"] is None
    assert metrics["steps"]["delta"] is None
    assert metrics["activity_minutes"]["current_recorded_days"] == 3
    assert metrics["activity_minutes"]["current_average"] == 26.67
    assert metrics["calories"]["current_recorded_days"] == 1
    assert metrics["calories"]["current_average"] == 0
    assert metrics["calories"]["delta"] is None


def test_completed_windows_follow_utc_not_overview_host_date(monkeypatch, db_session, test_user):
    from app.services.analytics import user_trends_service as service

    class FixedClock(datetime):
        @classmethod
        def now(cls, tz=None):
            return cls(2026, 12, 21, 22, 30, tzinfo=timezone.utc)

    monkeypatch.setattr(service, "datetime", FixedClock)
    trends = service.compute_user_trends(db_session, test_user.id, days=7, overview_end_date=date(2026, 12, 22))
    assert trends.coverage.current_end_date == date(2026, 12, 20)
    assert trends.coverage.current_start_date == date(2026, 12, 14)
    assert trends.coverage.previous_end_date == date(2026, 12, 13)
    assert trends.coverage.min_recorded_days == 4
    assert all(item.current_average is None and item.delta is None for item in trends.coverage.metrics)
    assert service.build_trend_insight_candidates(trends) == []
