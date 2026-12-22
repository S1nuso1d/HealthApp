from base64 import b64decode
from datetime import datetime, timedelta, timezone

import pytest

from app.core.security import create_access_token
from app.models.hydration import HydrationRecord
from app.models.profile import UserProfile
from app.models.smart_reminder import SmartReminder
from app.models.user import User


def _headers(user):
    token = create_access_token({"sub": str(user.id)})
    return {"Authorization": f"Bearer {token}"}


@pytest.fixture
def accounts(db_session, test_user):
    guest = User(email="guest-iteration4@example.com", hashed_password="fixture-only")
    db_session.add(guest)
    db_session.commit()
    return test_user, guest


def test_openapi_declares_audited_route_families(client):
    response = client.get("/openapi.json")
    assert response.status_code == 200
    paths = response.json()["paths"]
    expected = {
        "/auth/login": {"post"}, "/auth/reset-password": {"post"},
        "/profile/me": {"get", "put"}, "/profile/me/avatar": {"get", "post", "delete"},
        "/social/privacy": {"get", "put"}, "/social/friends/request": {"post"},
        "/social/clubs": {"get", "post"}, "/social/clubs/notifications/recent": {"get"},
        "/smart/reminders/active": {"get"}, "/smart/reminders/{reminder_id}/read": {"patch"},
        "/achievements/me": {"get"},
    }
    for path, methods in expected.items():
        assert methods <= paths[path].keys()


@pytest.mark.parametrize("route", [
    "/profile/me", "/social/privacy", "/social/clubs", "/social/clubs/notifications/recent",
    "/smart/reminders/active", "/achievements/me",
])
def test_account_and_social_reads_require_access_token(client, route):
    assert client.get(route).status_code == 401


def test_privacy_private_enforced_and_invalid_visibility_rejected(client, accounts):
    owner, guest = accounts
    endpoint = "/social/privacy"
    private = {
        "profile_visibility": "private", "feed_visibility": "private",
        "show_activity_to_friends": False, "show_achievements_to_friends": False,
    }
    response = client.put(endpoint, headers=_headers(owner), json=private)
    assert response.status_code == 200 and response.json() == private
    assert client.get(f"/social/users/{owner.id}/profile", headers=_headers(guest)).status_code == 403
    assert client.put(endpoint, headers=_headers(owner), json=dict(private, feed_visibility="invalid")).status_code == 422
    assert client.get(endpoint, headers=_headers(owner)).json() == private


def test_channel_roles_polls_notifications_and_ownership(client, accounts):
    owner, guest = accounts
    owner_h, guest_h = _headers(owner), _headers(guest)
    channels = "/social/clubs"
    created = client.post(channels, headers=owner_h, json={"name": "Synthetic channel"})
    assert created.status_code == 200
    url = f"{channels}/{created.json()['id']}"
    member = f"{url}/members/{guest.id}"
    assert client.put(url, headers=guest_h, json={"name": "Forbidden rename"}).status_code == 403
    assert client.post(f"{url}/posts", headers=guest_h, json={"body": "Needs membership"}).status_code == 403
    assert client.post(f"{url}/join", headers=guest_h).status_code == 200
    assert client.get(f"{url}/members", headers=owner_h).status_code == 200
    created_poll = client.post(f"{url}/posts", headers=owner_h, json={
        "post_type": "poll", "body": "Choose", "poll_options": ["Option A", "Option B"],
    })
    assert created_poll.status_code == 200
    poll_id = created_poll.json()["id"]
    vote = f"{url}/posts/{poll_id}/vote"
    assert client.post(vote, headers=guest_h, json={"option": "Invalid"}).status_code == 400
    assert client.post(vote, headers=guest_h, json={"option": "Option A"}).status_code == 200
    assert client.post(vote, headers=guest_h, json={"option": "Option B"}).status_code == 200
    poll = client.get(f"{url}/posts", headers=guest_h).json()[0]
    assert poll["poll_votes"] == {"Option A": 0, "Option B": 1}
    assert poll["my_vote"] == "Option B"
    assert client.patch(member, headers=owner_h, json={"role": "admin"}).status_code == 200
    recent = f"{channels}/notifications/recent"
    notifications = client.get(recent, headers=guest_h).json()
    assert len(notifications) == 1
    notice_id = notifications[0]["id"]
    assert client.get(recent, headers=owner_h).json() == []
    mark_read = f"{channels}/notifications/{notice_id}/read"
    assert client.post(mark_read, headers=owner_h).status_code == 200
    assert client.get(recent, headers=guest_h).json() == notifications
    assert client.post(mark_read, headers=guest_h).status_code == 200
    assert client.get(recent, headers=guest_h).json() == []


def test_channel_rejects_duplicate_poll_choices_after_trim(client, accounts):
    owner, _ = accounts
    headers = _headers(owner)
    created = client.post("/social/clubs", headers=headers, json={"name": "Synthetic poll"})
    url = "/social/clubs/" + str(created.json()["id"]) + "/posts"
    duplicate = client.post(url, headers=headers, json={
        "post_type": "poll", "body": "Not two distinct choices", "poll_options": ["Same", " Same "],
    })
    assert duplicate.status_code == 400
    assert client.get(url, headers=headers).json() == []


