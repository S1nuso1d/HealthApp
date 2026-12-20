from __future__ import annotations

import uuid
from datetime import datetime, timedelta, timezone

from app.core.security import create_access_token
from app.models.user import User


def _headers_for_user(db_session, email_prefix: str) -> tuple[dict[str, str], int]:
    user = User(
        email=f"{email_prefix}_{uuid.uuid4().hex[:10]}@example.com",
        hashed_password="not-a-real-hash",
    )
    db_session.add(user)
    db_session.commit()
    db_session.refresh(user)
    return {"Authorization": f"Bearer {create_access_token(data={'sub': str(user.id)})}"}, user.id


def _create_club(client, headers):
    response = client.post("/social/clubs", headers=headers, json={"name": "Moderation Circle"})
    assert response.status_code == 200, response.text
    return response.json()


def _join(client, club_id: int, headers: dict[str, str]):
    response = client.post(f"/social/clubs/{club_id}/join", headers=headers)
    assert response.status_code == 200, response.text


def _create_post(client, club_id: int, headers: dict[str, str]) -> int:
    response = client.post(
        f"/social/clubs/{club_id}/posts",
        headers=headers,
        json={"body": "A reportable post"},
    )
    assert response.status_code == 200, response.text
    return response.json()["id"]


def test_mute_blocks_interactions_and_unmute_restores_them(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)
    post_id = _create_post(client, club["id"], owner_headers)

    muted = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "mute", "reason": "Repeated spam"},
    )
    assert muted.status_code == 201, muted.text
    restriction_id = muted.json()["id"]

    blocked_post = client.post(
        f"/social/clubs/{club['id']}/posts",
        headers=member_headers,
        json={"body": "Blocked"},
    )
    assert blocked_post.status_code == 403

    blocked_comment = client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/comments",
        headers=member_headers,
        json={"text": "Blocked"},
    )
    assert blocked_comment.status_code == 403

    unmuted = client.delete(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions/{restriction_id}",
        headers=owner_headers,
    )
    assert unmuted.status_code == 200, unmuted.text
    restored = client.post(
        f"/social/clubs/{club['id']}/posts",
        headers=member_headers,
        json={"body": "Restored"},
    )
    assert restored.status_code == 200, restored.text


def test_expired_ban_does_not_block_member(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)

    expired = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={
            "restriction_type": "ban",
            "reason": "Expired test",
            "ends_at": (datetime.now(timezone.utc) - timedelta(minutes=1)).isoformat(),
        },
    )
    assert expired.status_code == 201, expired.text
    assert _create_post(client, club["id"], member_headers) > 0


def test_only_one_active_restriction_per_type_and_expiry_releases_slot(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)

    first = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "mute", "reason": "First"},
    )
    assert first.status_code == 201, first.text
    duplicate = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "mute", "reason": "Duplicate"},
    )
    assert duplicate.status_code == 409

    expired = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={
            "restriction_type": "ban",
            "reason": "Expired",
            "ends_at": (datetime.now(timezone.utc) - timedelta(minutes=1)).isoformat(),
        },
    )
    assert expired.status_code == 201, expired.text
    replacement = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "ban", "reason": "Replacement"},
    )
    assert replacement.status_code == 201, replacement.text


def test_active_ban_blocks_community_reads(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)
    _create_post(client, club["id"], owner_headers)

    banned = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "ban", "reason": "Read access test"},
    )
    assert banned.status_code == 201, banned.text
    assert client.get(f"/social/clubs/{club['id']}/posts", headers=member_headers).status_code == 403
    assert client.get(f"/social/clubs/{club['id']}/members", headers=member_headers).status_code == 403
    clubs = client.get("/social/clubs", headers=member_headers)
    assert clubs.status_code == 200, clubs.text
    assert club["id"] not in {item["id"] for item in clubs.json()}


def test_reports_are_deduplicated_and_reviewed_in_audit_log(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    reporter_headers, _ = _headers_for_user(db_session, "reporter")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], reporter_headers)
    post_id = _create_post(client, club["id"], reporter_headers)

    first = client.post(
        f"/social/clubs/{club['id']}/reports",
        headers=reporter_headers,
        json={"target_type": "post", "target_id": post_id, "reason": "spam"},
    )
    assert first.status_code == 201, first.text
    duplicate = client.post(
        f"/social/clubs/{club['id']}/reports",
        headers=reporter_headers,
        json={"target_type": "post", "target_id": post_id, "reason": "spam"},
    )
    assert duplicate.status_code == 409

    report_id = first.json()["id"]
    reviewed = client.patch(
        f"/social/clubs/{club['id']}/reports/{report_id}",
        headers=owner_headers,
        json={"status": "actioned", "review_note": "Removed after review"},
    )
    assert reviewed.status_code == 200, reviewed.text
    audit = client.get(f"/social/clubs/{club['id']}/audit-log", headers=owner_headers)
    assert audit.status_code == 200, audit.text
    actions = {item["action"] for item in audit.json()}
    assert {"report_created", "report_resolved"}.issubset(actions)


