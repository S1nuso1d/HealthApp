from concurrent.futures import ThreadPoolExecutor
from threading import Barrier

import sqlalchemy as sa
from alembic import command
from alembic.config import Config
from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.security import create_access_token
from app.db.database import Base
from app.models import ActivityRecord, HealthSample, HydrationRecord, MealRecord, SleepRecord, User

T1 = "2026-06-01T10:00:00.123456001Z"
T2 = "2026-06-01T10:00:00.123456002Z"
T3 = "2026-06-01T11:00:00+00:00"
WATER = {"amount_ml": 250, "record_time": T1, "source": "health_connect"}


def headers(user):
    token = create_access_token({"sub": str(user.id)})
    return {"Authorization": f"Bearer {token}"}


def change(**overrides):
    return {
        "op": "upsert",
        "source_type": "health_connect",
        "source_provider": "android",
        "source_application": "com.example.test",
        "record_type": "HydrationRecord",
        "external_id": "test-private-id",
        "modified_at": T1,
        "entity_type": "hydration",
        "data": WATER,
        **overrides,
    }


def delete(item, instant=T2):
    return {k: v for k, v in dict(item, op="delete", modified_at=instant).items()
            if k not in ("data", "source_application")}


def send(client, user, *changes, failures=0):
    response = client.post("/import/batch", headers=headers(user),
                           json={"expected_user_id": user.id, "changes": changes})
    assert response.status_code == 200, response.text
    result = response.json()
    assert len(result["errors"]) == failures
    assert result["applied"] == len(changes) - failures
    assert "private" not in response.text
    return result


def test_change_owner_required_before_any_write(client, test_user, db_session):
    for extra, code in [
        ({}, 422), ({"expected_user_id": True}, 422),
        ({"expected_user_id": test_user.id + 1}, 409),
    ]:
        response = client.post("/import/batch", headers=headers(test_user),
                               json={"changes": [change()], "hydration": [WATER], **extra})
        assert response.status_code == code
        assert "private" not in response.text
    assert db_session.query(HydrationRecord).count() == 0


def test_expected_header_precedes_queue_replay(client, test_user, db_session):
    auth = {**headers(test_user), "Idempotency-Key": "queue-test-key"}
    for owner, code in [(str(test_user.id + 1), 409), ("invalid", 422),
                        (str(test_user.id), 200), (str(test_user.id + 1), 409)]:
        response = client.post("/hydration/", json=WATER,
                               headers={**auth, "X-Expected-User-Id": owner})
        assert response.status_code == code
    assert db_session.query(HydrationRecord).count() == 1


def test_versions_and_tombstones(client, test_user, db_session):
    rows = db_session.query(HydrationRecord)
    original = change()
    updated = change(data={**WATER, "amount_ml": 500}, modified_at=T2,
                     source_application="com.example.other")
    assert send(client, test_user, original, original)["hydration_created"] == 1
    row_id = rows.one().id
    assert send(client, test_user, updated, original)["hydration_created"] == 0
    assert (rows.one().id, rows.one().amount_ml) == (row_id, 500)
    send(client, test_user, delete(updated, T1))
    assert rows.one().amount_ml == 500
    send(client, test_user, delete(updated), delete(updated), original, updated)
    assert rows.count() == 0
    send(client, test_user, change(modified_at=T3))
    assert rows.one().amount_ml == 250
    unknown = change(external_id="another")
    send(client, test_user, delete(unknown), unknown)
    assert rows.count() == 1


def test_invalid_items_are_private_and_retryable(client, test_user, db_session):
    bad = [
        None, change(source_type="manual"), change(source_provider="ios"),
        change(source_application="bad app"), change(external_id=" "),
        change(modified_at="2026-01-01"), change(record_type=""),
        change(data={**WATER, "amount_ml": -1, "notes": "private"}),
        change(data={**WATER, "source": "manual"}), change(data=None),
        change(op="delete"), change(op="other"), change(entity_type="users"),
    ]
    send(client, test_user, *bad, change(), failures=len(bad))
    send(client, test_user, {**delete(change()), "entity_type": "meals"}, failures=1)
    assert db_session.query(HydrationRecord).one().amount_ml == 250


