"""Isolated API regression: nutrition, saved dishes, and a disabled LLM."""
from datetime import datetime
import uuid

from app.core.config import settings
from app.llm.llm_client import LLMClient
from tests.test_resource_isolation import make_user


def meal_payload(**extra):
    return {
        "meal_type": "lunch", "name": "Synthetic nutrition QA", "meal_time": "2026-05-14T12:30:00Z",
        "calories": 0, "protein_g": None, "fat_g": 1.25, "portion_g": 123.45, **extra,
    }


def test_meal_values_and_owner_crud(client, auth_headers):
    other = make_user(client)
    assert client.get("/meal/history").status_code == 401
    created = client.post("/meal/", json=meal_payload(), headers=auth_headers)
    assert created.status_code == 200
    data = created.json()
    assert data["calories"] == 0 and data["protein_g"] is None
    assert data["fat_g"] == 1.25 and data["portion_g"] == 123.45
    path = f"/meal/{data['id']}"
    assert client.get(path, headers=other).status_code == 404
    assert client.put(path, json=meal_payload(), headers=other).status_code == 404
    assert client.delete(path, headers=other).status_code == 404
    for invalid in (-0.1, 10001, "1,5", "NaN"):
        assert client.put(path, json=meal_payload(portion_g=invalid), headers=auth_headers).status_code == 422
    edited = client.put(path, json=meal_payload(portion_g=1.5), headers=auth_headers)
    assert edited.status_code == 200 and edited.json()["portion_g"] == 1.5
    assert client.delete(path, headers=auth_headers).status_code == 200
    assert client.get(path, headers=auth_headers).status_code == 404


def test_meal_replay_creates_only_one_record(client, auth_headers):
    headers = {**auth_headers, "Idempotency-Key": uuid.uuid4().hex}
    one = client.post("/meal/", json=meal_payload(), headers=headers)
    two = client.post("/meal/", json=meal_payload(), headers=headers)
    assert one.status_code == two.status_code == 200
    assert len(client.get("/meal/history", headers=auth_headers).json()) == 1
    assert one.json()["id"] == two.json()["id"]
    assert two.headers.get("Idempotent-Replay") == "true"


def test_saved_dish_validation_and_owner_crud(client, auth_headers):
    other = make_user(client)
    args = {"name": "  Synthetic dish  ", "calories": 0, "protein_g": None, "fat_g": 0.125}
    created = client.post("/meal/saved", json=args, headers=auth_headers)
    assert created.status_code == 200
    data = created.json()
    assert data["name"] == "Synthetic dish" and data["calories"] == 0 and data["protein_g"] is None
    assert data["fat_g"] == 0.125
    path = f"/meal/saved/{data['id']}"
    assert client.get("/meal/saved", headers=other).json() == []
    assert client.put(path, json=args, headers=other).status_code == 404
    assert client.delete(path, headers=other).status_code == 404
    for invalid in ({"name": " "}, {"calories": -1}, {"fat_g": "Infinity"}, {"protein_g": 2001}):
        body = {**args, **invalid}
        assert client.post("/meal/saved", json=body, headers=auth_headers).status_code == 422
        assert client.put(path, json=body, headers=auth_headers).status_code == 422
    update = client.put(path, json={**args, "name": "Updated", "fat_g": 0.25}, headers=auth_headers)
    assert update.status_code == 200 and update.json()["fat_g"] == 0.25
    assert client.delete(path, headers=auth_headers).status_code == 200
    assert client.get("/meal/saved", headers=auth_headers).json() == []


def test_profile_preferences_are_private(client, auth_headers):
    other = make_user(client)
    path = "/profile/me"
    prefs = {"is_vegetarian": True, "has_allergies": True, "allergies_text": "synthetic ingredient"}
    saved = client.put(path, json=prefs, headers=auth_headers)
    assert saved.status_code == 200
    ours = client.get(path, headers=auth_headers).json()
    theirs = client.get(path, headers=other).json()
    assert {key: ours[key] for key in prefs} == prefs
    assert theirs["is_vegetarian"] is not True and theirs["allergies_text"] != prefs["allergies_text"]


def test_plan_explicit_local_fallback_and_disabled_path(client, auth_headers, monkeypatch):
    from app.llm.llm_client import LLMClientError

    def no_network(self, *args, **kwargs):
        raise LLMClientError("simulated offline provider")

    monkeypatch.setattr(LLMClient, "generate", no_network)
    path = "/ai/meal_plan"
    assert client.get(path).status_code == 401
    assert client.get(path, params={"days": 0}, headers=auth_headers).status_code == 422
    assert client.get(path, params={"days": 15}, headers=auth_headers).status_code == 422
    monkeypatch.setattr(settings, "AI_FALLBACK_ENABLED", False)
    unavailable = client.get(path, params={"days": 2}, headers=auth_headers)
    assert unavailable.status_code == 500
    monkeypatch.setattr(settings, "AI_FALLBACK_ENABLED", True)
    fallback = client.get(path, params={"days": 2}, headers=auth_headers)
    assert fallback.status_code == 200
    data = fallback.json()
    assert data["source"] == "fallback" and len(data["days"]) == 2
    assert client.get("/meal/history", headers=auth_headers).json() == []



