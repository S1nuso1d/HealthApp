import json

import pytest
from fastapi import HTTPException

from app.api.ai import get_ai_recommendations
from app.api.analytics import update_saved_recommendation_status
from app.llm.llm_client import LLMClient
from app.models.insight import Insight
from app.models.user import User


def save_insight(db, user, evidence, days=11):
    db.add(Insight(
        user_id=user.id,
        insight_type="low_sleep_duration",
        category="sleep",
        title="Данные сна",
        description="Служебное описание",
        confidence=0.8,
        severity="medium",
        evidence_json=json.dumps(evidence),
        window_days=days,
    ))
    db.commit()


def fetch(db, user, **flags):
    return get_ai_recommendations(
        current_user=user, db=db, days=7,
        include_resolved=flags.get("include_resolved", False),
        use_llm_tips=flags.get("use_llm_tips", False),
    ).recommendations


def test_recommendation_evidence_is_typed_and_no_llm_send(db_session, test_user, monkeypatch):
    def forbidden(*args, **kwargs):
        pytest.fail("Recommendations must not call LLM without feature-specific consent")

    monkeypatch.setattr(LLMClient, "generate", forbidden)
    save_insight(db_session, test_user, [
        {"metric": "average_sleep_hours", "value": 5.25, "unit": "hours",
         "note": "Придуманный диагноз и 99999"},
        {"metric": "made_up", "value": 99999, "unit": "mg", "record_id": 99999},
    ])
    item = next(i for i in fetch(db_session, test_user, use_llm_tips=True) if i.category == "sleep")
    assert item.explanation.window_days == 11
    assert [(n.metric, n.value, n.unit) for n in item.explanation.evidence] == [
        ("average_sleep_hours", 5.25, "hours"),
    ]
    assert "диагноз" not in item.explanation.model_dump_json()
    assert "99999" not in item.explanation.model_dump_json()


def test_refusal_is_owner_scoped_and_not_reactivated(db_session, test_user):
    save_insight(db_session, test_user, [
        {"metric": "average_sleep_hours", "value": 5.0, "unit": "hours"},
    ])
    other = User(email="recommendation-other@example.test", hashed_password="unused")
    db_session.add(other)
    db_session.commit()
    assert not any(i.explanation for i in fetch(db_session, other))
    active = next(i for i in fetch(db_session, test_user) if i.category == "sleep")
    assert active.saved_id
    with pytest.raises(HTTPException) as exc:
        update_saved_recommendation_status(active.saved_id, "dismissed", other, db_session)
    assert exc.value.status_code == 404
    assert update_saved_recommendation_status(active.saved_id, "dismissed", test_user, db_session)["status"] == "dismissed"
    assert all(i.title != active.title for i in fetch(db_session, test_user, include_resolved=True))


def test_bad_or_missing_evidence_does_not_invent_values(db_session, test_user):
    save_insight(db_session, test_user, [
        {"metric": "average_sleep_hours", "value": True, "unit": "hours"},
        {"metric": "average_sleep_hours", "value": 6.5, "unit": "mg"},
        {"metric": "average_sleep_hours", "value": float("inf"), "unit": "hours"},
        {"metric": "average_water_ml", "value": 700, "unit": "ml"},
    ])
    item = next(i for i in fetch(db_session, test_user) if i.category == "sleep")
    assert item.explanation is None

def test_wording_requires_exact_owner_consent_and_only_accepts_variant(db_session, test_user, monkeypatch):
    from app.api.ai import recommendation_wording
    from app.core.config import settings
    from app.schemas.ai import RecommendationWordingRequest

    save_insight(db_session, test_user, [
        {"metric": "average_sleep_hours", "value": 5.25, "unit": "hours"},
    ])
    item = next(i for i in fetch(db_session, test_user) if i.category == "sleep")
    body = {"consent": True, "metric": "average_sleep_hours", "unit": "hours", "value": 5.25, "window_days": 11}
    sent = []
    def fake_generate(self, prompt, **kwargs):
        sent.append(json.loads(prompt))
        return "B" if len(sent) == 1 else "Invented 99999 diagnosis"

    monkeypatch.setattr(LLMClient, "generate", fake_generate)
    monkeypatch.setattr(settings, "LLM_ENABLED", False)
    def wording(**changes):
        request = RecommendationWordingRequest(**(body | changes))
        return recommendation_wording(item.saved_id, request, test_user, db_session)

    base = wording()
    monkeypatch.setattr(settings, "LLM_ENABLED", True)
    assert wording(consent=False) == base
    assert wording(value=7) == base
    assert not sent
    assert wording() != base
    assert sent[0] == {k: v for k, v in body.items() if k != "consent"}
    assert wording() == base
    other = User(email="wording-other@example.test", hashed_password="unused")
    db_session.add(other)
    db_session.commit()
    with pytest.raises(HTTPException) as exc:
        recommendation_wording(item.saved_id, RecommendationWordingRequest(**body), other, db_session)
    assert exc.value.status_code == 404
    update_saved_recommendation_status(item.saved_id, "dismissed", test_user, db_session)
    with pytest.raises(HTTPException) as exc:
        wording()
    assert exc.value.status_code == 404
    assert len(sent) == 2