def test_isolation_and_legacy_rows(client, test_user, db_session):
    other = User(email="second@example.com", hashed_password="unused")
    db_session.add(other)
    db_session.commit()
    legacy = client.post("/import/batch", headers=headers(test_user),
                         json={"hydration": [WATER, {**WATER, "source": "manual"}]})
    assert legacy.json()["hydration_created"] == 2
    rows = db_session.query(HydrationRecord)
    before = {row.id: row.source for row in rows}
    send(client, other, change())
    send(client, test_user, change(), change(external_id="second"))
    assert rows.count() == 5
    send(client, test_user, delete(change()), delete(change(external_id="second")))
    assert {r.id: r.source for r in rows.filter_by(user_id=test_user.id)} == before
    assert rows.filter_by(user_id=other.id).one().amount_ml == 250


def test_steps_and_other_entities(client, test_user, db_session):
    steps = change(record_type="StepsDaily", external_id="2026-06-01", entity_type="activities",
                   data=dict(source="health_connect", activity_type="walk", steps=123,
                             duration_minutes=1, start_time=T1, end_time=T3))
    sleep = change(record_type="SleepSessionRecord", entity_type="sleeps",
                   data=dict(source="health_connect", sleep_start=T1, sleep_end=T3))
    meal = change(record_type="NutritionRecord", entity_type="meals",
                  data=dict(source="health_connect", name="test", meal_type="snack", meal_time=T1))
    weight = change(record_type="WeightRecord", entity_type="health_samples",
                    data=dict(source="health_connect", metric="weight_kg", value1=70, recorded_at=T1))
    items = [steps, sleep, meal, weight]
    result = send(client, test_user, *items, {**steps, "external_id": "2026-02-31"},
                  {**steps, "data": {**steps["data"], "steps": None}}, failures=2)
    assert all(result[item["entity_type"] + "_created"] == 1 for item in items)
    send(client, test_user, {**steps, "data": {**steps["data"], "steps": 200}, "modified_at": T2})
    walk = db_session.query(ActivityRecord).one()
    assert (walk.steps, walk.duration_minutes) == (200, 0)
    assert db_session.query(SleepRecord).one().duration_hours == 1
    send(client, test_user, *(delete(item, T3) for item in items))
    for model in (ActivityRecord, SleepRecord, MealRecord, HealthSample):
        assert db_session.query(model).count() == 0


def test_migration_0008(tmp_path, monkeypatch):
    url = f"sqlite:///{tmp_path.as_posix()}/migration.db"
    monkeypatch.setattr(settings, "DATABASE_URL", url)
    config = Config()
    config.set_main_option("script_location", "alembic")
    command.upgrade(config, "head")
    engine = sa.create_engine(url)
    try:
        assert sa.inspect(engine).has_table("health_connect_records")
        command.downgrade(config, "0007_community_lifecycle")
        assert not sa.inspect(engine).has_table("health_connect_records")
        command.upgrade(config, "head")
        inspector = sa.inspect(engine)
        assert inspector.get_unique_constraints("health_connect_records")[0]["column_names"] == [
            "user_id", "source_type", "source_provider", "record_type", "external_id"
        ]
    finally:
        engine.dispose()


def test_concurrent_change_requests(tmp_path):
    from app.api.data_import import import_batch
    from app.schemas.import_schema import ImportBatchRequest
    from fastapi import BackgroundTasks

    engine = sa.create_engine(f"sqlite:///{tmp_path.as_posix()}/parallel.db")
    Base.metadata.create_all(engine)
    with Session(engine) as db:
        db.add(User(id=1, email="race@example.com", hashed_password="unused"))
        db.commit()
    barrier = Barrier(2)

    def run(item):
        with Session(engine, autoflush=False) as db:
            owner = db.get(User, 1)
            request = ImportBatchRequest(expected_user_id=1, changes=[item])
            barrier.wait(timeout=10)
            return import_batch(request, BackgroundTasks(), owner, db)

    try:
        with ThreadPoolExecutor(2) as pool:
            results = list(pool.map(run, [change(), change(modified_at=T2,
                                                           data={**WATER, "amount_ml": 900})]))
        assert all(r.applied == 1 and not r.errors for r in results)
        with Session(engine) as db:
            assert db.query(HydrationRecord).one().amount_ml == 900
    finally:
        engine.dispose()