@pytest.mark.parametrize("action, terminal", [("complete", "completed"), ("dismiss", "dismissed")])
def test_smart_reminder_lifecycle_and_owner_boundary(client, db_session, accounts, action, terminal):
    owner, guest = accounts
    reminder = SmartReminder(user_id=owner.id, reminder_type="general", title="Fixture", message="Synthetic")
    db_session.add(reminder)
    db_session.commit()
    route = f"/smart/reminders/{reminder.id}"
    active = "/smart/reminders/active"
    assert client.get(active, headers=_headers(guest)).json() == []
    assert client.patch(f"{route}/{action}", headers=_headers(guest)).status_code == 404
    assert client.patch(f"{route}/read", headers=_headers(owner)).status_code == 200
    assert client.get(active, headers=_headers(owner)).json()[0]["status"] == "read"
    assert client.patch(f"{route}/{action}", headers=_headers(owner)).status_code == 200
    assert client.get(active, headers=_headers(owner)).json() == []
    db_session.refresh(reminder)
    assert reminder.status == terminal and not reminder.is_active


def test_achievement_catalogue_api_shows_exact_ranks_for_empty_account(client, accounts):
    owner, _ = accounts
    response = client.get("/achievements/me", headers=_headers(owner))
    assert response.status_code == 200
    state = response.json()
    assert state["season_points"] == state["total_points"] == 0
    assert [rank["min_points"] for rank in state["tiers"]] == [0, 60, 120, 280, 500, 680, 850]
    assert state["tier"]["code"] == "bronze"
    assert state["tier"]["points_to_next"] == 60
    assert {"daily", "monthly", "journey", "record"} <= {item["kind"] for item in state["achievements"]}


def test_friend_request_accept_remove_and_block(client, accounts):
    owner, guest = accounts
    owner_h, guest_h = _headers(owner), _headers(guest)
    requests = "/social/friends/request"
    assert client.post(requests, headers=owner_h, json={"user_id": owner.id}).status_code == 400
    response = client.post(requests, headers=owner_h, json={"user_id": guest.id})
    assert response.status_code == 200 and response.json()["status"] == "requested"
    request_id = response.json()["friendship_id"]
    assert client.post(requests, headers=owner_h, json={"user_id": guest.id}).json()["status"] == "pending"
    accept = f"/social/friends/{request_id}/accept"
    assert client.post(accept, headers=owner_h).status_code == 404
    assert client.post(accept, headers=guest_h).json()["status"] == "accepted"
    assert client.delete(f"/social/friends/{guest.id}", headers=owner_h).json()["status"] == "removed"
    block = f"/social/users/{guest.id}/block"
    assert client.post(block, headers=owner_h).status_code == 200
    assert client.post(requests, headers=guest_h, json={"user_id": owner.id}).status_code == 403
    assert client.delete(block, headers=owner_h).status_code == 200
    assert client.post(requests, headers=guest_h, json={"user_id": owner.id}).json()["status"] == "requested"


def test_recovery_with_local_delivery_stub_and_one_time_code(client, accounts, monkeypatch):
    from app.api import auth
    from app.core.config import settings

    owner, _ = accounts
    delivered = {}
    monkeypatch.setattr(settings, "APP_ENV", "dev")
    monkeypatch.setattr(auth, "send_password_reset_code_email", lambda email, code: delivered.update({email: code}))
    forgot = "/auth/forgot-password"
    missing = client.post(forgot, json={"email": "no-account@example.com"})
    valid = client.post(forgot, json={"email": owner.email})
    assert missing.status_code == valid.status_code == 200
    assert missing.json() == valid.json()
    assert set(delivered) == {owner.email}
    code = delivered[owner.email]
    reset = "/auth/reset-password"
    request = {"email": owner.email, "code": code, "new_password": "updated-QA-secret"}
    assert client.post(reset, json=dict(request, code="000000" if code != "000000" else "000001")).status_code == 400
    assert client.post(reset, json=request).status_code == 200
    assert client.post(reset, json=request).status_code == 400
    form = {"username": owner.email, "password": request["new_password"]}
    assert client.post("/auth/login", json=form).status_code == 422
    login = client.post("/auth/login", data=form)
    assert login.status_code == 200


def test_profile_avatar_multipart_get_delete(client, db_session, accounts, monkeypatch, tmp_path):
    from app.core.config import settings

    owner, guest = accounts
    monkeypatch.setattr(settings, "AVATAR_DIR_PATH", tmp_path)
    db_session.add(UserProfile(user_id=owner.id))
    db_session.commit()
    png = b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jB9sAAAAASUVORK5CYII=")
    path = "/profile/me/avatar"
    assert client.get(path, headers=_headers(owner)).status_code == 404
    uploaded = client.post(path, headers=_headers(owner), files={"file": ("sample.png", png, "image/png")})
    assert uploaded.status_code == 200 and uploaded.json()["has_avatar"] is True
    assert client.get(path, headers=_headers(guest)).status_code == 404
    assert client.get(path, headers=_headers(owner)).content == png
    assert client.delete(path, headers=_headers(owner)).json()["has_avatar"] is False
    assert client.get(path, headers=_headers(owner)).status_code == 404


def test_private_exports_only_include_owner_data(client, db_session, accounts):
    owner, guest = accounts
    now = datetime.now(timezone.utc) - timedelta(minutes=1)
    db_session.add_all([
        HydrationRecord(user_id=owner.id, record_time=now, amount_ml=250, drink_type="water"),
        HydrationRecord(user_id=guest.id, record_time=now, amount_ml=999, drink_type="water"),
    ])
    db_session.commit()
    for path in ("/export/report", "/export/csv"):
        assert client.get(path).status_code == 401
        assert client.get(path, headers=_headers(owner), params={"days": 0}).status_code == 422
    report = client.get("/export/report", headers=_headers(owner), params={"days": 2})
    assert report.status_code == 200
    assert [row["amount_ml"] for row in report.json()["hydration"]] == [250]
    csv = client.get("/export/csv", headers=_headers(owner), params={"days": 2})
    assert csv.status_code == 200
    assert csv.headers["content-type"].startswith("text/csv")
