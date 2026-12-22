from datetime import datetime, time, timedelta

import pytest

from app.core.security import create_access_token
from app.models.analysis_run import AnalysisRun
from app.models.hydration import HydrationRecord
from app.models.insight import Insight
from app.models.profile import UserProfile
from app.models.sleep import SleepRecord
from app.models.smart_trigger import SmartTrigger
from app.models.user import User


def _auth(owner):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(owner.id)})}"}


@pytest.fixture
def diary_owners(db_session, test_user):
    other = User(email="diary-http-other@example.test", hashed_password="fixture-only")
    db_session.add(other)
    db_session.commit()
    return test_user, other


@pytest.mark.parametrize(("method", "path"), [
    ("GET", "/analytics/insights"),
    ("GET", "/analytics/runs"),
    ("GET", "/dashboard/home"),
    ("GET", "/hydration/today"),
    ("GET", "/sleep/today"),
    ("GET", "/smart/triggers/active"),
    ("POST", "/smart/generate"),
    ("GET", "/states/1"),
    ("DELETE", "/states/1"),
])
def test_diary_http_endpoints_require_session(client, method, path):
    assert client.request(method, path).status_code == 401


def test_analytics_insights_and_runs_report_only_owner_rows(client, diary_owners, db_session):
    owner, other = diary_owners
    now = datetime.now()
    own_run = AnalysisRun(user_id=owner.id, health_score=56, created_at=now - timedelta(minutes=1))
    newer = AnalysisRun(user_id=owner.id, health_score=61, created_at=now)
    db_session.add_all([
        own_run, newer, AnalysisRun(user_id=other.id, health_score=99),
        Insight(user_id=owner.id, insight_type="test", category="activity",
                title="Owner insight", description="Synthetic observation"),
        Insight(user_id=other.id, insight_type="test", category="activity",
                title="Other insight", description="Synthetic observation"),
    ])
    db_session.commit()
    headers = _auth(owner)
    insights = client.get("/analytics/insights", headers=headers)
    assert insights.status_code == 200 and [row["title"] for row in insights.json()] == ["Owner insight"]
    runs = client.get("/analytics/runs?limit=1", headers=headers)
    assert runs.status_code == 200
    assert [row["id"] for row in runs.json()] == [newer.id]
    assert client.get("/analytics/runs?limit=0", headers=headers).status_code == 422


def test_analytics_run_limit_prefers_newer_id_when_timestamps_tie(client, test_user, db_session):
    now = datetime.now()
    first = AnalysisRun(user_id=test_user.id, health_score=56, created_at=now)
    second = AnalysisRun(user_id=test_user.id, health_score=61, created_at=now)
    db_session.add_all([first, second])
    db_session.commit()

    response = client.get("/analytics/runs?limit=1", headers=_auth(test_user))
    assert response.status_code == 200
    assert [row["id"] for row in response.json()] == [second.id]


def test_today_water_and_sleep_exclude_other_owners_and_prior_day(client, diary_owners, db_session):
    owner, other = diary_owners
    today = datetime.combine(datetime.now().date(), time.min)
    yesterday = today - timedelta(days=1)
    sleep_today = SleepRecord(user_id=owner.id, sleep_start=today,
                              sleep_end=today + timedelta(hours=1), duration_hours=1, source="manual")
    db_session.add_all([
        HydrationRecord(user_id=owner.id, record_time=today, amount_ml=250, source="manual"),
        HydrationRecord(user_id=owner.id, record_time=yesterday, amount_ml=120, source="manual"),
        HydrationRecord(user_id=other.id, record_time=today, amount_ml=500, source="manual"),
        sleep_today,
        SleepRecord(user_id=owner.id, sleep_start=yesterday,
                    sleep_end=yesterday + timedelta(hours=1), duration_hours=1, source="manual"),
        SleepRecord(user_id=other.id, sleep_start=today,
                    sleep_end=today + timedelta(hours=2), duration_hours=2, source="manual"),
    ])
    db_session.commit()
    headers = _auth(owner)
    water = client.get("/hydration/today", headers=headers)
    assert water.status_code == 200 and water.json()["total_ml"] == 250
    assert [row["user_id"] for row in water.json()["records"]] == [owner.id]
    sleeps = client.get("/sleep/today", headers=headers)
    assert sleeps.status_code == 200 and [row["id"] for row in sleeps.json()] == [sleep_today.id]


def test_dashboard_and_smart_endpoints_are_deterministic_without_ai(client, diary_owners, db_session):
    owner, other = diary_owners
    for target, title, active, resolved in [
        (owner, "Visible trigger", True, False),
        (owner, "Inactive trigger", False, False),
        (owner, "Resolved trigger", True, True),
        (other, "Other trigger", True, False),
    ]:
        db_session.add(SmartTrigger(user_id=target.id, title=title, trigger_type="qa",
                                    category="activity", description="Synthetic trigger",
                                    is_active=active, is_resolved=resolved))
    db_session.commit()
    headers = _auth(owner)
    active = client.get("/smart/triggers/active", headers=headers)
    assert active.status_code == 200 and [row["title"] for row in active.json()] == ["Visible trigger"]
    generated = client.post("/smart/generate?period_days=7", headers=headers)
    assert generated.status_code == 200
    assert set(generated.json()) == {"triggers_created", "reminders_created"}
    assert all(value >= 0 for value in generated.json().values())
    assert client.post("/smart/generate?period_days=2", headers=headers).status_code == 422

    home = client.get("/dashboard/home?days=7", headers=headers)
    assert home.status_code == 200
    assert home.json()["analytics"]["summary"]["period_days"] == 7
    assert home.json()["daily_brief"] is None
    assert client.get("/dashboard/home?days=31", headers=headers).status_code == 422


def test_state_detail_and_delete_do_not_cross_owners(client, diary_owners):
    owner, other = diary_owners
    headers = _auth(owner)
    created = client.post("/states/", headers=headers,
                          json={"mood": 8, "record_time": datetime.now().isoformat()})
    assert created.status_code == 200
    path = f"/states/{created.json()['id']}"
    assert client.get(path, headers=_auth(other)).status_code == 404
    assert client.delete(path, headers=_auth(other)).status_code == 404
    detail = client.get(path, headers=headers)
    assert detail.status_code == 200 and detail.json()["mood"] == 8
    assert client.delete(path, headers=headers).status_code == 200
    assert client.get(path, headers=headers).status_code == 404
    assert client.delete(path, headers=headers).status_code == 404


def test_public_nickname_availability_validates_and_matches_case_insensitively(client, test_user, db_session):
    db_session.add(UserProfile(user_id=test_user.id, nickname="QaTaken2026"))
    db_session.commit()
    path = "/auth/check-nickname"
    for nickname, available in [("QaFresh2026", True), ("qAtAkEn2026", False), ("!@", False)]:
        response = client.get(path, params={"nickname": nickname})
        assert response.status_code == 200 and response.json()["available"] is available
    assert client.get(path).status_code == 422