def test_meal_replay_keys_are_account_and_route_scoped(client, auth_headers):
    other = make_user(client)
    key = uuid.uuid4().hex
    ours = {**auth_headers, "Idempotency-Key": key}
    theirs = {**other, "Idempotency-Key": key}
    water = client.post("/hydration/", json={"amount_ml": 250, "record_time": "2026-05-14T10:00:00"}, headers=ours)
    assert water.status_code == 200
    own_meal = client.post("/meal/", json=meal_payload(), headers=ours)
    other_meal = client.post("/meal/", json=meal_payload(), headers=theirs)
    new_meal = client.post("/meal/", json=meal_payload(), headers={**auth_headers, "Idempotency-Key": uuid.uuid4().hex})
    assert own_meal.status_code == other_meal.status_code == new_meal.status_code == 200
    assert len({own_meal.json()["id"], other_meal.json()["id"], new_meal.json()["id"]}) == 3
    assert client.post("/meal/", json=meal_payload(), headers=theirs).json()["id"] == other_meal.json()["id"]
    assert client.post("/meal/", json=meal_payload(), headers=ours).json()["id"] == own_meal.json()["id"]


def test_meal_replays_after_post_commit_side_effect_fails(client, auth_headers, monkeypatch):
    from app.api import meal

    def broken_analytics(*args, **kwargs):
        raise RuntimeError("controlled failure after the meal commits")

    monkeypatch.setattr(meal, "rebuild_user_analytics", broken_analytics)
    headers = {**auth_headers, "Idempotency-Key": uuid.uuid4().hex}
    from fastapi.testclient import TestClient

    rejecting_client = TestClient(client.app, raise_server_exceptions=False)
    first = rejecting_client.post("/meal/", json=meal_payload(), headers=headers)
    assert first.status_code == 500
    replay = client.post("/meal/", json=meal_payload(), headers=headers)
    assert replay.status_code == 200
    assert replay.headers.get("Idempotent-Replay") == "true"
    history = client.get("/meal/history", headers=auth_headers).json()
    assert [row["id"] for row in history] == [replay.json()["id"]]


def test_meal_receipt_conflict_rolls_back_losing_meal(client, auth_headers, db_session):
    from types import SimpleNamespace
    import pytest
    from app.api.idempotency import IdempotentReplay
    from app.api.meal import _commit_new_meal
    from app.models.idempotency_key import IdempotencyKey
    from app.models.meal import MealRecord

    key = uuid.uuid4().hex
    first = client.post("/meal/", json=meal_payload(), headers={**auth_headers, "Idempotency-Key": key})
    assert first.status_code == 200
    winner = first.json()
    # Deterministically simulate a second request whose initial lookup raced the winning commit.
    stale_guard = SimpleNamespace(user_id=winner["user_id"], key=key, scope="/meal/")
    losing_meal = MealRecord(
        user_id=winner["user_id"], name="must roll back", meal_type="lunch",
        meal_time=datetime.fromisoformat(winner["meal_time"]),
    )
    with pytest.raises(IdempotentReplay) as replay:
        _commit_new_meal(db_session, losing_meal, stale_guard)
    assert replay.value.payload["id"] == winner["id"]
    assert db_session.query(MealRecord).count() == 1
    assert db_session.query(IdempotencyKey).count() == 1


def test_meal_receipt_failure_without_prior_receipt_is_not_success(db_session, test_user, monkeypatch):
    from types import SimpleNamespace
    import pytest
    from sqlalchemy.exc import IntegrityError
    from app.api.meal import _commit_new_meal
    from app.models.idempotency_key import IdempotencyKey
    from app.models.meal import MealRecord

    guard = SimpleNamespace(user_id=test_user.id, key=uuid.uuid4().hex, scope="/meal/")
    meal = MealRecord(user_id=guard.user_id, name="must not commit", meal_type="lunch", meal_time=datetime(2026, 5, 14, 12, 30))
    real_flush = db_session.flush

    def fail_receipt_flush(*args, **kwargs):
        if any(isinstance(row, IdempotencyKey) for row in db_session.new):
            raise IntegrityError(None, None, ValueError("controlled failure with no winner"))
        return real_flush(*args, **kwargs)

    monkeypatch.setattr(db_session, "flush", fail_receipt_flush)
    with pytest.raises(IntegrityError):
        _commit_new_meal(db_session, meal, guard)
    assert db_session.query(MealRecord).count() == 0
    assert db_session.query(IdempotencyKey).count() == 0



def test_parallel_meal_writers_commit_only_one_record(tmp_path):
    from concurrent.futures import ThreadPoolExecutor
    from threading import Barrier
    from types import SimpleNamespace
    from sqlalchemy import create_engine
    from sqlalchemy.orm import Session
    from app.api.idempotency import IdempotentReplay
    from app.api.meal import _commit_new_meal
    from app.db.database import Base
    from app.models.idempotency_key import IdempotencyKey
    from app.models.meal import MealRecord
    from app.models.user import User

    engine = create_engine(f"sqlite:///{(tmp_path / 'meal-race.db').as_posix()}")
    try:
        Base.metadata.create_all(engine)
        with Session(engine) as db:
            user = User(email="race@example.com", hashed_password="synthetic-only")
            db.add(user)
            db.commit()
            user_id = user.id
        guard = SimpleNamespace(user_id=user_id, key=uuid.uuid4().hex, scope="/meal/")
        together = Barrier(2)

        def create(name):
            with Session(engine) as db:
                row = MealRecord(user_id=user_id, name=name, meal_type="lunch", meal_time=datetime(2026, 5, 14, 12, 30))
                together.wait(timeout=5)
                try:
                    return ("created", _commit_new_meal(db, row, guard).id)
                except IdempotentReplay as replay:
                    return ("replayed", replay.payload["id"])

        with ThreadPoolExecutor(max_workers=2) as pool:
            outcomes = list(pool.map(create, ("first writer", "second writer")))
        assert {kind for kind, _ in outcomes} == {"created", "replayed"}
        assert len({meal_id for _, meal_id in outcomes}) == 1
        with Session(engine) as db:
            assert db.query(MealRecord).count() == 1
            assert db.query(IdempotencyKey).count() == 1
    finally:
        engine.dispose()
