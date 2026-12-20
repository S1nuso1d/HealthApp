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
    token = create_access_token(data={"sub": str(user.id)})
    return {"Authorization": f"Bearer {token}"}


def _create_club(client, headers):
    response = client.post(
        "/social/clubs",
        headers=headers,
        json={"name": "Sleep Circle"},
    )
    assert response.status_code == 200, response.text
    return response.json()


def test_admin_can_update_community_settings_but_member_cannot(client, db_session):
    admin_headers = _headers_for_user(db_session, "admin")
    member_headers = _headers_for_user(db_session, "member")
    club = _create_club(client, admin_headers)

    update = client.put(
        f"/social/clubs/{club['id']}",
        headers=admin_headers,
        json={
            "visibility": "private",
            "comments_enabled": False,
            "allowed_reactions": ["👍", "❤️", "🔥"],
        },
    )

    assert update.status_code == 200, update.text
    assert update.json()["visibility"] == "private"
    assert update.json()["comments_enabled"] is False
    assert update.json()["allowed_reactions"] == ["👍", "❤️", "🔥"]

    forbidden = client.put(
        f"/social/clubs/{club['id']}",
        headers=member_headers,
        json={"comments_enabled": True},
    )
    assert forbidden.status_code == 403


def test_community_restrictions_apply_to_comments_and_reactions(client, db_session):
    admin_headers = _headers_for_user(db_session, "admin")
    club = _create_club(client, admin_headers)

    post = client.post(
        f"/social/clubs/{club['id']}/posts",
        headers=admin_headers,
        json={"body": "Quiet update"},
    )
    assert post.status_code == 200, post.text
    post_id = post.json()["id"]

    disabled = client.put(
        f"/social/clubs/{club['id']}",
        headers=admin_headers,
        json={"comments_enabled": False, "allowed_reactions": ["👏"]},
    )
    assert disabled.status_code == 200, disabled.text

    comment = client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/comments",
        headers=admin_headers,
        json={"text": "This must be blocked"},
    )
    assert comment.status_code == 403

    disallowed_reaction = client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/reactions",
        headers=admin_headers,
        json={"emoji": "👍"},
    )
    assert disallowed_reaction.status_code == 400

    allowed_reaction = client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/reactions",
        headers=admin_headers,
        json={"emoji": "👏"},
    )
    assert allowed_reaction.status_code == 200, allowed_reaction.text


def test_private_community_hides_posts_from_non_members(client, db_session):
    admin_headers = _headers_for_user(db_session, "admin")
    outsider_headers = _headers_for_user(db_session, "outsider")
    club = _create_club(client, admin_headers)

    update = client.put(
        f"/social/clubs/{club['id']}",
        headers=admin_headers,
        json={"visibility": "private"},
    )
    assert update.status_code == 200, update.text

    hidden = client.get(
        f"/social/clubs/{club['id']}/posts",
        headers=outsider_headers,
    )
    assert hidden.status_code == 403

    joined = client.post(
        f"/social/clubs/{club['id']}/join",
        headers=outsider_headers,
    )
    assert joined.status_code == 200, joined.text
    assert joined.json()["status"] == "pending"

    pending = client.get(
        f"/social/clubs/{club['id']}/join-requests",
        headers=admin_headers,
    )
    assert pending.status_code == 200, pending.text
    request_id = pending.json()[0]["id"]
    approved = client.post(
        f"/social/clubs/{club['id']}/join-requests/{request_id}/approve",
        headers=admin_headers,
    )
    assert approved.status_code == 200, approved.text

    visible = client.get(
        f"/social/clubs/{club['id']}/posts",
        headers=outsider_headers,
    )
    assert visible.status_code == 200, visible.text


def test_community_reaction_allowlist_is_limited_to_three_unique_values(client, db_session):
    admin_headers = _headers_for_user(db_session, "admin")
    club = _create_club(client, admin_headers)

    too_many = client.put(
        f"/social/clubs/{club['id']}",
        headers=admin_headers,
        json={"allowed_reactions": ["👍", "❤️", "🔥", "👏"]},
    )
    assert too_many.status_code == 400

    duplicate = client.put(
        f"/social/clubs/{club['id']}",
        headers=admin_headers,
        json={"allowed_reactions": ["👍", "👍"]},
    )
    assert duplicate.status_code == 400
