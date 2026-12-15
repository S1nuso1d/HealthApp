"""Сообщества и каналы: создание, роли, настройки публикаций, реакции, комментарии, модерация."""

from __future__ import annotations

import json
from datetime import datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy import func
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.api.pagination import Page, page_params
from app.core.rate_limit import enforce_key_limit
from app.db.database import get_db
from app.models.community import (
    Community, CommunityAuditLog, CommunityComment, CommunityMember, CommunityPost, CommunityReaction, CommunityReport,
)
from app.models.user import User
from app.schemas.community import (
    AuditOut, BanBody, CommentCreate, CommentOut, CommentsToggleBody, CommunityCreate, CommunityOut,
    CommunitySettingsUpdate, MemberOut, MuteBody, PostCreate, PostOut, ReactionBody, ReportCreate, ReportOut,
    RoleBody, TransferBody,
)
from app.services.communities import policy as P
from app.services.communities.service import (
    audit, delete_community_data, membership_of, nicknames, reactions_of, settings_of,
)

router = APIRouter(prefix="/communities", tags=["Communities"])

MAX_PINNED = 3


# ---------- вспомогательное ----------

def _forbid(reason: str) -> HTTPException:
    return HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail=reason)


def _load(db: Session, community_id: int) -> Community:
    community = db.query(Community).filter(Community.id == community_id).first()
    if community is None:
        raise HTTPException(status_code=404, detail="Сообщество не найдено")
    return community


def _require(action: str, community: Community, membership: P.Membership) -> None:
    decision = P.can(action, settings_of(community), membership)
    if not decision.allowed:
        raise _forbid(decision.reason)


def _members_counts(db: Session, ids: list[int]) -> dict[int, int]:
    if not ids:
        return {}
    rows = (
        db.query(CommunityMember.community_id, func.count(CommunityMember.id))
        .filter(CommunityMember.community_id.in_(ids), CommunityMember.status == "active")
        .group_by(CommunityMember.community_id)
        .all()
    )
    return {cid: n for cid, n in rows}


def _community_out(c: Community, count: int, row: CommunityMember | None) -> CommunityOut:
    return CommunityOut(
        id=c.id, kind=c.kind, name=c.name, description=c.description or "", is_private=bool(c.is_private),
        join_mode=c.join_mode, comments_mode=c.comments_mode, post_permission=c.post_permission,
        polls_enabled=bool(c.polls_enabled), allowed_reactions=list(reactions_of(c)), members_count=count,
        my_role=row.role if row and row.status == "active" else None, my_status=row.status if row else None,
        created_at=c.created_at,
    )


def _one_out(db: Session, c: Community, user_id: int) -> CommunityOut:
    row, _ = membership_of(db, c.id, user_id)
    return _community_out(c, _members_counts(db, [c.id]).get(c.id, 0), row)


def _get_post(db: Session, community_id: int, post_id: int) -> CommunityPost:
    post = (
        db.query(CommunityPost)
        .filter(CommunityPost.id == post_id, CommunityPost.community_id == community_id, CommunityPost.deleted_at.is_(None))
        .first()
    )
    if post is None:
        raise HTTPException(status_code=404, detail="Публикация не найдена")
    return post


