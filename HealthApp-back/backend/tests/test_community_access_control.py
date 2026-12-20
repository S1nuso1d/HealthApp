from __future__ import annotations

import uuid

from app.core.security import create_access_token
from app.models.user import User


def _headers_for_user(db_session, email_prefix: str) -> dict[str, str]:
    user = User(
        email=f"{email_prefix}_{uuid.uuid4().hex[:10]}@example.com",
        hashed_password="not-a-real-hash",
    )
    db_session.add(user)
    db_session.commit()
    db_session.refresh(user)
    return {"Authorization": f"Bearer {create_access_token(data={'sub': str(user.id)})}"}


def _create_club(client, headers, *, visibility: str = "public") -> dict:
    response = client.post(
        "/social/clubs",
        headers=headers,
        json={"name": "Access Circle", "visibility": visibility},
    )
    assert response.status_code == 200, response.text
    return response.json()


def test_new_community_uses_owner_role_and_protects_role_hierarchy(client, db_session):
    owner_headers = _headers_for_user(db_session, "owner")
    member_headers = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)

    joined = client.post(f"/social/clubs/{club['id']}/join", headers=member_headers)
    assert joined.status_code == 200, joined.text

    members = client.get(f"/social/clubs/{club['id']}/members", headers=owner_headers)
    assert members.status_code == 200, members.text
    owner = next(item for item in members.json() if item["user"]["is_self"])
    assert owner["role"] == "owner"

    member = next(item for item in members.json() if not item["user"]["is_self"])
    promoted = client.patch(
        f"/social/clubs/{club['id']}/members/{member['user']['user_id']}",
        headers=owner_headers,
        json={"role": "admin"},
    )
    assert promoted.status_code == 200, promoted.text

    escalation = client.patch(
        f"/social/clubs/{club['id']}/members/{owner['user']['user_id']}",
        headers=member_headers,
        json={"role": "owner"},
    )
    assert escalation.status_code == 422


def test_private_join_is_pending_until_owner_approves(client, db_session):
    owner_headers = _headers_for_user(db_session, "owner")
    applicant_headers = _headers_for_user(db_session, "applicant")
    club = _create_club(client, owner_headers, visibility="private")

    request = client.post(f"/social/clubs/{club['id']}/join", headers=applicant_headers)
    assert request.status_code == 200, request.text
    assert request.json()["status"] == "pending"

    hidden = client.get(f"/social/clubs/{club['id']}/posts", headers=applicant_headers)
    assert hidden.status_code == 403

    requests = client.get(f"/social/clubs/{club['id']}/join-requests", headers=owner_headers)
    assert requests.status_code == 200, requests.text
    request_id = requests.json()[0]["id"]

    approved = client.post(
        f"/social/clubs/{club['id']}/join-requests/{request_id}/approve",
        headers=owner_headers,
    )
    assert approved.status_code == 200, approved.text

    visible = client.get(f"/social/clubs/{club['id']}/posts", headers=applicant_headers)
    assert visible.status_code == 200, visible.text


def test_private_community_is_not_listed_for_non_member(client, db_session):
    owner_headers = _headers_for_user(db_session, "owner")
    outsider_headers = _headers_for_user(db_session, "outsider")
    private_club = _create_club(client, owner_headers, visibility="private")
    listed = client.get("/social/clubs", headers=outsider_headers)
    assert listed.status_code == 200, listed.text
    assert private_club["id"] not in {club["id"] for club in listed.json()}


def test_admins_and_moderators_cannot_be_bypassed_by_posting_policy(client, db_session):
    owner_headers = _headers_for_user(db_session, "owner")
    member_headers = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    assert client.post(f"/social/clubs/{club['id']}/join", headers=member_headers).status_code == 200

    updated = client.put(
        f"/social/clubs/{club['id']}",
        headers=owner_headers,
        json={"posting_policy": "admins_moderators"},
    )
    assert updated.status_code == 200, updated.text
    assert updated.json()["posting_policy"] == "admins_moderators"

    blocked = client.post(
        f"/social/clubs/{club['id']}/posts",
        headers=member_headers,
        json={"body": "This must be blocked"},
    )
    assert blocked.status_code == 403
