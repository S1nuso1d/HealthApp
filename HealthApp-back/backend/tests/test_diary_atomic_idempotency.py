from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from functools import wraps
from threading import Barrier

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, event
from sqlalchemy.orm import sessionmaker

from app.api.idempotency import IdempotencyGuard
from app.core.security import create_access_token
from app.db.database import Base, get_db
from app.main import app
from app.models.activity import ActivityRecord
from app.models.hydration import HydrationRecord
from app.models.idempotency_key import IdempotencyKey
from app.models.sleep import SleepRecord
from app.models.user import User


KINDS = [("/activity/", ActivityRecord), ("/hydration/", HydrationRecord), ("/sleep/", SleepRecord)]


def _payload(route):
    end = datetime.now().replace(microsecond=0) - timedelta(minutes=5)
    if route == "/sleep/":
        return {"sleep_start": (end - timedelta(hours=8)).isoformat(), "sleep_end": end.isoformat()}
    if route == "/hydration/":
        return {"amount_ml": 250, "record_time": end.isoformat()}
    return {
        "activity_type": "walk", "start_time": (end - timedelta(minutes=20)).isoformat(),
        "end_time": end.isoformat(), "duration_minutes": 20,
    }


def _headers(user_id):
    return {
        "Authorization": "Bearer " + create_access_token({"sub": str(user_id)}),
        "Idempotency-Key": "synthetic-atomic-key",
    }


@pytest.mark.parametrize("route, model", KINDS)
def test_receipt_write_failure_rolls_back_record_and_retry_creates_once(client, db_session, test_user, route, model):
    headers = _headers(test_user.id)
    payload = _payload(route)

    def fail_receipt(*args):
        raise RuntimeError("synthetic receipt-write failure")

    event.listen(IdempotencyKey, "before_insert", fail_receipt)
    try:
        failed = TestClient(app, raise_server_exceptions=False).post(route, headers=headers, json=payload)
    finally:
        event.remove(IdempotencyKey, "before_insert", fail_receipt)
    assert failed.status_code == 500
    db_session.rollback()
    assert db_session.query(model).count() == 0
    assert db_session.query(IdempotencyKey).count() == 0

    first = client.post(route, headers=headers, json=payload)
    retry = client.post(route, headers=headers, json=payload)
    assert first.status_code == retry.status_code == 200
    assert first.json() == retry.json()
    assert retry.headers["Idempotent-Replay"] == "true"
    if route == "/sleep/":
        conflict = client.post(route, headers={**headers, "Idempotency-Key": "synthetic-other-key"}, json=payload)
        assert conflict.status_code == 409
        assert "Idempotent-Replay" not in conflict.headers
    assert db_session.query(model).count() == db_session.query(IdempotencyKey).count() == 1


@pytest.mark.parametrize("route, model", KINDS)
def test_simultaneous_same_owner_and_key_returns_same_record_without_duplicate(tmp_path, monkeypatch, route, model):
    engine = create_engine(f"sqlite:///{(tmp_path / 'idempotency.sqlite').as_posix()}", connect_args={"timeout": 12})
    Base.metadata.create_all(engine)
    session = sessionmaker(bind=engine, autoflush=False)
    with session.begin() as db:
        accounts = [User(email=f"atomic-{i}@example.com", hashed_password="fixture") for i in range(2)]
        db.add_all(accounts)
        db.flush()
        user_id, other_id = [user.id for user in accounts]

    def override_db():
        with session() as db:
            yield db

    # Both requests must clear the initial receipt lookup, before either writes.
    rendezvous = Barrier(2, timeout=10)
    init = IdempotencyGuard.__init__

    @wraps(init)
    def synchronized_lookup(self, request, db, current_user):
        init(self, request, db, current_user)
        if current_user.id == user_id:
            rendezvous.wait()

    app.dependency_overrides[get_db] = override_db
    monkeypatch.setattr(IdempotencyGuard, "__init__", synchronized_lookup)
    payload = _payload(route)

    def post(uid):
        return TestClient(app).post(route, headers=_headers(uid), json=payload)

    try:
        with ThreadPoolExecutor(max_workers=2) as pool:
            responses = list(pool.map(post, (user_id, user_id)))
        assert [response.status_code for response in responses] == [200, 200]
        assert responses[0].json() == responses[1].json()
        assert sum(r.headers.get("Idempotent-Replay") == "true" for r in responses) == 1
        other = post(other_id)
        assert other.status_code == 200 and other.json()["id"] != responses[0].json()["id"]
        assert other.json()["user_id"] == other_id
        with session() as db:
            assert db.query(model).count() == db.query(IdempotencyKey).count() == 2
    finally:
        app.dependency_overrides.pop(get_db, None)
        engine.dispose()
