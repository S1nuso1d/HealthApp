from datetime import datetime, timedelta, timezone

from app.core.security import create_access_token
from app.models.health_sample import HealthSample
from app.models.sleep import SleepRecord
from app.models.user import User


def auth(owner):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(owner.id)})}"}


def change(value=800, *, modified="2025-01-03T00:00:00.000000001Z", op="upsert"):
    return {
        "source_type": "health_connect", "source_provider": "android",
        "record_type": "StepsDaily", "external_id": "2025-01-02",
        "modified_at": modified, "entity_type": "health_samples", "op": op,
        "data": None if op == "delete" else {
            "source": "health_connect", "metric": "steps_daily", "value1": value,
            "recorded_at": "2025-01-02T00:00:00Z",
        },
    }


def send(client, owner, *changes, expected=None):
    return client.post("/import/health-connect/v1", headers=auth(owner), json={
        "expected_user_id": owner.id if expected is None else expected,
        "changes": changes,
    })


def test_daily_steps_replay_lower_zero_stale_and_tombstone(client, test_user, db_session):
    first = change()
    assert send(client, test_user, first).json()["health_samples_created"] == 1
    assert send(client, test_user, first).json()["health_samples_created"] == 0
    lower = change(200, modified="2025-01-03T03:00:00.000000002+03:00")
    assert send(client, test_user, lower).json()["errors"] == []
    assert db_session.query(HealthSample).one().value1 == 200
    assert send(client, test_user, first).json()["errors"] == []
    assert db_session.query(HealthSample).one().value1 == 200
    assert send(client, test_user, change(0, modified="2025-01-04T00:00:00Z")).json()["errors"] == []
    assert db_session.query(HealthSample).one().value1 == 0
    deletion = change(modified="2025-01-04T00:00:00Z", op="delete")
    assert send(client, test_user, deletion).json()["errors"] == []
    assert send(client, test_user, lower).json()["errors"] == []
    assert db_session.query(HealthSample).count() == 0


def test_changes_cannot_cross_accounts_or_delete_manual_rows(client, test_user, db_session):
    other = User(email="hc-other@example.com", hashed_password="not-a-real-hash")
    db_session.add(other)
    db_session.commit()
    assert send(client, test_user, change()).status_code == 200
    manual = HealthSample(user_id=other.id, recorded_at=datetime(2025, 1, 2),
                          metric="steps_daily", value1=42, source="manual")
    db_session.add(manual)
    db_session.commit()
    deletion = change(modified="2025-01-04T00:00:00Z", op="delete")
    assert send(client, other, deletion, expected=test_user.id).status_code == 403
    assert send(client, other, deletion).status_code == 200
    assert sorted(row.value1 for row in db_session.query(HealthSample).all()) == [42, 800]


def test_sleep_overlap_does_not_mutate_manual_or_reject_valid_sibling(client, test_user, db_session):
    db_session.add(SleepRecord(user_id=test_user.id, sleep_start=datetime(2025, 1, 2, 1),
                              sleep_end=datetime(2025, 1, 2, 9), duration_hours=8, source="manual"))
    db_session.commit()
    overlap = dict(change(), entity_type="sleeps", record_type="SleepSessionRecord", external_id="sleep-1",
                   data={"source": "health_connect", "sleep_start": "2025-01-02T02:00:00",
                         "sleep_end": "2025-01-02T08:00:00"})
    payload = send(client, test_user, overlap, change()).json()
    assert payload["health_samples_created"] == 1
    assert payload["sleeps_created"] == 0
    assert len(payload["errors"]) == 1
    assert db_session.query(SleepRecord).one().source == "manual"


def test_rejects_artificial_workout_and_null_daily_measurement(client, test_user, db_session):
    fake = dict(change(), entity_type="activities", data={
        "source": "health_connect", "activity_type": "walk", "steps": 800, "duration_minutes": 1,
        "start_time": "2025-01-02T00:00:00", "end_time": "2025-01-02T23:59:59",
    })
    payload = send(client, test_user, fake, change(None)).json()
    assert payload["applied"] == 0
    assert len(payload["errors"]) == 2
    assert db_session.query(HealthSample).count() == 0

def test_daily_date_metric_count_are_enforced(client, test_user, db_session):
    measures = [
        dict(change(), external_id="2025-01-03"),
        dict(change(), record_type="WeightRecord"),
        change("0"),
        dict(change(), data={**change()["data"], "text_value": "wrong-day"}),
    ]
    reply = send(client, test_user, *measures).json()
    assert reply["applied"] == 0
    assert len(reply["errors"]) == 4
    assert db_session.query(HealthSample).count() == 0


