"""Общие операции с сообществами: разбор настроек, журнал действий, чистка при удалении."""

from __future__ import annotations

import json
from datetime import datetime, timezone

from sqlalchemy.orm import Session

from app.models.community import (
    Community, CommunityAuditLog, CommunityComment, CommunityMember, CommunityPost, CommunityReaction, CommunityReport,
)
from app.models.profile import UserProfile
from app.services.communities.policy import DEFAULT_REACTIONS, RANK, CommunitySettings, Membership


def _aware(value: datetime | None) -> datetime | None:
    if value is not None and value.tzinfo is None:
        return value.replace(tzinfo=timezone.utc)
    return value


def reactions_of(community: Community) -> tuple[str, ...]:
    try:
        data = json.loads(community.allowed_reactions or "[]")
        values = tuple(str(x) for x in data if str(x).strip())
        return values or DEFAULT_REACTIONS
    except (ValueError, TypeError):
        return DEFAULT_REACTIONS


def settings_of(community: Community) -> CommunitySettings:
    return CommunitySettings(
        kind=community.kind,
        is_private=bool(community.is_private),
        join_mode=community.join_mode,
        comments_mode=community.comments_mode,
        post_permission=community.post_permission,
        polls_enabled=bool(community.polls_enabled),
        allowed_reactions=reactions_of(community),
    )


def membership_of(db: Session, community_id: int, user_id: int) -> tuple[CommunityMember | None, Membership]:
    row = (
        db.query(CommunityMember)
        .filter(CommunityMember.community_id == community_id, CommunityMember.user_id == user_id)
        .first()
    )
    if row is None:
        return None, Membership()
    muted_until = _aware(row.muted_until)
    muted = bool(muted_until and muted_until > datetime.now(timezone.utc))
    return row, Membership(role=row.role, status=row.status, muted=muted)


def audit(db: Session, community_id: int, actor_id: int | None, action: str, target_user_id: int | None = None, **details) -> None:
    db.add(
        CommunityAuditLog(
            community_id=community_id,
            actor_id=actor_id,
            action=action,
            target_user_id=target_user_id,
            details=json.dumps(details, ensure_ascii=False, default=str),
        )
    )


def nicknames(db: Session, user_ids: set[int]) -> dict[int, str | None]:
    if not user_ids:
        return {}
    rows = db.query(UserProfile.user_id, UserProfile.nickname).filter(UserProfile.user_id.in_(user_ids)).all()
    return {uid: nick for uid, nick in rows}


def delete_community_data(db: Session, community_id: int) -> None:
    """Удаляет сообщество со всем содержимым (явно: в SQLite каскады внешних ключей не работают)."""
    post_ids = [pid for (pid,) in db.query(CommunityPost.id).filter(CommunityPost.community_id == community_id)]
    if post_ids:
        db.query(CommunityReaction).filter(CommunityReaction.post_id.in_(post_ids)).delete(synchronize_session=False)
        db.query(CommunityComment).filter(CommunityComment.post_id.in_(post_ids)).delete(synchronize_session=False)
    db.query(CommunityReport).filter(CommunityReport.community_id == community_id).delete(synchronize_session=False)
    db.query(CommunityPost).filter(CommunityPost.community_id == community_id).delete(synchronize_session=False)
    db.query(CommunityAuditLog).filter(CommunityAuditLog.community_id == community_id).delete(synchronize_session=False)
    db.query(CommunityMember).filter(CommunityMember.community_id == community_id).delete(synchronize_session=False)
    db.query(Community).filter(Community.id == community_id).delete(synchronize_session=False)


def detach_user(db: Session, user_id: int) -> None:
    """Удаление аккаунта: владение передаётся самому старшему участнику, иначе сообщество удаляется.

    Публикации и комментарии остаются у сообщества с пометкой «удалённый пользователь» (автор = NULL):
    так истории обсуждений не разваливаются.
    """
    for community in db.query(Community).filter(Community.owner_id == user_id).all():
        candidates = (
            db.query(CommunityMember)
            .filter(
                CommunityMember.community_id == community.id,
                CommunityMember.user_id != user_id,
                CommunityMember.status == "active",
            )
            .all()
        )
        candidates.sort(key=lambda m: (-RANK.get(m.role, 0), m.joined_at or datetime.max.replace(tzinfo=timezone.utc)))
        if candidates:
            successor = candidates[0]
            successor.role = "owner"
            community.owner_id = successor.user_id
            audit(db, community.id, None, "owner_transferred_account_deleted", successor.user_id)
        else:
            delete_community_data(db, community.id)
    db.flush()
    db.query(CommunityReaction).filter(CommunityReaction.user_id == user_id).delete(synchronize_session=False)
    db.query(CommunityReport).filter(CommunityReport.reporter_id == user_id).delete(synchronize_session=False)
    db.query(CommunityReport).filter(CommunityReport.resolved_by == user_id).update({CommunityReport.resolved_by: None}, synchronize_session=False)
    db.query(CommunityMember).filter(CommunityMember.user_id == user_id).delete(synchronize_session=False)
    db.query(CommunityPost).filter(CommunityPost.author_id == user_id).update({CommunityPost.author_id: None}, synchronize_session=False)
    db.query(CommunityComment).filter(CommunityComment.author_id == user_id).update({CommunityComment.author_id: None}, synchronize_session=False)
    db.query(CommunityAuditLog).filter(CommunityAuditLog.actor_id == user_id).update({CommunityAuditLog.actor_id: None}, synchronize_session=False)
    db.query(Community).filter(Community.owner_id == user_id).update({Community.owner_id: None}, synchronize_session=False)
