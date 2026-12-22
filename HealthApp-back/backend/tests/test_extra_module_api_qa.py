from datetime import date, timedelta

import pytest
from fastapi.testclient import TestClient

from app.core.security import create_access_token
from app.models.action_plan import ActionPlan
from app.models.profile import UserProfile
from app.models.user import User


def _headers(user):
    return {"Authorization": "Bearer " + create_access_token({"sub": str(user.id)})}


@pytest.fixture
def actors(db_session, test_user):
    guest = User(email="extra-iteration4@example.com", hashed_password="fixture-only")
    db_session.add(guest)
    db_session.flush()
    db_session.add_all([
        UserProfile(user_id=test_user.id, sex="female"),
        UserProfile(user_id=guest.id, sex="female"),
    ])
    db_session.commit()
    return test_user, guest


def _new_pill(client, headers):
    return client.post("/pills/", headers=headers, json={
        "name": "Synthetic reminder", "dosage": "Fixture", "time_of_day": "08:30:00",
    })


def test_pills_http_lifecycle_and_owner_boundary(client, actors):
    owner, guest = map(_headers, actors)
    assert client.get("/pills/").status_code == 401
    assert client.post("/pills/", headers=owner, json={
        "name": "Bad time", "dosage": "Fixture", "time_of_day": "29:30",
    }).status_code == 422
    created = _new_pill(client, owner)
    assert created.status_code == 201
    pill = created.json()
    endpoint = f"/pills/{pill['id']}"
    assert client.get("/pills/", headers=owner).json() == [pill]
    assert client.get("/pills/", headers=guest).json() == []
    assert client.put(endpoint, headers=guest, json={"is_active": False}).status_code == 404
    assert client.delete(endpoint, headers=guest).status_code == 404
    edited = client.put(endpoint, headers=owner, json={"time_of_day": "09:15:00", "is_active": False})
    assert edited.status_code == 200 and edited.json()["time_of_day"] == "09:15:00"
    assert edited.json()["is_active"] is False
    deleted = client.delete(endpoint, headers=owner)
    assert deleted.status_code == 204 and deleted.content == b""
    assert client.get("/pills/", headers=owner).json() == []


def test_pill_rejects_explicit_null_as_client_error(client, actors):
    owner = _headers(actors[0])
    pill = _new_pill(client, owner).json()
    http = TestClient(client.app, raise_server_exceptions=False)
    response = http.put(f"/pills/{pill['id']}", headers=owner, json={"time_of_day": None})
    assert response.status_code == 422
    assert client.get("/pills/", headers=owner).json() == [pill]


def test_cycle_http_lifecycle_and_owner_boundary(client, actors):
    owner, guest = map(_headers, actors)
    start = date.today() - timedelta(days=6)
    assert client.get("/cycle/").status_code == 401
    assert client.post("/cycle/", headers=owner, json={"start_date": "bad-date"}).status_code == 422
    created = client.post("/cycle/", headers=owner, json={"start_date": start.isoformat()})
    assert created.status_code == 200
    entry_id = created.json()["id"]
    endpoint = f"/cycle/{entry_id}"
    assert client.get("/cycle/", headers=guest).json() == []
    assert client.put(endpoint, headers=guest, json={"notes": "wrong owner"}).status_code == 404
    assert client.delete(endpoint, headers=guest).status_code == 404
    end = (start + timedelta(days=4)).isoformat()
    updated = client.put(endpoint, headers=owner, json={"end_date": end, "notes": "synthetic note"})
    assert updated.status_code == 200 and updated.json()["end_date"] == end
    assert client.get("/cycle/insights", headers=owner, params={"months": 25}).status_code == 422
    assert client.delete(endpoint, headers=owner).status_code == 204
    assert client.get("/cycle/", headers=owner).json() == []


@pytest.mark.parametrize("operation", ["create", "edit_end", "edit_start"])
def test_cycle_rejects_end_before_start(client, actors, operation):
    owner = _headers(actors[0])
    start = date.today() - timedelta(days=5)
    before_start = (start - timedelta(days=1)).isoformat()
    if operation == "create":
        response = client.post("/cycle/", headers=owner, json={
            "start_date": start.isoformat(), "end_date": before_start,
        })
    else:
        end = (start + timedelta(days=1)).isoformat() if operation == "edit_start" else None
        created = client.post("/cycle/", headers=owner, json={
            "start_date": start.isoformat(), "end_date": end,
        })
        assert created.status_code == 200
        update = (
            {"end_date": before_start} if operation == "edit_end"
            else {"start_date": (start + timedelta(days=2)).isoformat()}
        )
        response = client.put(f"/cycle/{created.json()['id']}", headers=owner, json=update)
    assert response.status_code == 422
    remaining = client.get("/cycle/", headers=owner).json()
    assert remaining == ([] if operation == "create" else [created.json()])


def test_day_tag_isolated_and_validated(client, actors):
    owner, guest = map(_headers, actors)
    day = (date.today() - timedelta(days=1)).isoformat()
    endpoint = f"/day-tags/{day}"
    assert client.put(endpoint, headers=owner, json={"tag": "ill"}).status_code == 200
    assert client.put(endpoint, headers=owner, json={"tag": "invalid"}).status_code == 422
    assert client.get("/day-tags", headers=guest).json() == []
    assert client.delete(endpoint, headers=guest).status_code == 200
    assert client.get("/day-tags", headers=owner).json() == [{"day": day, "tag": "ill"}]
    assert client.get("/day-tags", headers=owner, params={"days": 0}).status_code == 422


def test_action_plan_and_recommendations_local_lifecycle(client, db_session, actors):
    record = ActionPlan(user_id=actors[0].id, category="hydration", title="Fixture", description="Synthetic")
    db_session.add(record)
    db_session.commit()
    owner, guest = map(_headers, actors)
    endpoint = f"/action-plan/{record.id}"
    assert client.get("/action-plan/").status_code == 401
    assert client.get(endpoint, headers=owner).status_code == 200
    assert client.get(endpoint, headers=guest).status_code == 404
    assert client.patch(f"{endpoint}/status", headers=guest, json={"status": "done"}).status_code == 404
    assert client.patch(f"{endpoint}/status", headers=owner, json={"status": "unknown"}).status_code == 422
    updated = client.patch(f"{endpoint}/status", headers=owner, json={"status": "done"})
    assert updated.status_code == 200 and updated.json()["status"] == "done"
    assert client.delete(endpoint, headers=guest).status_code == 404
    assert client.delete(endpoint, headers=owner).status_code == 200
    assert client.get(endpoint, headers=owner).status_code == 404
    assert client.post("/action-plan/generate", headers=owner, params={"limit": 0}).status_code == 422
    generated = client.post("/action-plan/generate", headers=owner, params={"limit": 2})
    assert generated.status_code == 200 and 0 <= generated.json()["created_count"] <= 2
    assert client.get("/action-plan/", headers=owner).status_code == 200
    recs = client.get("/analytics/recommendations", headers=owner)
    assert recs.status_code == 200 and isinstance(recs.json(), list)