def test_local_day_can_be_ahead_of_utc_by_one_day(client, test_user):
    today = datetime.now(timezone.utc).date()

    def sample_for(date):
        day = date.isoformat()
        return dict(change(), external_id=day, data={**change()["data"], "recorded_at": f"{day}T00:00:00Z"})

    result = send(client, test_user, sample_for(today + timedelta(days=1)),
                  sample_for(today + timedelta(days=3))).json()
    assert result["health_samples_created"] == 1
    assert len(result["errors"]) == 1



def test_daily_save_survives_summary_failure_and_replay_retries_summary(
    client, test_user, db_session, monkeypatch
):
    from app.api import data_import
    from app.models.daily_health_summary import DailyHealthSummary

    def fail(*args, **kwargs):
        raise RuntimeError("test analytics outage")

    with monkeypatch.context() as patch:
        patch.setattr(data_import, "rebuild_user_analytics", fail)
        receipt = send(client, test_user, change()).json()
    assert receipt["errors"] == []
    assert len(receipt["warnings"]) == 1
    assert db_session.query(HealthSample).count() == 1

    retry = send(client, test_user, change()).json()
    assert retry["warnings"] == []
    assert retry["health_samples_created"] == 0
    assert db_session.query(DailyHealthSummary).filter_by(user_id=test_user.id).count() == 1



def _weight_change(value=74.0, external_id="weight-1"):
    return {
        "op": "upsert", "source_type": "health_connect", "source_provider": "android",
        "source_application": "com.example.writer", "record_type": "WeightRecord",
        "external_id": external_id, "modified_at": "2025-01-03T00:00:00Z",
        "entity_type": "health_samples",
        "data": {"source": "health_connect", "metric": "weight_kg",
                 "recorded_at": "2025-01-02T08:00:00Z", "value1": value},
    }


def test_one_exact_legacy_health_sample_is_linked_without_duplication(client, test_user, db_session):
    old = HealthSample(user_id=test_user.id, recorded_at=datetime(2025, 1, 2, 8),
                       metric="weight_kg", value1=74.0, source="health_connect")
    db_session.add(old)
    db_session.commit()
    old_id = old.id
    result = send(client, test_user, _weight_change()).json()
    assert result["errors"] == [] and result["health_samples_created"] == 0
    assert db_session.query(HealthSample).count() == 1
    assert db_session.get(HealthSample, old_id).health_connect_id is not None
    assert send(client, test_user, _weight_change()).json()["errors"] == []
    assert db_session.query(HealthSample).count() == 1


def test_conflicting_legacy_sample_is_held_without_new_row(client, test_user, db_session):
    old = HealthSample(user_id=test_user.id, recorded_at=datetime(2025, 1, 2, 8),
                       metric="weight_kg", value1=76.0, source="health_connect")
    db_session.add(old)
    db_session.commit()
    result = send(client, test_user, _weight_change()).json()
    assert result["applied"] == 0 and result["errors"]
    assert db_session.query(HealthSample).count() == 1
    assert old.value1 == 76 and old.health_connect_id is None


def test_ambiguous_legacy_records_are_not_claimed_or_deleted(client, test_user, db_session):
    for _ in range(2):
        db_session.add(HealthSample(user_id=test_user.id, recorded_at=datetime(2025, 1, 2, 8),
                                    metric="weight_kg", value1=74.0, source="health_connect"))
    db_session.commit()
    result = send(client, test_user, _weight_change()).json()
    assert result["applied"] == 0 and result["errors"]
    assert db_session.query(HealthSample).count() == 2
    assert all(row.health_connect_id is None for row in db_session.query(HealthSample))


def test_exact_manual_sample_not_adopted(client, test_user, db_session):
    manual = HealthSample(user_id=test_user.id, recorded_at=datetime(2025, 1, 2, 8),
                          metric="weight_kg", value1=74.0, source="manual")
    db_session.add(manual)
    db_session.commit()
    result = send(client, test_user, _weight_change()).json()
    assert result["applied"] == 0 and result["errors"]
    assert db_session.query(HealthSample).count() == 1
    assert manual.health_connect_id is None and manual.source == "manual"


def test_unique_exact_legacy_sleep_can_be_linked_without_overlap(client, test_user, db_session):
    old = SleepRecord(user_id=test_user.id, sleep_start=datetime(2025, 1, 2, 1),
                      sleep_end=datetime(2025, 1, 2, 9), duration_hours=8, source="health_connect")
    db_session.add(old)
    db_session.commit()
    sample = dict(_weight_change(), record_type="SleepSessionRecord", entity_type="sleeps", external_id="sleep-1",
                  data={"source": "health_connect", "sleep_start": "2025-01-02T01:00:00Z",
                        "sleep_end": "2025-01-02T09:00:00Z"})
    result = send(client, test_user, sample).json()
    assert result["errors"] == [] and result["sleeps_created"] == 0
    assert db_session.query(SleepRecord).count() == 1
    assert old.health_connect_id is not None



