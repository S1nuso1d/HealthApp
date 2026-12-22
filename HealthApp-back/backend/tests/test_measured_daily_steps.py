from datetime import date, datetime, timedelta

from app.core.security import create_access_token
from app.models.activity import ActivityRecord
from app.models.health_sample import HealthSample
from app.services.analytics.daily_summary_service import DailySummaryService

DAY = date(2025, 1, 2)


def _auth(owner):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(owner.id)})}"}


def _day(client, owner):
    response = client.get("/dashboard/goals-calendar?year=2025&month=1", headers=_auth(owner))
    assert response.status_code == 200
    return next(row for row in response.json()["days"] if row["date"] == DAY.isoformat())


def _measure(client, owner, steps):
    response = client.post("/import/health-connect/v1", headers=_auth(owner), json={
        "expected_user_id": owner.id,
        "changes": [{
            "op": "upsert", "source_type": "health_connect", "source_provider": "android",
            "record_type": "StepsDaily", "external_id": DAY.isoformat(),
            "modified_at": "2025-01-03T00:00:00Z", "entity_type": "health_samples",
            "data": {"source": "health_connect", "metric": "steps_daily",
                     "recorded_at": "2025-01-02T00:00:00Z",
                     "text_value": DAY.isoformat(), "value1": steps},
        }],
    })
    assert response.status_code == 200
    assert response.json()["errors"] == []


def test_measured_zero_replaces_legacy_step_estimate(client, test_user, db_session):
    db_session.add(ActivityRecord(
        user_id=test_user.id, activity_type="walk", source="health_connect",
        start_time=datetime(2025, 1, 2, 0, 1), end_time=datetime(2025, 1, 2, 23, 59),
        duration_minutes=60, steps=900,
    ))
    db_session.commit()
    assert _day(client, test_user)["steps"] == 900
    _measure(client, test_user, 0)
    assert _day(client, test_user)["steps"] == 0
    assert _day(client, test_user)["has_any_data"]
    assert _day(client, test_user)["steps_recorded"]
    assert _day(client, test_user)["steps_observed"]
    assert DailySummaryService.rebuild_summary_for_day(db_session, test_user.id, DAY).total_steps == 0
    assert db_session.query(ActivityRecord).count() == 1


def test_explicit_measurement_without_activity_and_legacy_unlinked_ignored(client, test_user, db_session):
    db_session.add(HealthSample(
        user_id=test_user.id, recorded_at=datetime(2025, 1, 2),
        metric="steps_daily", value1=9999, text_value=DAY.isoformat(), source="health_connect",
    ))
    db_session.commit()
    assert not _day(client, test_user)["has_any_data"]
    _measure(client, test_user, 321)
    assert _day(client, test_user)["steps"] == 321
    assert _day(client, test_user)["has_any_data"]
    assert _day(client, test_user)["steps_recorded"]
    assert _day(client, test_user)["steps_observed"]
    assert DailySummaryService.rebuild_summary_for_day(db_session, test_user.id, DAY).total_steps == 321



def test_deleted_daily_measurement_does_not_resurrect_stale_imported_walk(client, test_user, db_session):
    db_session.add_all([
        ActivityRecord(user_id=test_user.id, activity_type="walk", source="health_connect",
                       start_time=datetime(2025, 1, 2, 0, 1), end_time=datetime(2025, 1, 2, 23, 59),
                       duration_minutes=60, steps=900),
        ActivityRecord(user_id=test_user.id, activity_type="walk", source="manual",
                       start_time=datetime(2025, 1, 2, 12), end_time=datetime(2025, 1, 2, 12, 10),
                       duration_minutes=10, steps=123),
    ])
    db_session.commit()
    _measure(client, test_user, 1000)
    response = client.post("/import/health-connect/v1", headers=_auth(test_user), json={
        "expected_user_id": test_user.id,
        "changes": [{
            "op": "delete", "source_type": "health_connect", "source_provider": "android",
            "record_type": "StepsDaily", "external_id": DAY.isoformat(),
            "modified_at": "2025-01-04T00:00:00Z", "entity_type": "health_samples",
        }],
    })
    assert response.status_code == 200 and not response.json()["errors"]
    assert _day(client, test_user)["steps"] == 123
    assert DailySummaryService.rebuild_summary_for_day(db_session, test_user.id, DAY).total_steps == 123
    assert db_session.query(ActivityRecord).count() == 2


def test_deleted_only_steps_becomes_unrecorded(client, test_user, db_session):
    db_session.add(ActivityRecord(
        user_id=test_user.id, activity_type="walk", source="health_connect",
        start_time=datetime(2025, 1, 2, 0, 1), end_time=datetime(2025, 1, 2, 23, 59),
        duration_minutes=60, steps=900,
    ))
    db_session.commit()
    _measure(client, test_user, 21)
    assert _day(client, test_user)["steps_observed"]
    response = client.post("/import/health-connect/v1", headers=_auth(test_user), json={
        "expected_user_id": test_user.id,
        "changes": [{
            "op": "delete", "source_type": "health_connect", "source_provider": "android",
            "record_type": "StepsDaily", "external_id": DAY.isoformat(),
            "modified_at": "2025-01-04T00:00:00Z", "entity_type": "health_samples",
        }],
    })
    assert response.status_code == 200 and not response.json()["errors"]
    day = _day(client, test_user)
    assert day["steps"] == 0
    assert day["steps_observed"] is False
    assert day["steps_recorded"] is False
    assert db_session.query(ActivityRecord).count() == 1


def test_overview_keeps_measured_zero_separate_from_days_without_steps(client, test_user):
    today = date.today()
    observed = today - timedelta(days=2)
    water_only = today - timedelta(days=1)
    headers = _auth(test_user)
    import_response = client.post("/import/health-connect/v1", headers=headers, json={
        "expected_user_id": test_user.id,
        "changes": [{
            "op": "upsert", "source_type": "health_connect", "source_provider": "android",
            "record_type": "StepsDaily", "external_id": observed.isoformat(),
            "modified_at": f"{water_only}T00:00:00Z", "entity_type": "health_samples",
            "data": {"source": "health_connect", "metric": "steps_daily",
                     "recorded_at": f"{observed}T00:00:00Z", "value1": 0},
        }],
    })
    assert import_response.status_code == 200 and not import_response.json()["errors"]
    water = client.post("/hydration/", headers=headers, json={
        "amount_ml": 250, "record_time": f"{water_only}T12:00:00",
    })
    assert water.status_code == 200
    overview = client.get("/analytics/overview?days=7", headers=headers)
    assert overview.status_code == 200
    assert overview.json()["trends"]["avg_steps"] == 0
    assert overview.json()["trends"]["avg_water_ml"] == 250

    positive = today - timedelta(days=3)
    response = client.post("/import/health-connect/v1", headers=headers, json={
        "expected_user_id": test_user.id,
        "changes": [{
            "op": "upsert", "source_type": "health_connect", "source_provider": "android",
            "record_type": "StepsDaily", "external_id": positive.isoformat(),
            "modified_at": f"{water_only}T00:00:00Z", "entity_type": "health_samples",
            "data": {"source": "health_connect", "metric": "steps_daily",
                     "recorded_at": f"{positive}T00:00:00Z", "value1": 600},
        }],
    })
    assert response.status_code == 200 and not response.json()["errors"]
    overview = client.get("/analytics/overview?days=7", headers=headers)
    assert overview.status_code == 200
    assert overview.json()["trends"]["avg_steps"] == 300
