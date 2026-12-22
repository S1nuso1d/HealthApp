from __future__ import annotations

import io
import json

import pytest
import requests
from PIL import Image

from app.core.config import settings
from app.llm.llm_client import LLMClient
from app.models.insight import Insight
from app.models.user import User


AI_OPERATIONS = (
    ("POST", "chat"),
    ("POST", "chat/stream"),
    ("GET", "daily-brief"),
    ("GET", "dashboard-hints"),
    ("POST", "explain-insight"),
    ("GET", "proactive-tip"),
    ("POST", "recognize-food"),
    ("POST", "recognize-text-food"),
    ("GET", "recommendations"),
    ("POST", "sleep-summary"),
    ("GET", "status"),
    ("GET", "weekly-brief"),
    ("GET", "workout_plan"),
)
_EXPLAIN_TITLE = "Синтетическое наблюдение: длительность сна"
_FOOD = {"name": "Яблоко", "grams": 100, "calories": 52, "protein": 0.3, "fat": 0.2, "carbs": 14.0}


@pytest.fixture(autouse=True)
def offline_ai(monkeypatch):
    monkeypatch.setattr(settings, "LLM_ENABLED", False)
    monkeypatch.setattr(settings, "AI_FALLBACK_ENABLED", True)

    def unexpected_network(*args, **kwargs):
        pytest.fail("AI HTTP QA must not make any requests-based outbound call")

    monkeypatch.setattr(requests.sessions.Session, "request", unexpected_network)


def _seed_insight(db_session, user_id: int) -> None:
    db_session.add(
        Insight(
            user_id=user_id,
            insight_type="sleep",
            title=_EXPLAIN_TITLE,
            description="Текст наблюдения из тестовой базы.",
            confidence=0.8,
        )
    )
    db_session.commit()


def _png() -> bytes:
    data = io.BytesIO()
    Image.new("RGB", (192, 192), "green").save(data, format="PNG")
    return data.getvalue()


def _json_ok(response):
    assert response.status_code == 200, response.text
    return response.json()


@pytest.mark.parametrize(("method", "path"), AI_OPERATIONS)
def test_ai_operation_requires_auth(client, method, path):
    options = {"json": {}} if method == "POST" else {}
    response = client.request(method, f"/ai/{path}", **options)
    assert response.status_code in {401, 403}, response.text


@pytest.mark.parametrize(
    ("method", "path", "body"),
    [
        ("POST", "chat", {"question": ""}),
        ("POST", "chat/stream", {"question": ""}),
        ("GET", "daily-brief?days=15", None),
        ("GET", "weekly-brief?days=2", None),
        ("POST", "explain-insight", {"insight_title": _EXPLAIN_TITLE, "period_days": 61}),
        ("POST", "recognize-text-food", {}),
        ("POST", "recognize-text-food", {"text": " \t\n"}),
        ("GET", "recommendations?days=0", None),
        ("POST", "sleep-summary", {"sounds": [{"label": "Храп"}]}),
        ("GET", "workout_plan?days=15", None),
    ],
)
def test_ai_operation_rejects_invalid_input(client, auth_headers, method, path, body):
    options = {"json": body} if body is not None else {}
    response = client.request(method, f"/ai/{path}", headers=auth_headers, **options)
    assert response.status_code == 422, response.text


def test_ai_disabled_status_and_enabled_mock(client, auth_headers, monkeypatch):
    status = _json_ok(client.get("/ai/status", headers=auth_headers))
    assert status["llm_enabled"] is False
    assert status["llm_available"] is False
    assert status["fallback_enabled"] is True

    monkeypatch.setattr(settings, "LLM_ENABLED", True)
    monkeypatch.setattr(LLMClient, "check_availability", lambda self: (True, "mock provider ready"))
    status = _json_ok(client.get("/ai/status", headers=auth_headers))
    assert status["llm_enabled"] is True
    assert status["llm_available"] is True
    assert status["message"] == "mock provider ready"


def test_ai_deterministic_routes_with_disabled_llm(client, auth_headers, db_session):
    user = db_session.query(User).one()
    _seed_insight(db_session, user.id)

    for path in ("daily-brief?days=3", "weekly-brief?days=7"):
        brief = _json_ok(client.get(f"/ai/{path}", headers=auth_headers))
        assert brief["source"] == "fallback"
        assert brief["title"] and brief["summary"] and brief["generated_at"]

    explanation = _json_ok(
        client.post("/ai/explain-insight", headers=auth_headers, json={"insight_title": _EXPLAIN_TITLE})
    )
    assert explanation["source"] == "fallback"
    assert explanation["answer"]
    missing = client.post("/ai/explain-insight", headers=auth_headers, json={"insight_title": "Unknown"})
    assert missing.status_code == 404, missing.text

    stream = client.post("/ai/chat/stream", headers=auth_headers, json={"question": "Как у меня со сном?"})
    assert stream.status_code == 200, stream.text
    assert stream.headers["content-type"].startswith("text/plain")
    assert stream.text.strip()

    hints = _json_ok(client.get("/ai/dashboard-hints", headers=auth_headers))["hints"]
    assert isinstance(hints, list)
    assert 1 <= len(hints) <= 3
    assert all(0 < len(hint) <= 72 for hint in hints)

    recommendations = _json_ok(client.get("/ai/recommendations?days=7", headers=auth_headers))
    assert recommendations["period_days"] == 7
    assert 0 <= recommendations["health_score"] <= 100
    assert isinstance(recommendations["recommendations"], list)

    summary = _json_ok(
        client.post(
            "/ai/sleep-summary",
            headers=auth_headers,
            json={"sounds": [{"label": "Храп", "time": "03:00"}, {"label": "Храп", "time": "04:00"}]},
        )
    )
    assert "Храп" in summary["summary"]
    assert "2" in summary["summary"]
    assert summary["generated_at"]