def test_owner_transfer_changes_roles_and_is_audited(client, db_session):
    owner_headers, owner_id = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)

    transferred = client.post(
        f"/social/clubs/{club['id']}/owner-transfer",
        headers=owner_headers,
        json={"user_id": member_id},
    )
    assert transferred.status_code == 200, transferred.text
    assert transferred.json()["owner_id"] == member_id

    audit = client.get(f"/social/clubs/{club['id']}/audit-log", headers=member_headers)
    assert audit.status_code == 200, audit.text
    assert any(item["action"] == "owner_transferred" for item in audit.json())

    old_owner_attempt = client.post(
        f"/social/clubs/{club['id']}/owner-transfer",
        headers=owner_headers,
        json={"user_id": owner_id},
    )
    assert old_owner_attempt.status_code == 403


def test_owner_transfer_keeps_one_owner_and_new_owner_cannot_leave(client, db_session):
    owner_headers, owner_id = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)

    transferred = client.post(
        f"/social/clubs/{club['id']}/owner-transfer",
        headers=owner_headers,
        json={"user_id": member_id},
    )
    assert transferred.status_code == 200, transferred.text

    members = client.get(f"/social/clubs/{club['id']}/members", headers=member_headers)
    assert members.status_code == 200, members.text
    assert sum(item["role"] == "owner" for item in members.json()) == 1
    assert client.post(f"/social/clubs/{club['id']}/leave", headers=member_headers).status_code == 409


def test_last_admin_can_leave_without_implicit_role_escalation(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    admin_headers, admin_id = _headers_for_user(db_session, "admin")
    member_headers, _ = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], admin_headers)
    _join(client, club["id"], member_headers)

    promoted = client.patch(
        f"/social/clubs/{club['id']}/members/{admin_id}",
        headers=owner_headers,
        json={"role": "admin"},
    )
    assert promoted.status_code == 200, promoted.text
    assert client.post(f"/social/clubs/{club['id']}/leave", headers=admin_headers).status_code == 200

    members = client.get(f"/social/clubs/{club['id']}/members", headers=owner_headers)
    assert members.status_code == 200, members.text
    roles = {item["user"]["user_id"]: item["role"] for item in members.json()}
    assert admin_id not in roles
    assert all(role != "admin" for user_id, role in roles.items() if user_id != admin_id)


def test_restriction_can_be_revoked_after_member_is_removed(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)

    restriction = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "ban", "reason": "Removal test"},
    )
    assert restriction.status_code == 201, restriction.text
    assert client.delete(
        f"/social/clubs/{club['id']}/members/{member_id}",
        headers=owner_headers,
    ).status_code == 200

    revoked = client.delete(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions/{restriction.json()['id']}",
        headers=owner_headers,
    )
    assert revoked.status_code == 200, revoked.text


def test_muted_member_cannot_receive_ownership(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, member_id = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)
    muted = client.post(
        f"/social/clubs/{club['id']}/members/{member_id}/restrictions",
        headers=owner_headers,
        json={"restriction_type": "mute", "reason": "Transfer test"},
    )
    assert muted.status_code == 201, muted.text
    transfer = client.post(
        f"/social/clubs/{club['id']}/owner-transfer",
        headers=owner_headers,
        json={"user_id": member_id},
    )
    assert transfer.status_code == 400


def test_poll_vote_is_one_normalized_row_per_user(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, _ = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)
    created = client.post(
        f"/social/clubs/{club['id']}/posts",
        headers=member_headers,
        json={"post_type": "poll", "body": "Choice", "poll_options": ["A", "B"]},
    )
    assert created.status_code == 200, created.text
    post_id = created.json()["id"]

    assert client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/vote",
        headers=member_headers,
        json={"option": "A"},
    ).status_code == 200
    assert client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/vote",
        headers=member_headers,
        json={"option": "B"},
    ).status_code == 200

    posts = client.get(f"/social/clubs/{club['id']}/posts", headers=member_headers)
    assert posts.status_code == 200, posts.text
    poll = next(item for item in posts.json() if item["id"] == post_id)
    assert poll["poll_votes"] == {"A": 0, "B": 1}
    assert poll["my_vote"] == "B"


def test_moderator_can_delete_content_and_action_is_audited(client, db_session):
    owner_headers, _ = _headers_for_user(db_session, "owner")
    member_headers, _ = _headers_for_user(db_session, "member")
    club = _create_club(client, owner_headers)
    _join(client, club["id"], member_headers)
    post_id = _create_post(client, club["id"], member_headers)

    comment = client.post(
        f"/social/clubs/{club['id']}/posts/{post_id}/comments",
        headers=owner_headers,
        json={"text": "Needs moderation"},
    )
    assert comment.status_code == 200, comment.text
    comment_id = comment.json()["id"]

    deleted_comment = client.delete(
        f"/social/clubs/{club['id']}/posts/{post_id}/comments/{comment_id}",
        headers=owner_headers,
    )
    assert deleted_comment.status_code == 200, deleted_comment.text
    deleted_post = client.delete(
        f"/social/clubs/{club['id']}/posts/{post_id}",
        headers=owner_headers,
    )
    assert deleted_post.status_code == 200, deleted_post.text

    audit = client.get(f"/social/clubs/{club['id']}/audit-log", headers=owner_headers)
    assert {item["action"] for item in audit.json()} >= {"comment_deleted", "post_deleted"}
