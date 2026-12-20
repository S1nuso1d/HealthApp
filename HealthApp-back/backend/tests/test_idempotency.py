"""Повторная отправка той же записи (офлайн-очередь) не должна создавать дубль."""

import uuid
from datetime import datetime, timezone

from app.llm.health_chat_service import HealthChatService
from app.schemas.ai import AIResponse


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

    monkeypatch.setattr(
        HealthChatService,
        "generate_chat_answer",
        lambda self, **_: AIResponse(
            answer="Тестовый ответ",
            generated_at=datetime.now(timezone.utc),
            source="test",
        ),
    )
    limiter.reset()
    codes = [client.post("/ai/chat", json={"question": "привет"}, headers=auth_headers).status_code for _ in range(62)]
    assert 429 in codes
    limiter.reset()