def _posts_out(db: Session, c: Community, posts: list[CommunityPost], user_id: int) -> list[PostOut]:
    ids = [p.id for p in posts]
    counts: dict[int, dict[str, int]] = {}
    mine: dict[int, str] = {}
    comment_counts: dict[int, int] = {}
    if ids:
        for post_id, emoji, n in (
            db.query(CommunityReaction.post_id, CommunityReaction.emoji, func.count(CommunityReaction.id))
            .filter(CommunityReaction.post_id.in_(ids))
            .group_by(CommunityReaction.post_id, CommunityReaction.emoji)
            .all()
        ):
            counts.setdefault(post_id, {})[emoji] = n
        for post_id, emoji in db.query(CommunityReaction.post_id, CommunityReaction.emoji).filter(
            CommunityReaction.post_id.in_(ids), CommunityReaction.user_id == user_id
        ):
            mine[post_id] = emoji
        for post_id, n in (
            db.query(CommunityComment.post_id, func.count(CommunityComment.id))
            .filter(CommunityComment.post_id.in_(ids), CommunityComment.deleted_at.is_(None))
            .group_by(CommunityComment.post_id)
            .all()
        ):
            comment_counts[post_id] = n
    order = list(reactions_of(c))
    names = nicknames(db, {p.author_id for p in posts if p.author_id})
    result = []
    for p in posts:
        raw = counts.get(p.id, {})
        ordered = {e: raw[e] for e in order if e in raw}
        ordered.update({e: n for e, n in raw.items() if e not in ordered})  # реакции, убранные из набора, остаются в счётчике
        result.append(
            PostOut(
                id=p.id, author_id=p.author_id, author_nickname=names.get(p.author_id) if p.author_id else None,
                text=p.text, pinned=bool(p.pinned),
                comments_enabled=c.comments_mode != "closed" and not p.comments_closed,
                comments_count=comment_counts.get(p.id, 0), reactions=ordered, my_reaction=mine.get(p.id),
                created_at=p.created_at, edited_at=p.edited_at,
            )
        )
    return result


def _rank_of_author(db: Session, community_id: int, author_id: int | None) -> str | None:
    if author_id is None:
        return None
    row, _ = membership_of(db, community_id, author_id)
    return row.role if row and row.status == "active" else None


# ---------- создание и просмотр ----------