def test_ai_disabled_without_fallback_is_not_reported_as_success(client, auth_headers, db_session, monkeypatch):
    monkeypatch.setattr(settings, "AI_FALLBACK_ENABLED", False)
    _seed_insight(db_session, db_session.query(User).one().id)
    cases = [
        ("GET", "daily-brief", {}),
        ("GET", "weekly-brief", {}),
        ("POST", "chat", {"json": {"question": "Как у меня со сном?"}}),
        ("POST", "chat/stream", {"json": {"question": "Как у меня со сном?"}}),
        ("POST", "explain-insight", {"json": {"insight_title": _EXPLAIN_TITLE}}),
        ("POST", "recognize-text-food", {"json": {"text": "Яблоко"}}),
        ("POST", "recognize-food", {"files": {"image": ("food.png", _png(), "image/png")}}),
    ]
    for method, path, options in cases:
        response = client.request(method, f"/ai/{path}", headers=auth_headers, **options)
        assert response.status_code == 503, (path, response.text)
        assert response.json()["detail"]

    for path in ("workout_plan", "proactive-tip", "dashboard-hints"):
        response = client.get(f"/ai/{path}", headers=auth_headers)
        assert response.status_code == 503, (path, response.text)
        assert response.json()["detail"] == "ИИ временно недоступен"


def test_ai_unexpected_failure_does_not_masquerade_as_unavailability_or_fallback(client, auth_headers, monkeypatch):
    def unexpected_failure(self, **kwargs):
        raise RuntimeError("synthetic application failure")

    monkeypatch.setattr(LLMClient, "generate", unexpected_failure)
    for path in ("workout_plan", "proactive-tip", "dashboard-hints"):
        response = client.get(f"/ai/{path}", headers=auth_headers)
        assert response.status_code == 500, (path, response.text)


def test_ai_mocked_vision_text_and_plan_payloads(client, auth_headers, monkeypatch):
    monkeypatch.setattr(LLMClient, "analyze_image", lambda self, **kwargs: json.dumps({"items": [_FOOD]}))
    monkeypatch.setattr(LLMClient, "generate", lambda self, **kwargs: json.dumps({"items": [_FOOD]}))

    empty = client.post(
        "/ai/recognize-food", headers=auth_headers, files={"image": ("empty.png", b"", "image/png")}
    )
    corrupt = client.post(
        "/ai/recognize-food", headers=auth_headers, files={"image": ("bad.png", b"invalid", "image/png")}
    )
    assert empty.status_code == corrupt.status_code == 400
    image = client.post(
        "/ai/recognize-food", headers=auth_headers, files={"image": ("food.png", _png(), "image/png")}
    )
    typed = client.post("/ai/recognize-text-food", headers=auth_headers, json={"text": "Яблоко 100 г"})
    assert _json_ok(image)["items"] == _json_ok(typed)["items"] == [_FOOD]

    workout = {
        "day_name": "Понедельник",
        "workout_type": "Кардио",
        "title": "Прогулка",
        "duration_minutes": 20,
        "description": "Синтетический ответ провайдера.",
    }
    monkeypatch.setattr(LLMClient, "generate", lambda self, **kwargs: json.dumps({"workouts": [workout]}))
    response = _json_ok(client.get("/ai/workout_plan?days=1", headers=auth_headers))
    assert response["workouts"] == [workout]
    assert response["generated_at"]

    monkeypatch.setattr(LLMClient, "generate", lambda self, **kwargs: "Проветрите комнату перед сном.")
    tip = _json_ok(client.get("/ai/proactive-tip", headers=auth_headers))
    assert tip["tip"] == "Проветрите комнату перед сном."
    assert tip["generated_at"]


def test_chat_success_with_mocked_provider_transport(client, auth_headers, monkeypatch):
    monkeypatch.setattr(settings, "LLM_ENABLED", True)
    monkeypatch.setattr(settings, "LLM_PROVIDER", "ollama")
    monkeypatch.setattr(settings, "LLM_BASE_URL", "http://ai-qa.invalid/api/chat")
    monkeypatch.setattr(settings, "LLM_MODEL_NAME", "synthetic-qa-model")
    monkeypatch.setattr(settings, "LLM_API_KEY", "")
    question = "Какие записи сна есть в тестовом дневнике?"
    answer = "В тестовом дневнике пока нет записей сна."
    sent = []

    def fake_post(url, **kwargs):
        sent.append((url, kwargs["json"], kwargs["headers"], kwargs["timeout"]))
        response = requests.Response()
        response.status_code = 200
        response._content = json.dumps({"message": {"content": answer}}).encode("utf-8")
        return response

    monkeypatch.setattr(requests, "post", fake_post)
    reply = _json_ok(client.post("/ai/chat", headers=auth_headers, json={"question": question}))
    assert reply["answer"] == answer
    assert reply["source"] == "llm"
    assert reply["generated_at"]
    assert len(sent) == 1
    url, payload, headers, timeout = sent[0]
    assert url == "http://ai-qa.invalid/api/chat"
    assert payload["model"] == "synthetic-qa-model"
    assert payload["stream"] is False
    assert payload["messages"][-1] == {"role": "user", "content": question}
    assert "Authorization" not in headers
    assert timeout > 0