def test_historical_meal_updates_and_deletes_both_calendar_days(client, test_user, db_session):
    from app.models.daily_health_summary import DailyHealthSummary

    first = dict(_weight_change(), record_type="NutritionRecord", entity_type="meals", external_id="meal-1",
                 data={"source": "health_connect", "meal_type": "lunch", "name": "QA meal",
                       "meal_time": "2025-01-02T12:00:00Z", "calories": 250})
    assert send(client, test_user, first).json()["errors"] == []
    def summary(day):
        return db_session.query(DailyHealthSummary).filter_by(
            user_id=test_user.id, summary_date=day).one()

    from datetime import date
    assert summary(date(2025, 1, 2)).total_calories == 250
    update = dict(first, modified_at="2025-01-04T00:00:00Z",
                  data={**first["data"], "meal_time": "2025-01-03T12:00:00Z", "calories": 100})
    assert send(client, test_user, update).json()["errors"] == []
    assert summary(date(2025, 1, 2)).total_calories == 0
    assert summary(date(2025, 1, 3)).total_calories == 100
    deletion = dict(update, op="delete", data=None, modified_at="2025-01-05T00:00:00Z")
    assert send(client, test_user, deletion).json()["errors"] == []
    assert summary(date(2025, 1, 3)).total_calories == 0


def test_offset_record_is_stored_in_utc_and_rebuilt_on_utc_day(client, test_user, db_session):
    from app.models.meal import MealRecord
    from app.models.daily_health_summary import DailyHealthSummary
    from datetime import date

    meal = dict(_weight_change(), record_type="NutritionRecord", entity_type="meals", external_id="offset-meal",
                data={"source": "health_connect", "meal_type": "lunch", "name": "QA meal",
                      "meal_time": "2025-01-03T01:00:00+03:00", "calories": 120})
    assert send(client, test_user, meal).json()["errors"] == []
    assert db_session.query(MealRecord).one().meal_time.replace(tzinfo=None) == datetime(2025, 1, 2, 22)
    assert db_session.query(DailyHealthSummary).filter_by(
        user_id=test_user.id, summary_date=date(2025, 1, 2)).one().total_calories == 120


def test_future_health_sample_and_invalid_activity_interval_rejected(client, test_user, db_session):
    from app.models.activity import ActivityRecord
    future = _weight_change()
    future["data"]["recorded_at"] = (datetime.now(timezone.utc) + timedelta(days=2)).isoformat()
    backwards = dict(future, record_type="ExerciseSessionRecord", entity_type="activities", external_id="bad-workout",
                     data={"source": "health_connect", "activity_type": "walk", "duration_minutes": 1,
                           "start_time": "2025-01-02T10:00:00Z", "end_time": "2025-01-02T09:00:00Z"})
    result = send(client, test_user, future, backwards).json()
    assert result["applied"] == 0 and len(result["errors"]) == 2
    assert db_session.query(HealthSample).count() == 0
    assert db_session.query(ActivityRecord).count() == 0


def test_future_modified_version_cannot_poison_external_id(client, test_user, db_session):
    bad = dict(_weight_change(), modified_at=(datetime.now(timezone.utc) + timedelta(days=7)).isoformat())
    assert send(client, test_user, bad).json()["applied"] == 0
    assert send(client, test_user, _weight_change()).json()["health_samples_created"] == 1
    assert db_session.query(HealthSample).one().value1 == 74.0


def test_unrelated_manual_meal_at_same_time_is_not_a_collision(client, test_user, db_session):
    from app.models.meal import MealRecord

    manual = MealRecord(user_id=test_user.id, meal_type="lunch", name="QA tea",
                        meal_time=datetime(2025, 1, 2, 12), calories=20, source="manual")
    db_session.add(manual)
    db_session.commit()
    meal = dict(_weight_change(), record_type="NutritionRecord", entity_type="meals", external_id="hc-lunch",
                data={"source": "health_connect", "meal_type": "lunch", "name": "QA soup",
                      "meal_time": "2025-01-02T12:00:00Z", "calories": 120})
    assert send(client, test_user, meal).json()["meals_created"] == 1
    assert db_session.query(MealRecord).count() == 2
    assert manual.source == "manual" and manual.health_connect_id is None
