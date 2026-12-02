"""Повторная отправка той же записи (офлайн-очередь) не должна создавать дубль."""

import uuid


def _payload(ml=300):
    return {"amount_ml": ml, "record_time": "2026-05-14T10:00:00"}


def test_same_key_returns_the_same_record_and_creates_no_duplicate(client, auth_headers):
    key = uuid.uuid4().hex
    headers = {**auth_headers, "Idempotency-Key": key}

    first = client.post("/hydration/", json=_payload(), headers=headers)
    second = client.post("/hydration/", json=_payload(), headers=headers)

    assert first.status_code == 200 and second.status_code == 200
    assert second.json()["id"] == first.json()["id"]
    assert second.headers.get("Idempotent-Replay") == "true"
    assert len(client.get("/hydration/history", headers=auth_headers).json()) == 1


def test_different_keys_or_no_key_create_separate_records(client, auth_headers):
    client.post("/hydration/", json=_payload(), headers={**auth_headers, "Idempotency-Key": uuid.uuid4().hex})
    client.post("/hydration/", json=_payload(), headers={**auth_headers, "Idempotency-Key": uuid.uuid4().hex})
    client.post("/hydration/", json=_payload(), headers=auth_headers)
    assert len(client.get("/hydration/history", headers=auth_headers).json()) == 3


def test_a_key_is_private_to_its_user(client, auth_headers):
    from tests.test_resource_isolation import make_user

    other = make_user(client)
    key = uuid.uuid4().hex
    mine = client.post("/hydration/", json=_payload(), headers={**auth_headers, "Idempotency-Key": key})
    theirs = client.post("/hydration/", json=_payload(), headers={**other, "Idempotency-Key": key})
    assert mine.json()["id"] != theirs.json()["id"]


def test_ai_endpoints_are_rate_limited_per_user(client, auth_headers, monkeypatch):
    from app.core.config import settings

    monkeypatch.setattr(settings, "RATE_LIMIT_ENABLED", True)
    from app.core.rate_limit import limiter

    limiter.reset()
    codes = [client.post("/ai/chat", json={"question": "привет"}, headers=auth_headers).status_code for _ in range(62)]
    assert 429 in codes
    limiter.reset()


def test_idempotency_key_conflict_rolls_back_the_new_record(db_session, test_user):
    """Гонка одинаковых ключей не должна оставлять вторую запись без ключа."""
    import json
    from datetime import datetime

    import pytest
    from starlette.requests import Request

    from app.api.idempotency import IdempotencyGuard, IdempotentReplay
    from app.models.hydration import HydrationRecord
    from app.models.idempotency_key import IdempotencyKey
    from app.schemas.hydration import HydrationResponse

    key = uuid.uuid4().hex
    request = Request(
        {
            "type": "http",
            "http_version": "1.1",
            "method": "POST",
            "scheme": "http",
            "path": "/hydration/",
            "raw_path": b"/hydration/",
            "query_string": b"",
            "headers": [(b"idempotency-key", key.encode("ascii"))],
            "server": ("testserver", 80),
            "client": ("testclient", 50000),
        }
    )
    guard = IdempotencyGuard(request, db_session, test_user)

    # Имитируем другой запрос, который успел зафиксировать тот же ключ
    # после начальной проверки в IdempotencyGuard.__init__.
    previous_payload = {
        "id": 999,
        "user_id": test_user.id,
        "amount_ml": 300,
        "record_time": "2026-05-14T10:00:00",
        "source": "manual",
    }
    db_session.add(
        IdempotencyKey(
            user_id=test_user.id,
            key=key,
            scope="/hydration/",
            response_json=json.dumps(previous_payload),
        )
    )
    db_session.commit()

    duplicate = HydrationRecord(
        user_id=test_user.id,
        amount_ml=300,
        record_time=datetime(2026, 5, 14, 10, 0),
        source="manual",
    )
    db_session.add(duplicate)
    db_session.flush()

    with pytest.raises(IdempotentReplay) as replay:
        guard.store(duplicate, HydrationResponse)

    assert replay.value.payload == previous_payload
    assert (
        db_session.query(HydrationRecord)
        .filter(HydrationRecord.user_id == test_user.id)
        .count()
        == 0
    )