@router.post("", response_model=CommunityOut, status_code=status.HTTP_201_CREATED, summary="Создать сообщество или канал")
def create_community(body: CommunityCreate, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    enforce_key_limit(f"community_create:{current_user.id}", "10/3600")
    try:
        P.validate_settings_values(kind=body.kind, join_mode=body.join_mode, comments_mode=body.comments_mode, post_permission=body.post_permission)
        reactions = P.validate_reactions(body.allowed_reactions) if body.allowed_reactions else P.DEFAULT_REACTIONS
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    community = Community(
        owner_id=current_user.id, kind=body.kind, name=body.name.strip(), description=body.description.strip(),
        is_private=body.is_private, join_mode=body.join_mode or ("request" if body.is_private else "open"),
        comments_mode=body.comments_mode,
        post_permission=body.post_permission or ("staff" if body.kind == "channel" else "members"),
        polls_enabled=body.polls_enabled, allowed_reactions=json.dumps(list(reactions), ensure_ascii=False),
    )
    db.add(community)
    db.flush()
    db.add(CommunityMember(community_id=community.id, user_id=current_user.id, role="owner", status="active"))
    audit(db, community.id, current_user.id, "create", name=community.name, kind=community.kind)
    db.commit()
    db.refresh(community)
    return _one_out(db, community, current_user.id)


@router.get("", response_model=list[CommunityOut], summary="Мои сообщества или поиск открытых")
def list_communities(
    scope: str = Query("mine", pattern="^(mine|discover)$"),
    q: str | None = Query(None, max_length=80),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
    page: Page = Depends(page_params(default=50, maximum=200)),
):
    query = db.query(Community)
    mine_ids = [cid for (cid,) in db.query(CommunityMember.community_id).filter(CommunityMember.user_id == current_user.id, CommunityMember.status == "active")]
    if scope == "mine":
        query = query.filter(Community.id.in_(mine_ids or [0]))
    else:
        query = query.filter(Community.is_private.is_(False))
        if mine_ids:
            query = query.filter(~Community.id.in_(mine_ids))
    if q and q.strip():
        query = query.filter(Community.name.ilike(f"%{q.strip()}%"))
    items = page.apply(query.order_by(Community.id.desc()))
    counts = _members_counts(db, [c.id for c in items])
    rows = {m.community_id: m for m in db.query(CommunityMember).filter(CommunityMember.user_id == current_user.id, CommunityMember.community_id.in_([c.id for c in items] or [0]))}
    return [_community_out(c, counts.get(c.id, 0), rows.get(c.id)) for c in items]


@router.get("/{community_id}", response_model=CommunityOut, summary="Карточка сообщества")
def get_community(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, membership = membership_of(db, community_id, current_user.id)
    # Закрытое сообщество показывает название и описание всем (чтобы можно было подать заявку), содержимое — только участникам
    if membership.status == "banned":
        raise _forbid("Вы заблокированы в этом сообществе")
    return _community_out(community, _members_counts(db, [community_id]).get(community_id, 0), row)


@router.patch("/{community_id}/settings", response_model=CommunityOut, summary="Настройки сообщества")
def update_settings(community_id: int, body: CommunitySettingsUpdate, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.EDIT_SETTINGS, community, membership)
    data = body.model_dump(exclude_unset=True)
    try:
        P.validate_settings_values(join_mode=data.get("join_mode"), comments_mode=data.get("comments_mode"), post_permission=data.get("post_permission"))
        if data.get("allowed_reactions") is not None:
            data["allowed_reactions"] = json.dumps(list(P.validate_reactions(data["allowed_reactions"])), ensure_ascii=False)
        elif "allowed_reactions" in data:
            data.pop("allowed_reactions")
    except ValueError as exc:
        raise HTTPException(status_code=422, detail=str(exc)) from exc
    if community.kind == "channel" and data.get("post_permission") == "members":
        raise HTTPException(status_code=422, detail="В канале публиковать могут только администраторы")
    changed = {}
    for key, value in data.items():
        if value is not None and getattr(community, key) != value:
            changed[key] = value
            setattr(community, key, value)
    if changed:
        audit(db, community_id, current_user.id, "settings_changed", **changed)
        db.commit()
    return _one_out(db, community, current_user.id)


@router.delete("/{community_id}", summary="Удалить сообщество (только владелец)")
def delete_community(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.DELETE_COMMUNITY, community, membership)
    delete_community_data(db, community_id)
    db.commit()
    return {"message": "Сообщество удалено"}


# ---------- вступление ----------

@router.post("/{community_id}/join", response_model=CommunityOut, summary="Вступить, подать заявку или принять приглашение")
def join(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, _ = membership_of(db, community_id, current_user.id)
    if row is not None:
        if row.status == "banned":
            raise _forbid("Вы заблокированы в этом сообществе")
        if row.status == "invited":
            row.status = "active"
            audit(db, community_id, current_user.id, "invite_accepted", current_user.id)
            db.commit()
        return _one_out(db, community, current_user.id)
    if community.join_mode == "invite":
        raise _forbid("Вступить можно только по приглашению администратора")
    new_status = "active" if community.join_mode == "open" else "pending"
    db.add(CommunityMember(community_id=community_id, user_id=current_user.id, role="member", status=new_status))
    audit(db, community_id, current_user.id, "joined" if new_status == "active" else "join_requested", current_user.id)
    db.commit()
    return _one_out(db, community, current_user.id)


@router.post("/{community_id}/leave", summary="Покинуть сообщество")
def leave(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    _load(db, community_id)
    row, _ = membership_of(db, community_id, current_user.id)
    if row is None or row.status == "banned":
        raise HTTPException(status_code=400, detail="Вы не участник этого сообщества")
    if row.role == "owner":
        raise HTTPException(status_code=400, detail="Владелец не может выйти: передайте владение или удалите сообщество")
    db.delete(row)
    db.commit()
    return {"message": "Вы вышли из сообщества"}


@router.post("/{community_id}/invite/{user_id}", summary="Пригласить пользователя")
def invite(community_id: int, user_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.APPROVE_REQUESTS, community, membership)
    if db.query(User.id).filter(User.id == user_id).first() is None:
        raise HTTPException(status_code=404, detail="Пользователь не найден")
    row, _ = membership_of(db, community_id, user_id)
    if row is not None:
        raise HTTPException(status_code=409, detail="Пользователь уже связан с этим сообществом")
    db.add(CommunityMember(community_id=community_id, user_id=user_id, role="member", status="invited"))
    audit(db, community_id, current_user.id, "invite_sent", user_id)
    db.commit()
    return {"message": "Приглашение отправлено"}


@router.get("/{community_id}/requests", response_model=list[MemberOut], summary="Заявки на вступление")
def list_requests(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.APPROVE_REQUESTS, community, membership)
    rows = db.query(CommunityMember).filter(CommunityMember.community_id == community_id, CommunityMember.status == "pending").order_by(CommunityMember.id).all()
    names = nicknames(db, {r.user_id for r in rows})
    return [MemberOut(user_id=r.user_id, nickname=names.get(r.user_id), role=r.role, status=r.status, joined_at=r.joined_at) for r in rows]


@router.post("/{community_id}/requests/{user_id}/{decision}", summary="Одобрить или отклонить заявку")
def decide_request(community_id: int, user_id: int, decision: str, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    if decision not in ("approve", "deny"):
        raise HTTPException(status_code=404, detail="Неизвестное действие")
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.APPROVE_REQUESTS, community, membership)
    row, _ = membership_of(db, community_id, user_id)
    if row is None or row.status != "pending":
        raise HTTPException(status_code=404, detail="Заявка не найдена")
    if decision == "approve":
        row.status = "active"
    else:
        db.delete(row)
    audit(db, community_id, current_user.id, f"request_{decision}", user_id)
    db.commit()
    return {"message": "Готово"}


# ---------- участники и модерация ----------

@router.get("/{community_id}/members", response_model=list[MemberOut], summary="Участники")
def list_members(
    community_id: int,
    state: str = Query("active", pattern="^(active|banned)$"),
    db: Session = Depends(get_db),
    current_user: User = Depends(get_current_user),
    page: Page = Depends(page_params(default=100, maximum=500)),
):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.VIEW, community, membership)
    if state == "banned":
        _require(P.MODERATE_MEMBERS, community, membership)
    rows = page.apply(
        db.query(CommunityMember).filter(CommunityMember.community_id == community_id, CommunityMember.status == state).order_by(CommunityMember.id)
    )
    rows.sort(key=lambda r: -P.RANK.get(r.role, 0))
    names = nicknames(db, {r.user_id for r in rows})
    return [MemberOut(user_id=r.user_id, nickname=names.get(r.user_id), role=r.role, status=r.status, muted_until=r.muted_until, joined_at=r.joined_at) for r in rows]


def _target(db: Session, community_id: int, actor: User, target_id: int, community: Community, action: str = P.MODERATE_MEMBERS):
    """Проверяет права на действие над участником. Возвращает (строка участника | None, его роль | None)."""
    if target_id == actor.id:
        raise HTTPException(status_code=400, detail="Это действие нельзя применить к себе")
    _, membership = membership_of(db, community_id, actor.id)
    _require(action, community, membership)
    row, _ = membership_of(db, community_id, target_id)
    decision = P.can_manage_member(membership.role, row.role if row else None)  # type: ignore[arg-type]
    if not decision.allowed:
        raise _forbid(decision.reason)
    return row, membership


@router.put("/{community_id}/members/{user_id}/role", summary="Назначить роль")
def set_role(community_id: int, user_id: int, body: RoleBody, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.SET_ROLES, community, membership)
    row, _ = membership_of(db, community_id, user_id)
    if row is None or row.status != "active":
        raise HTTPException(status_code=404, detail="Участник не найден")
    decision = P.can_assign_role(membership.role, row.role, body.role)  # type: ignore[arg-type]
    if not decision.allowed:
        raise _forbid(decision.reason)
    previous = row.role
    row.role = body.role
    audit(db, community_id, current_user.id, "role_changed", user_id, previous=previous, new=body.role)
    db.commit()
    return {"message": "Роль изменена"}


@router.post("/{community_id}/transfer", summary="Передать владение")
def transfer(community_id: int, body: TransferBody, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    owner_row, membership = membership_of(db, community_id, current_user.id)
    if membership.role != "owner":
        raise _forbid("Передать владение может только владелец")
    target, _ = membership_of(db, community_id, body.user_id)
    if target is None or target.status != "active" or target.user_id == current_user.id:
        raise HTTPException(status_code=400, detail="Новым владельцем может стать другой активный участник")
    owner_row.role = "admin"
    target.role = "owner"
    community.owner_id = target.user_id
    audit(db, community_id, current_user.id, "ownership_transferred", target.user_id)
    db.commit()
    return {"message": "Владение передано"}


@router.post("/{community_id}/members/{user_id}/mute", summary="Запретить писать на время")
def mute(community_id: int, user_id: int, body: MuteBody, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, _ = _target(db, community_id, current_user, user_id, community)
    if row is None or row.status != "active":
        raise HTTPException(status_code=404, detail="Участник не найден")
    row.muted_until = datetime.now(timezone.utc) + timedelta(minutes=body.minutes)
    audit(db, community_id, current_user.id, "muted", user_id, minutes=body.minutes)
    db.commit()
    return {"message": "Участник временно не может писать"}


@router.delete("/{community_id}/members/{user_id}/mute", summary="Снять ограничение на сообщения")
def unmute(community_id: int, user_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, _ = _target(db, community_id, current_user, user_id, community)
    if row is None:
        raise HTTPException(status_code=404, detail="Участник не найден")
    row.muted_until = None
    audit(db, community_id, current_user.id, "unmuted", user_id)
    db.commit()
    return {"message": "Ограничение снято"}


@router.post("/{community_id}/members/{user_id}/ban", summary="Заблокировать")
def ban(community_id: int, user_id: int, body: BanBody, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, _ = _target(db, community_id, current_user, user_id, community)
    if row is None:
        if db.query(User.id).filter(User.id == user_id).first() is None:
            raise HTTPException(status_code=404, detail="Пользователь не найден")
        row = CommunityMember(community_id=community_id, user_id=user_id, role="member")
        db.add(row)
    row.status = "banned"
    row.role = "member"
    row.ban_reason = body.reason.strip() or None
    audit(db, community_id, current_user.id, "banned", user_id, reason=row.ban_reason)
    db.commit()
    return {"message": "Пользователь заблокирован"}


@router.delete("/{community_id}/members/{user_id}/ban", summary="Разблокировать")
def unban(community_id: int, user_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, _ = _target(db, community_id, current_user, user_id, community)
    if row is None or row.status != "banned":
        raise HTTPException(status_code=404, detail="Пользователь не заблокирован")
    db.delete(row)
    audit(db, community_id, current_user.id, "unbanned", user_id)
    db.commit()
    return {"message": "Пользователь разблокирован"}


@router.delete("/{community_id}/members/{user_id}", summary="Исключить из сообщества")
def kick(community_id: int, user_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    row, _ = _target(db, community_id, current_user, user_id, community)
    if row is None:
        raise HTTPException(status_code=404, detail="Участник не найден")
    db.delete(row)
    audit(db, community_id, current_user.id, "kicked", user_id)
    db.commit()
    return {"message": "Участник исключён"}


# ---------- публикации ----------

@router.post("/{community_id}/posts", response_model=PostOut, status_code=status.HTTP_201_CREATED, summary="Опубликовать")
def create_post(community_id: int, body: PostCreate, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.POST, community, membership)
    enforce_key_limit(f"community_post:{current_user.id}", "30/600")
    post = CommunityPost(community_id=community_id, author_id=current_user.id, text=body.text.strip())
    db.add(post)
    db.commit()
    db.refresh(post)
    return _posts_out(db, community, [post], current_user.id)[0]


@router.get("/{community_id}/posts", response_model=list[PostOut], summary="Лента сообщества")
def list_posts(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user), page: Page = Depends(page_params(default=30, maximum=100))):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.VIEW, community, membership)
    posts = page.apply(
        db.query(CommunityPost)
        .filter(CommunityPost.community_id == community_id, CommunityPost.deleted_at.is_(None))
        .order_by(CommunityPost.pinned.desc(), CommunityPost.created_at.desc(), CommunityPost.id.desc())
    )
    return _posts_out(db, community, posts, current_user.id)


@router.patch("/{community_id}/posts/{post_id}", response_model=PostOut, summary="Изменить свою публикацию")
def edit_post(community_id: int, post_id: int, body: PostCreate, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    if post.author_id != current_user.id:
        raise _forbid("Изменять можно только свои публикации")
    post.text = body.text.strip()
    post.edited_at = datetime.now(timezone.utc)
    db.commit()
    return _posts_out(db, community, [post], current_user.id)[0]


def _may_remove(db: Session, community: Community, membership: P.Membership, actor_id: int, author_id: int | None) -> None:
    """Автор удаляет своё; модераторы и выше — чужое, но не публикации равной или более высокой роли."""
    if author_id == actor_id:
        return
    _require(P.DELETE_OTHERS_CONTENT, community, membership)
    decision = P.can_manage_member(membership.role, _rank_of_author(db, community.id, author_id))  # type: ignore[arg-type]
    if not decision.allowed:
        raise _forbid(decision.reason)


@router.delete("/{community_id}/posts/{post_id}", summary="Удалить публикацию")
def delete_post(community_id: int, post_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _may_remove(db, community, membership, current_user.id, post.author_id)
    post.deleted_at = datetime.now(timezone.utc)
    post.pinned = False
    if post.author_id != current_user.id:
        audit(db, community_id, current_user.id, "post_deleted", post.author_id, post_id=post_id)
    db.commit()
    return {"message": "Публикация удалена"}


@router.put("/{community_id}/posts/{post_id}/pin", summary="Закрепить или открепить")
def pin_post(community_id: int, post_id: int, pinned: bool = Query(True), db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.PIN, community, membership)
    if pinned and not post.pinned:
        count = db.query(func.count(CommunityPost.id)).filter(CommunityPost.community_id == community_id, CommunityPost.pinned.is_(True), CommunityPost.deleted_at.is_(None)).scalar()
        if count >= MAX_PINNED:
            raise HTTPException(status_code=409, detail=f"Закрепить можно не больше {MAX_PINNED} публикаций")
    post.pinned = pinned
    audit(db, community_id, current_user.id, "post_pinned" if pinned else "post_unpinned", post.author_id, post_id=post_id)
    db.commit()
    return {"message": "Готово"}


@router.put("/{community_id}/posts/{post_id}/comments", summary="Открыть или закрыть комментарии к одной публикации")
def toggle_post_comments(community_id: int, post_id: int, body: CommentsToggleBody, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    _, membership = membership_of(db, community_id, current_user.id)
    if post.author_id != current_user.id:
        _require(P.EDIT_SETTINGS, community, membership)
    post.comments_closed = body.closed
    if post.author_id != current_user.id:
        audit(db, community_id, current_user.id, "post_comments_closed" if body.closed else "post_comments_opened", post.author_id, post_id=post_id)
    db.commit()
    return {"message": "Готово"}


# ---------- реакции ----------

@router.put("/{community_id}/posts/{post_id}/reaction", response_model=PostOut, summary="Поставить или заменить свою реакцию")
def react(community_id: int, post_id: int, body: ReactionBody, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.REACT, community, membership)
    emoji = body.emoji.strip()
    decision = P.reaction_allowed(emoji, settings_of(community))
    if not decision.allowed:
        raise _forbid(decision.reason)
    existing = db.query(CommunityReaction).filter(CommunityReaction.post_id == post_id, CommunityReaction.user_id == current_user.id).first()
    if existing is None:
        db.add(CommunityReaction(post_id=post_id, user_id=current_user.id, emoji=emoji))
    else:
        existing.emoji = emoji
    db.commit()
    return _posts_out(db, community, [post], current_user.id)[0]


@router.delete("/{community_id}/posts/{post_id}/reaction", response_model=PostOut, summary="Убрать свою реакцию")
def remove_reaction(community_id: int, post_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    db.query(CommunityReaction).filter(CommunityReaction.post_id == post_id, CommunityReaction.user_id == current_user.id).delete()
    db.commit()
    return _posts_out(db, community, [post], current_user.id)[0]


# ---------- комментарии ----------

@router.post("/{community_id}/posts/{post_id}/comments", response_model=CommentOut, status_code=status.HTTP_201_CREATED, summary="Прокомментировать")
def add_comment(community_id: int, post_id: int, body: CommentCreate, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    post = _get_post(db, community_id, post_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.COMMENT, community, membership)
    if post.comments_closed:
        raise _forbid("Комментарии к этой публикации закрыты")
    enforce_key_limit(f"community_comment:{current_user.id}", "60/600")
    comment = CommunityComment(post_id=post_id, author_id=current_user.id, text=body.text.strip())
    db.add(comment)
    db.commit()
    db.refresh(comment)
    names = nicknames(db, {current_user.id})
    return CommentOut(id=comment.id, author_id=comment.author_id, author_nickname=names.get(current_user.id), text=comment.text, created_at=comment.created_at)


@router.get("/{community_id}/posts/{post_id}/comments", response_model=list[CommentOut], summary="Комментарии")
def list_comments(community_id: int, post_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user), page: Page = Depends(page_params(default=100, maximum=300))):
    community = _load(db, community_id)
    _get_post(db, community_id, post_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.VIEW, community, membership)
    rows = page.apply(db.query(CommunityComment).filter(CommunityComment.post_id == post_id, CommunityComment.deleted_at.is_(None)).order_by(CommunityComment.id))
    names = nicknames(db, {r.author_id for r in rows if r.author_id})
    return [CommentOut(id=r.id, author_id=r.author_id, author_nickname=names.get(r.author_id) if r.author_id else None, text=r.text, created_at=r.created_at) for r in rows]


@router.delete("/{community_id}/posts/{post_id}/comments/{comment_id}", summary="Удалить комментарий")
def delete_comment(community_id: int, post_id: int, comment_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _get_post(db, community_id, post_id)
    comment = db.query(CommunityComment).filter(CommunityComment.id == comment_id, CommunityComment.post_id == post_id, CommunityComment.deleted_at.is_(None)).first()
    if comment is None:
        raise HTTPException(status_code=404, detail="Комментарий не найден")
    _, membership = membership_of(db, community_id, current_user.id)
    _may_remove(db, community, membership, current_user.id, comment.author_id)
    comment.deleted_at = datetime.now(timezone.utc)
    if comment.author_id != current_user.id:
        audit(db, community_id, current_user.id, "comment_deleted", comment.author_id, comment_id=comment_id)
    db.commit()
    return {"message": "Комментарий удалён"}


# ---------- жалобы и журнал ----------

@router.post("/{community_id}/reports", response_model=ReportOut, status_code=status.HTTP_201_CREATED, summary="Пожаловаться на публикацию или комментарий")
def report(community_id: int, body: ReportCreate, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.VIEW, community, membership)
    if (body.post_id is None) == (body.comment_id is None):
        raise HTTPException(status_code=422, detail="Укажите либо публикацию, либо комментарий")
    if body.post_id is not None:
        _get_post(db, community_id, body.post_id)
    else:
        comment = db.query(CommunityComment).join(CommunityPost, CommunityComment.post_id == CommunityPost.id).filter(CommunityComment.id == body.comment_id, CommunityPost.community_id == community_id, CommunityComment.deleted_at.is_(None)).first()
        if comment is None:
            raise HTTPException(status_code=404, detail="Комментарий не найден")
    enforce_key_limit(f"community_report:{current_user.id}", "20/3600")
    duplicate = db.query(CommunityReport).filter(CommunityReport.community_id == community_id, CommunityReport.reporter_id == current_user.id, CommunityReport.post_id == body.post_id, CommunityReport.comment_id == body.comment_id, CommunityReport.status == "open").first()
    if duplicate is not None:
        return ReportOut(id=duplicate.id, reporter_id=duplicate.reporter_id, post_id=duplicate.post_id, comment_id=duplicate.comment_id, reason=duplicate.reason, status=duplicate.status, created_at=duplicate.created_at)
    item = CommunityReport(community_id=community_id, reporter_id=current_user.id, post_id=body.post_id, comment_id=body.comment_id, reason=body.reason.strip())
    db.add(item)
    db.commit()
    db.refresh(item)
    return ReportOut(id=item.id, reporter_id=item.reporter_id, post_id=item.post_id, comment_id=item.comment_id, reason=item.reason, status=item.status, created_at=item.created_at)


@router.get("/{community_id}/reports", response_model=list[ReportOut], summary="Жалобы (модераторам)")
def list_reports(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user), page: Page = Depends(page_params(default=50, maximum=200))):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.HANDLE_REPORTS, community, membership)
    rows = page.apply(db.query(CommunityReport).filter(CommunityReport.community_id == community_id, CommunityReport.status == "open").order_by(CommunityReport.id.desc()))
    return [ReportOut(id=r.id, reporter_id=r.reporter_id, post_id=r.post_id, comment_id=r.comment_id, reason=r.reason, status=r.status, created_at=r.created_at) for r in rows]


@router.post("/{community_id}/reports/{report_id}/{action}", summary="Обработать жалобу: dismiss или delete_content")
def resolve_report(community_id: int, report_id: int, action: str, db: Session = Depends(get_db), current_user: User = Depends(get_current_user)):
    if action not in ("dismiss", "delete_content"):
        raise HTTPException(status_code=404, detail="Неизвестное действие")
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.HANDLE_REPORTS, community, membership)
    item = db.query(CommunityReport).filter(CommunityReport.id == report_id, CommunityReport.community_id == community_id, CommunityReport.status == "open").first()
    if item is None:
        raise HTTPException(status_code=404, detail="Жалоба не найдена")
    if action == "delete_content":
        target = db.query(CommunityPost).filter(CommunityPost.id == item.post_id).first() if item.post_id else db.query(CommunityComment).filter(CommunityComment.id == item.comment_id).first()
        if target is not None and target.deleted_at is None:
            _may_remove(db, community, membership, current_user.id, target.author_id)
            target.deleted_at = datetime.now(timezone.utc)
    item.status = "dismissed" if action == "dismiss" else "resolved"
    item.resolved_by = current_user.id
    audit(db, community_id, current_user.id, f"report_{action}", None, report_id=report_id)
    db.commit()
    return {"message": "Жалоба обработана"}


@router.get("/{community_id}/audit", response_model=list[AuditOut], summary="История действий администраторов")
def audit_log(community_id: int, db: Session = Depends(get_db), current_user: User = Depends(get_current_user), page: Page = Depends(page_params(default=50, maximum=200))):
    community = _load(db, community_id)
    _, membership = membership_of(db, community_id, current_user.id)
    _require(P.VIEW_AUDIT, community, membership)
    rows = page.apply(db.query(CommunityAuditLog).filter(CommunityAuditLog.community_id == community_id).order_by(CommunityAuditLog.id.desc()))
    result = []
    for r in rows:
        try:
            details = json.loads(r.details or "{}")
        except ValueError:
            details = {}
        result.append(AuditOut(id=r.id, actor_id=r.actor_id, action=r.action, target_user_id=r.target_user_id, details=details, created_at=r.created_at))
    return result
