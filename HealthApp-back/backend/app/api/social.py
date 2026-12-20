from __future__ import annotations

import json
from datetime import datetime, timedelta, timezone

import anyio.to_thread
from fastapi import APIRouter, Depends, HTTPException, Query, File, UploadFile
from fastapi.responses import FileResponse
from pydantic import BaseModel, Field
from sqlalchemy import or_, func
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.api.deps import get_current_user
from app.core.rate_limit import upload_rate_limit
from app.db.database import get_db
from app.models.activity import ActivityRecord
from app.models.gamification import UserAchievement
from app.models.profile import UserProfile
from app.models.social import (
    FeedPost,
    FeedReaction,
    FeedComment,
    Friendship,
    UserPrivacySettings,
    Challenge,
    ChallengeParticipant,
    UserBlock,
    FeedStory,
    FeedStoryView,
    Club,
    ClubMember,
    ClubJoinRequest,
    ClubRestriction,
    ClubReport,
    ClubAuditLog,
    ClubPost,
    ClubPollVote as ClubPollVoteModel,
    ClubPostReaction,
    ClubComment,
    ClubNotification,
)
from app.models.user import User
from app.services import challenge_progress_service
from app.services.profile_display import public_display_name
from app.services.user_search import user_matches_search_query
router = APIRouter(prefix="/social", tags=["Social"])


def _as_utc_aware(dt: datetime | None) -> datetime | None:
    if dt is None:
        return None
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


class PrivacyUpdate(BaseModel):
    profile_visibility: str = Field(default="friends", pattern="^(public|friends|private)$")
    feed_visibility: str = Field(default="friends", pattern="^(public|friends|private)$")
    show_activity_to_friends: bool = True
    show_achievements_to_friends: bool = True


class FriendRequestBody(BaseModel):
    user_id: int


class FeedPostCreate(BaseModel):
    body: str | None = None
    media_url: str | None = None
    media_type: str | None = Field(default=None, pattern="^(image|video)$")
    activity_id: int | None = None
    visibility: str = Field(default="friends", pattern="^(public|friends|private)$")


class FeedReactionBody(BaseModel):
    emoji: str = Field(..., min_length=1, max_length=16)


class FeedCommentCreate(BaseModel):
    text: str = Field(..., min_length=1, max_length=1000)


ALLOWED_REACTIONS = frozenset({"👍", "❤️", "🔥", "👏", "😊"})

class ChallengeCreate(BaseModel):
    title: str = Field(min_length=1, max_length=128)
    description: str | None = None
    # Список типов задаётся сервисом расчёта прогресса: если тип не умеют считать,
    # челлендж навсегда останется с нулевым прогрессом.
    challenge_type: str = Field(
        pattern=f"^({'|'.join(sorted(challenge_progress_service.SUPPORTED_TYPES))})$"
    )
    target_value: int = Field(gt=0)
    is_group: bool = False
    duration_days: int = Field(default=7, gt=0, le=30)

class ChallengeResponse(BaseModel):
    id: int
    title: str
    description: str | None
    challenge_type: str
    target_value: int
    is_group: bool
    creator_id: int
    start_date: str
    end_date: str
    participants_count: int
    my_progress: int | None = None


class ClubCreate(BaseModel):
    name: str = Field(min_length=2, max_length=128)
    description: str | None = Field(default=None, max_length=4000)
    avatar_url: str | None = Field(default=None, max_length=512)
    rules: str | None = Field(default=None, max_length=4000)
    visibility: str = Field(default="public", pattern="^(public|private)$")
    comments_enabled: bool = True
    posting_policy: str = Field(default="all_members", pattern="^(all_members|admins_moderators)$")
    allowed_reactions: list[str] | None = None


class ClubResponse(BaseModel):
    id: int
    name: str
    description: str | None
    avatar_url: str | None
    rules: str | None
    creator_id: int
    owner_id: int | None = None
    members_count: int
    is_member: bool
    visibility: str = "public"
    comments_enabled: bool = True
    posting_policy: str = "all_members"
    allowed_reactions: list[str] = Field(default_factory=list)


class ClubMemberResponse(BaseModel):
    id: int
    club_id: int
    user: dict
    role: str
    joined_at: str


class ClubUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=2, max_length=128)
    description: str | None = Field(default=None, max_length=4000)
    avatar_url: str | None = Field(default=None, max_length=512)
    rules: str | None = Field(default=None, max_length=4000)
    visibility: str | None = Field(default=None, pattern="^(public|private)$")
    comments_enabled: bool | None = None
    posting_policy: str | None = Field(default=None, pattern="^(all_members|admins_moderators)$")
    allowed_reactions: list[str] | None = None


class ClubMemberRoleUpdate(BaseModel):
    role: str = Field(pattern="^(admin|moderator|member)$")


class ClubJoinRequestResponse(BaseModel):
    id: int
    club_id: int
    user: dict
    status: str
    created_at: str
    reviewed_at: str | None = None


class ClubRestrictionCreate(BaseModel):
    restriction_type: str = Field(pattern="^(ban|mute)$")
    reason: str = Field(min_length=1, max_length=500)
    ends_at: datetime | None = None


class ClubRestrictionResponse(BaseModel):
    id: int
    club_id: int
    user_id: int
    restriction_type: str
    reason: str
    starts_at: str
    ends_at: str | None = None
    actor_id: int | None = None
    revoked_at: str | None = None


class ClubReportCreate(BaseModel):
    target_type: str = Field(pattern="^(post|comment|member)$")
    target_id: int = Field(gt=0)
    reason: str = Field(min_length=1, max_length=128)
    description: str | None = Field(default=None, max_length=1000)


class ClubReportReview(BaseModel):
    status: str = Field(pattern="^(reviewed|dismissed|actioned)$")
    review_note: str | None = Field(default=None, max_length=1000)


class ClubReportResponse(BaseModel):
    id: int
    club_id: int
    reporter_id: int
    target_type: str
    target_id: int
    reason: str
    description: str | None = None
    status: str
    reviewer_id: int | None = None
    review_note: str | None = None
    created_at: str
    updated_at: str | None = None


class ClubOwnershipTransfer(BaseModel):
    user_id: int = Field(gt=0)


class ClubNotificationResponse(BaseModel):
    id: int
    club_id: int
    event_type: str
    title: str
    message: str
    club_name: str
    created_at: str


class ClubPostCreate(BaseModel):
    post_type: str = Field(default="discussion", pattern="^(discussion|achievement|poll)$")
    body: str | None = Field(default=None, max_length=5000)
    poll_options: list[str] | None = Field(default=None, min_length=2, max_length=10)


class ClubPostResponse(BaseModel):
    id: int
    club_id: int
    user: dict
    post_type: str
    body: str | None
    poll_options: list[str] | None = None
    poll_votes: dict[str, int] | None = None
    my_vote: str | None = None
    created_at: str
    comments_count: int = 0
    reactions: dict[str, int] = Field(default_factory=dict)


class ClubPollVote(BaseModel):
    option: str


class ClubCommentCreate(BaseModel):
    text: str = Field(..., min_length=1, max_length=1000)


class ClubCommentResponse(BaseModel):
    id: int
    post_id: int
    user: dict
    text: str
    created_at: str


class ClubReactionCreate(BaseModel):
    emoji: str = Field(..., min_length=1, max_length=16)


def _privacy(db: Session, user_id: int) -> UserPrivacySettings:
    row = db.query(UserPrivacySettings).filter(UserPrivacySettings.user_id == user_id).first()
    if not row:
        row = UserPrivacySettings(user_id=user_id)
        db.add(row)
        db.commit()
        db.refresh(row)
    return row


def _are_friends(db: Session, a: int, b: int) -> bool:
    if a == b:
        return True
    return (
        db.query(Friendship)
        .filter(
            Friendship.status == "accepted",
            or_(
                (Friendship.requester_id == a) & (Friendship.addressee_id == b),
                (Friendship.requester_id == b) & (Friendship.addressee_id == a),
            ),
        )
        .first()
        is not None
    )


def _is_blocked(db: Session, user_a: int, user_b: int) -> bool:
    if user_a == user_b:
        return False
    return (
        db.query(UserBlock)
        .filter(
            or_(
                (UserBlock.blocker_id == user_a) & (UserBlock.blocked_id == user_b),
                (UserBlock.blocker_id == user_b) & (UserBlock.blocked_id == user_a),
            )
        )
        .first()
        is not None
    )

def _share_club(db: Session, a: int, b: int) -> bool:
    if a == b:
        return True
    club_ids = [
        row[0]
        for row in db.query(ClubMember.club_id).filter(ClubMember.user_id == a).all()
    ]
    if not club_ids:
        return False
    shared_memberships = (
        db.query(ClubMember)
        .filter(ClubMember.user_id == b, ClubMember.club_id.in_(club_ids))
        .all()
    )
    return any(
        not _active_restriction(db, membership.club_id, a, "ban")
        and not _active_restriction(db, membership.club_id, b, "ban")
        for membership in shared_memberships
    )


def _can_view_profile(db: Session, viewer_id: int, target_id: int) -> bool:
    if viewer_id == target_id:
        return True
    if _is_blocked(db, viewer_id, target_id):
        return False
    p = _privacy(db, target_id)
    if p.profile_visibility == "public":
        return True
    if p.profile_visibility == "private":
        return False
    return _are_friends(db, viewer_id, target_id) or _share_club(db, viewer_id, target_id)


def _can_view_feed(db: Session, viewer_id: int, author_id: int, post_visibility: str) -> bool:
    if viewer_id == author_id:
        return True
    if _is_blocked(db, viewer_id, author_id):
        return False
    vis = post_visibility or "friends"
    if vis == "public":
        return True
    if vis == "private":
        return False
    privacy = _privacy(db, author_id)
    if privacy.feed_visibility == "private":
        return False
    if privacy.feed_visibility == "public":
        return True
    return _are_friends(db, viewer_id, author_id) or _share_club(db, viewer_id, author_id)


def _activity_payload(a: ActivityRecord) -> dict:
    return {
        "id": a.id,
        "activity_type": a.activity_type,
        "duration_minutes": a.duration_minutes,
        "calories_burned": float(a.calories_burned or 0),
        "steps": a.steps,
        "distance_km": float(a.distance_km) if a.distance_km is not None else None,
        "start_time": a.start_time.isoformat() if a.start_time else None,
    }


def _reactions_for_posts(db: Session, post_ids: list[int], viewer_id: int) -> dict[int, dict]:
    if not post_ids:
        return {}
    rows = db.query(FeedReaction).filter(FeedReaction.post_id.in_(post_ids)).all()
    by_post: dict[int, list[FeedReaction]] = {}
    for r in rows:
        by_post.setdefault(r.post_id, []).append(r)
    out: dict[int, dict] = {}
    for pid, reacts in by_post.items():
        counts: dict[str, int] = {}
        my_reaction = None
        for r in reacts:
            counts[r.emoji] = counts.get(r.emoji, 0) + 1
            if r.user_id == viewer_id:
                my_reaction = r.emoji
        out[pid] = {
            "counts": [{"emoji": e, "count": c} for e, c in sorted(counts.items(), key=lambda x: -x[1])],
            "total": sum(counts.values()),
            "my_reaction": my_reaction,
        }
    return out


class PostContext:
    """Данные для пачки постов, собранные заранее.

    Без этого сериализация одной ленты из 40 постов делала около 160 запросов:
    автор, профиль автора, тренировка и счётчик комментариев на каждый пост.
    """

    __slots__ = ("profiles", "activities", "comment_counts")

    def __init__(
        self,
        profiles: dict[int, UserProfile],
        activities: dict[int, ActivityRecord],
        comment_counts: dict[int, int],
    ) -> None:
        self.profiles = profiles
        self.activities = activities
        self.comment_counts = comment_counts


def _prefetch_post_context(db: Session, posts: list[FeedPost]) -> PostContext:
    user_ids = {p.user_id for p in posts if p.user_id}
    activity_ids = {p.activity_id for p in posts if p.activity_id}
    post_ids = [p.id for p in posts]

    profiles: dict[int, UserProfile] = {}
    if user_ids:
        profiles = {
            row.user_id: row
            for row in db.query(UserProfile)
            .filter(UserProfile.user_id.in_(user_ids))
            .all()
        }

    activities: dict[int, ActivityRecord] = {}
    if activity_ids:
        activities = {
            row.id: row
            for row in db.query(ActivityRecord)
            .filter(ActivityRecord.id.in_(activity_ids))
            .all()
        }

    comment_counts: dict[int, int] = {}
    if post_ids:
        comment_counts = dict(
            db.query(FeedComment.post_id, func.count(FeedComment.id))
            .filter(FeedComment.post_id.in_(post_ids))
            .group_by(FeedComment.post_id)
            .all()
        )

    return PostContext(profiles, activities, comment_counts)


def _users_by_ids(db: Session, user_ids: set[int]) -> dict[int, User]:
    if not user_ids:
        return {}
    return {row.id: row for row in db.query(User).filter(User.id.in_(user_ids)).all()}


def _serialize_post(
    db: Session,
    p: FeedPost,
    author: User,
    viewer_id: int,
    reaction_meta: dict | None = None,
    context: PostContext | None = None,
) -> dict:
    act = None
    if p.activity_id:
        if context is not None:
            a = context.activities.get(p.activity_id)
        else:
            a = db.query(ActivityRecord).filter(ActivityRecord.id == p.activity_id).first()
        if a:
            act = _activity_payload(a)
    meta = reaction_meta or {"counts": [], "total": 0, "my_reaction": None}
    if context is not None:
        comments_count = context.comment_counts.get(p.id, 0)
    else:
        comments_count = db.query(FeedComment).filter(FeedComment.post_id == p.id).count()
    return {
        "id": p.id,
        "author": _user_card(
            db,
            author,
            viewer_id,
            profiles=context.profiles if context is not None else None,
        ),
        "body": p.body,
        "media_url": p.media_url,
        "media_type": p.media_type,
        "activity": act,
        "activity_id": p.activity_id,
        "created_at": p.created_at.isoformat() if p.created_at else None,
        "reactions": meta["counts"],
        "reaction_total": meta["total"],
        "my_reaction": meta["my_reaction"],
        "comments_count": comments_count,
    }


def _user_card(
    db: Session,
    user: User,
    viewer_id: int,
    profiles: dict[int, UserProfile] | None = None,
    community_context: bool = False,
) -> dict:
    if profiles is not None:
        profile = profiles.get(user.id)
    else:
        profile = db.query(UserProfile).filter(UserProfile.user_id == user.id).first()
    nick = (profile.nickname or "").strip() if profile else ""
    display_name = (
        (nick or "Участник сообщества")
        if community_context
        else public_display_name(profile, user)
    )
    return {
        "user_id": user.id,
        "display_name": display_name,
        "nickname": nick or None,
        "first_name": None if community_context else ((profile.first_name or "").strip() or None if profile else None),
        "last_name": None if community_context else ((profile.last_name or "").strip() or None if profile else None),
        "goal": None if community_context else (profile.goal if profile else None),
        "age": None if community_context else (profile.age if profile and profile.age and profile.age > 0 else None),
        "has_avatar": bool(profile and profile.has_avatar),
        "is_self": user.id == viewer_id,
    }


@router.get("/privacy")
def get_privacy(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    p = _privacy(db, current_user.id)
    return {
        "profile_visibility": p.profile_visibility,
        "feed_visibility": p.feed_visibility,
        "show_activity_to_friends": p.show_activity_to_friends,
        "show_achievements_to_friends": p.show_achievements_to_friends,
    }


@router.put("/privacy")
def update_privacy(
    body: PrivacyUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    p = _privacy(db, current_user.id)
    p.profile_visibility = body.profile_visibility
    p.feed_visibility = body.feed_visibility
    p.show_activity_to_friends = body.show_activity_to_friends
    p.show_achievements_to_friends = body.show_achievements_to_friends
    db.commit()
    return get_privacy(current_user=current_user, db=db)


@router.get("/users/search")
def search_users(
    q: str = Query(..., min_length=2, max_length=64),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(User, UserProfile)
        .outerjoin(UserProfile, UserProfile.user_id == User.id)
        .filter(User.id != current_user.id)
        .limit(500)
        .all()
    )
    matched: list[User] = []
    for user, profile in rows:
        if _is_blocked(db, current_user.id, user.id):
            continue
        if user_matches_search_query(user, profile, q):
            matched.append(user)
    return {"users": [_user_card(db, u, current_user.id) for u in matched[:20]]}


@router.get("/friends")
def list_friends(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    rows = (
        db.query(Friendship)
        .filter(
            Friendship.status == "accepted",
            or_(
                Friendship.requester_id == current_user.id,
                Friendship.addressee_id == current_user.id,
            ),
        )
        .all()
    )
    friends = []
    for f in rows:
        fid = f.addressee_id if f.requester_id == current_user.id else f.requester_id
        if _is_blocked(db, current_user.id, fid):
            continue
        u = db.query(User).filter(User.id == fid).first()
        if u:
            friends.append(_user_card(db, u, current_user.id))
    return {"friends": friends}


@router.get("/friends/pending")
def pending_requests(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    incoming = (
        db.query(Friendship)
        .filter(Friendship.addressee_id == current_user.id, Friendship.status == "pending")
        .all()
    )
    out = []
    for f in incoming:
        if _is_blocked(db, current_user.id, f.requester_id):
            continue
        u = db.query(User).filter(User.id == f.requester_id).first()
        if u:
            out.append({**_user_card(db, u, current_user.id), "friendship_id": f.id})
    return {"incoming": out}


@router.post("/friends/request")
def request_friend(
    body: FriendRequestBody,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if body.user_id == current_user.id:
        raise HTTPException(400, detail="Нельзя добавить себя")
    if _is_blocked(db, current_user.id, body.user_id):
        raise HTTPException(403, detail="Действие недоступно")
    target = db.query(User).filter(User.id == body.user_id).first()
    if not target:
        raise HTTPException(404, detail="Пользователь не найден")
    existing = (
        db.query(Friendship)
        .filter(
            or_(
                (Friendship.requester_id == current_user.id) & (Friendship.addressee_id == body.user_id),
                (Friendship.requester_id == body.user_id) & (Friendship.addressee_id == current_user.id),
            ),
        )
        .first()
    )
    if existing:
        if existing.status == "accepted":
            return {"status": "already_friends"}
        if existing.status == "pending":
            return {"status": "pending"}
        raise HTTPException(400, detail="Заявка недоступна")
    row = Friendship(requester_id=current_user.id, addressee_id=body.user_id, status="pending")
    db.add(row)
    db.commit()
    return {"status": "requested", "friendship_id": row.id}


@router.post("/friends/{friendship_id}/accept")
def accept_friend(
    friendship_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    row = db.query(Friendship).filter(Friendship.id == friendship_id).first()
    if not row or row.addressee_id != current_user.id or row.status != "pending":
        raise HTTPException(404, detail="Заявка не найдена")
    row.status = "accepted"
    db.commit()
    return {"status": "accepted"}


@router.post("/friends/{friendship_id}/decline")
def decline_friend(
    friendship_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    row = db.query(Friendship).filter(Friendship.id == friendship_id).first()
    if not row or row.addressee_id != current_user.id or row.status != "pending":
        raise HTTPException(404, detail="Заявка не найдена")
    db.delete(row)
    db.commit()
    return {"status": "declined"}


@router.delete("/friends/{user_id}")
def remove_friend(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    row = (
        db.query(Friendship)
        .filter(
            Friendship.status == "accepted",
            or_(
                (Friendship.requester_id == current_user.id) & (Friendship.addressee_id == user_id),
                (Friendship.requester_id == user_id) & (Friendship.addressee_id == current_user.id),
            ),
        )
        .first()
    )
    if not row:
        raise HTTPException(404, detail="Дружба не найдена")
    db.delete(row)
    db.commit()
    return {"status": "removed"}


@router.post(
    "/feed/media",
    summary="Загрузить фото для публикации",
    dependencies=[Depends(upload_rate_limit)],
)
async def upload_post_media(
    file: UploadFile = File(...),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    import uuid
    from app.services.avatar_storage import validate_avatar_bytes
    from app.core.config import settings

    content = await file.read()
    ok, detail = validate_avatar_bytes(content)
    if not ok:
        raise HTTPException(status_code=400, detail=detail)
    fmt = detail
    filename = f"{uuid.uuid4().hex}.{fmt}"
    path = settings.AVATAR_DIR_PATH / filename
    settings.AVATAR_DIR_PATH.mkdir(parents=True, exist_ok=True)
    await anyio.to_thread.run_sync(path.write_bytes, content)

    # Returns relative URL which frontend can prepend with base URL
    return {"url": f"/social/feed/media/{filename}"}


@router.get("/feed/media/{filename}")
def get_post_media(
    filename: str,
    current_user: User = Depends(get_current_user),
):
    """Требует авторизации: имя файла — случайный UUID, но это не средство защиты."""
    import re
    from app.services.avatar_storage import guess_media_type
    from app.core.config import settings

    if not re.match(r"^[a-f0-9]{32}\.(jpeg|png|webp)$", filename):
        raise HTTPException(400, "Invalid filename")
    path = settings.AVATAR_DIR_PATH / filename
    if not path.is_file():
        raise HTTPException(404, "Not found")
    return FileResponse(path, media_type=guess_media_type(path))


@router.get("/feed")
def get_feed(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    posts = db.query(FeedPost).order_by(FeedPost.created_at.desc()).limit(80).all()
    authors = _users_by_ids(db, {p.user_id for p in posts if p.user_id})
    visible: list[tuple[FeedPost, User]] = []
    for p in posts:
        if not _can_view_feed(db, current_user.id, p.user_id, p.visibility):
            continue
        author = authors.get(p.user_id)
        if author:
            visible.append((p, author))
    visible = visible[:40]
    post_ids = [p.id for p, _ in visible]
    reactions_map = _reactions_for_posts(db, post_ids, current_user.id)
    context = _prefetch_post_context(db, [p for p, _ in visible])
    items = [
        _serialize_post(
            db,
            p,
            author,
            current_user.id,
            reactions_map.get(
                p.id,
                {"counts": [], "total": 0, "my_reaction": None},
            ),
            context=context,
        )
        for p, author in visible
    ]
    return {"posts": items}


class StoryCreate(BaseModel):
    media_url: str


def _story_view_counts(db: Session, story_ids: list[int], owner_id: int) -> dict[int, int]:
    if not story_ids:
        return {}
    rows = (
        db.query(FeedStoryView.story_id, func.count(FeedStoryView.id))
        .filter(FeedStoryView.story_id.in_(story_ids))
        .filter(FeedStoryView.viewer_id != owner_id)
        .group_by(FeedStoryView.story_id)
        .all()
    )
    return {story_id: int(count) for story_id, count in rows}


def _can_view_story(db: Session, viewer_id: int, story: FeedStory) -> bool:
    if story.user_id == viewer_id:
        return True
    return story.user_id in _friend_user_ids(db, viewer_id)


@router.post("/stories", summary="Создать историю")
def create_story(
    body: StoryCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from datetime import datetime, timedelta, timezone
    
    if not body.media_url:
        raise HTTPException(400, "media_url is required")
        
    now = datetime.now(timezone.utc)
    expires_at = now + timedelta(hours=24)
    
    story = FeedStory(
        user_id=current_user.id,
        media_url=body.media_url,
        expires_at=expires_at
    )
    db.add(story)
    db.commit()
    db.refresh(story)
    
    return {"id": story.id, "media_url": story.media_url, "expires_at": story.expires_at.isoformat()}


@router.get("/stories")
def get_friend_stories(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Кружки «историй»: активные истории друзей и свои."""
    from datetime import datetime, timezone

    now = datetime.now(timezone.utc)
    user_ids = [current_user.id] + _friend_user_ids(db, current_user.id)
    
    # Fetch all active stories for these users
    active_stories = (
        db.query(FeedStory)
        .filter(FeedStory.user_id.in_(user_ids))
        .order_by(FeedStory.created_at.asc())
        .all()
    )
    active_stories = [
        s for s in active_stories
        if _as_utc_aware(s.expires_at) and _as_utc_aware(s.expires_at) > now
    ]
    
    # Group by user
    by_user = {}
    for s in active_stories:
        by_user.setdefault(s.user_id, []).append(s)

    view_counts_by_story: dict[int, int] = {}
    for uid, user_stories in by_user.items():
        if uid == current_user.id:
            view_counts_by_story.update(_story_view_counts(db, [s.id for s in user_stories], uid))
        
    stories_response = []
    for uid, user_stories in by_user.items():
        author = db.query(User).filter(User.id == uid).first()
        if not author:
            continue
            
        # For preview, we can use the first active story or the last one
        preview_story = user_stories[-1]
            
        stories_response.append(
            {
                "author": _user_card(db, author, current_user.id),
                "preview_url": preview_story.media_url,
                "has_unseen": uid != current_user.id,
                "items": [
                    {
                        "id": s.id,
                        "media_url": s.media_url,
                        "created_at": s.created_at.isoformat() if s.created_at else None,
                        "expires_at": s.expires_at.isoformat() if s.expires_at else None,
                        "view_count": view_counts_by_story.get(s.id, 0) if uid == current_user.id else 0,
                    }
                    for s in user_stories
                ]
            }
        )
        
    return {"stories": stories_response}


@router.post("/stories/{story_id}/view", summary="Отметить просмотр истории")
def record_story_view(
    story_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    story = db.query(FeedStory).filter(FeedStory.id == story_id).first()
    if not story:
        raise HTTPException(404, detail="История не найдена")

    now = datetime.now(timezone.utc)
    if _as_utc_aware(story.expires_at) <= now:
        raise HTTPException(404, detail="История истекла")

    if not _can_view_story(db, current_user.id, story):
        raise HTTPException(403, detail="Нет доступа")

    if story.user_id != current_user.id:
        existing = (
            db.query(FeedStoryView)
            .filter(
                FeedStoryView.story_id == story_id,
                FeedStoryView.viewer_id == current_user.id,
            )
            .first()
        )
        if not existing:
            db.add(FeedStoryView(story_id=story_id, viewer_id=current_user.id))
            db.commit()

    view_count = _story_view_counts(db, [story.id], story.user_id).get(story.id, 0)
    return {"view_count": view_count}


@router.get("/activities/linkable")
def linkable_activities(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Тренировки пользователя для привязки к публикации (последние 14 дней)."""
    from datetime import datetime, timedelta, timezone

    since = datetime.now(timezone.utc) - timedelta(days=14)
    rows = (
        db.query(ActivityRecord)
        .filter(
            ActivityRecord.user_id == current_user.id,
            ActivityRecord.start_time >= since,
        )
        .order_by(ActivityRecord.start_time.desc())
        .limit(30)
        .all()
    )
    return {"activities": [_activity_payload(a) for a in rows]}


@router.post("/feed/{post_id}/reactions")
def toggle_feed_reaction(
    post_id: int,
    body: FeedReactionBody,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if body.emoji not in ALLOWED_REACTIONS:
        raise HTTPException(400, detail="Недопустимая реакция")
    post = db.query(FeedPost).filter(FeedPost.id == post_id).first()
    if not post:
        raise HTTPException(404, detail="Публикация не найдена")
    if not _can_view_feed(db, current_user.id, post.user_id, post.visibility):
        raise HTTPException(403, detail="Нет доступа к публикации")
    existing = (
        db.query(FeedReaction)
        .filter(FeedReaction.post_id == post_id, FeedReaction.user_id == current_user.id)
        .first()
    )
    if existing and existing.emoji == body.emoji:
        db.delete(existing)
        db.commit()
        return {"status": "removed", "my_reaction": None}
    if existing:
        existing.emoji = body.emoji
        db.commit()
        return {"status": "updated", "my_reaction": body.emoji}
    db.add(FeedReaction(post_id=post_id, user_id=current_user.id, emoji=body.emoji))
    db.commit()
    return {"status": "added", "my_reaction": body.emoji}


@router.get("/feed/{post_id}/comments")
def get_post_comments(
    post_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    post = db.query(FeedPost).filter(FeedPost.id == post_id).first()
    if not post:
        raise HTTPException(404, detail="Публикация не найдена")
    if not _can_view_feed(db, current_user.id, post.user_id, post.visibility):
        raise HTTPException(403, detail="Нет доступа к публикации")
    
    comments = db.query(FeedComment).filter(FeedComment.post_id == post_id).order_by(FeedComment.created_at.asc()).all()
    results = []
    for c in comments:
        author = db.query(User).filter(User.id == c.user_id).first()
        results.append({
            "id": c.id,
            "post_id": c.post_id,
            "author": _user_card(db, author, current_user.id) if author else None,
            "text": c.text,
            "created_at": c.created_at.isoformat() if c.created_at else None,
        })
    return {"comments": results}

@router.post("/feed/{post_id}/comments")
def create_post_comment(
    post_id: int,
    body: FeedCommentCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    post = db.query(FeedPost).filter(FeedPost.id == post_id).first()
    if not post:
        raise HTTPException(404, detail="Публикация не найдена")
    if not _can_view_feed(db, current_user.id, post.user_id, post.visibility):
        raise HTTPException(403, detail="Нет доступа к публикации")
    
    comment = FeedComment(
        post_id=post_id,
        user_id=current_user.id,
        text=body.text,
    )
    db.add(comment)
    db.commit()
    db.refresh(comment)
    author = db.query(User).filter(User.id == current_user.id).first()
    
    return {
        "id": comment.id,
        "post_id": comment.post_id,
        "author": _user_card(db, author, current_user.id),
        "text": comment.text,
        "created_at": comment.created_at.isoformat() if comment.created_at else None,
    }


@router.post("/feed")
def create_post(
    body: FeedPostCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if body.activity_id is not None:
        act = (
            db.query(ActivityRecord)
            .filter(
                ActivityRecord.id == body.activity_id,
                ActivityRecord.user_id == current_user.id,
            )
            .first()
        )
        if not act:
            raise HTTPException(400, detail="Тренировка не найдена или принадлежит другому пользователю")
    if not (body.body or body.media_url or body.activity_id):
        raise HTTPException(400, detail="Добавьте текст, фото или привяжите тренировку")
    row = FeedPost(
        user_id=current_user.id,
        body=body.body,
        media_url=body.media_url,
        media_type=body.media_type,
        activity_id=body.activity_id,
        visibility=body.visibility,
    )
    db.add(row)
    db.commit()
    db.refresh(row)
    return {"id": row.id, "status": "created"}


@router.delete("/feed/{post_id}")
def delete_post(
    post_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    post = db.query(FeedPost).filter(FeedPost.id == post_id).first()
    if not post:
        raise HTTPException(404, detail="Публикация не найдена")
    if post.user_id != current_user.id:
        raise HTTPException(403, detail="Можно удалять только свои публикации")
    db.delete(post)
    db.commit()
    return {"status": "deleted"}


def _week_start_utc():
    from datetime import datetime, timedelta, timezone

    now = datetime.now(timezone.utc)
    start = (now - timedelta(days=now.weekday())).replace(hour=0, minute=0, second=0, microsecond=0)
    return start, now


def _steps_between(db: Session, user_id: int, start, end) -> int:
    rows = (
        db.query(ActivityRecord)
        .filter(
            ActivityRecord.user_id == user_id,
            ActivityRecord.start_time >= start,
            ActivityRecord.start_time <= end,
        )
        .all()
    )
    return int(sum(int(r.steps or 0) for r in rows))


def _friend_user_ids(db: Session, user_id: int) -> list[int]:
    rows = (
        db.query(Friendship)
        .filter(
            Friendship.status == "accepted",
            or_(Friendship.requester_id == user_id, Friendship.addressee_id == user_id),
        )
        .all()
    )
    ids = []
    for f in rows:
        fid = f.addressee_id if f.requester_id == user_id else f.requester_id
        ids.append(fid)
    return ids


@router.get("/challenges/weekly")
def weekly_steps_challenge(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """Лёгкий челлендж: шаги за текущую неделю среди друзей."""
    start, end = _week_start_utc()
    entries = [
        {
            "user_id": current_user.id,
            "display_name": "Вы",
            "steps": _steps_between(db, current_user.id, start, end),
            "is_me": True,
        }
    ]
    for fid in _friend_user_ids(db, current_user.id):
        friend = db.query(User).filter(User.id == fid).first()
        if not friend:
            continue
        privacy = _privacy(db, fid)
        if not privacy.show_activity_to_friends:
            continue
        card = _user_card(db, friend, current_user.id)
        entries.append(
            {
                "user_id": fid,
                "display_name": card["display_name"],
                "steps": _steps_between(db, fid, start, end),
                "is_me": False,
            }
        )
    entries.sort(key=lambda e: e["steps"], reverse=True)
    for i, e in enumerate(entries):
        e["rank"] = i + 1
    return {"metric": "steps", "period": "week", "entries": entries}


@router.get("/users/{user_id}/avatar", summary="Аватар пользователя")
def get_user_avatar(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from app.services.avatar_storage import find_existing_avatar_path, guess_media_type

    if user_id == current_user.id:
        can_view = True
    else:
        if db.query(UserBlock).filter_by(blocker_id=user_id, blocked_id=current_user.id).first():
            raise HTTPException(status_code=403, detail="Профиль закрыт настройками приватности")
        p = _privacy(db, user_id)
        can_view = (
            p.profile_visibility == "public"
            or (p.profile_visibility == "friends" and _are_friends(db, current_user.id, user_id))
        )
    if not can_view:
        raise HTTPException(status_code=403, detail="Профиль закрыт настройками приватности")

    profile = db.query(UserProfile).filter(UserProfile.user_id == user_id).first()
    if not profile or not profile.has_avatar:
        raise HTTPException(status_code=404, detail="Аватар не найден")
    path = find_existing_avatar_path(user_id)
    if not path:
        profile.has_avatar = False
        db.commit()
        raise HTTPException(status_code=404, detail="Аватар не найден")
    return FileResponse(path, media_type=guess_media_type(path), filename=path.name)


@router.get("/users/{user_id}/profile")
def friend_profile(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(404, detail="Пользователь не найден")

    is_blocked_by_target = db.query(UserBlock).filter_by(blocker_id=user_id, blocked_id=current_user.id).first() is not None
    has_blocked_target = db.query(UserBlock).filter_by(blocker_id=current_user.id, blocked_id=user_id).first() is not None

    if is_blocked_by_target:
        raise HTTPException(403, detail="Профиль закрыт настройками приватности")

    card = _user_card(db, user, current_user.id)
    activities = []
    achievements = []
    posts = []

    if not has_blocked_target:
        can_view = _can_view_profile(db, current_user.id, user_id)

        if not can_view:
            raise HTTPException(403, detail="Профиль закрыт настройками приватности")

        p = _privacy(db, user_id)
        can_see_details = (
            current_user.id == user_id
            or _are_friends(db, current_user.id, user_id)
            or _share_club(db, current_user.id, user_id)
        )
        if p.show_activity_to_friends and can_see_details:
            acts = (
                db.query(ActivityRecord)
                .filter(ActivityRecord.user_id == user_id)
                .order_by(ActivityRecord.start_time.desc())
                .limit(12)
                .all()
            )
            activities = [
                {
                    "id": a.id,
                    "activity_type": a.activity_type,
                    "duration_minutes": a.duration_minutes,
                    "calories_burned": float(a.calories_burned or 0),
                    "steps": a.steps,
                    "start_time": a.start_time.isoformat() if a.start_time else None,
                }
                for a in acts
            ]
        if p.show_achievements_to_friends and can_see_details:
            unlocked = (
                db.query(UserAchievement)
                .filter(UserAchievement.user_id == user_id)
                .order_by(UserAchievement.unlocked_at.desc())
                .limit(12)
                .all()
            )
            achievements = [
                {
                    "code": u.achievement_code,
                    "title": u.title,
                    "icon_key": u.icon_key,
                    "points": u.points,
                    "unlocked_at": u.unlocked_at.isoformat() if u.unlocked_at else None,
                }
                for u in unlocked
            ]

        feed_posts = (
            db.query(FeedPost)
            .filter(FeedPost.user_id == user_id)
            .order_by(FeedPost.created_at.desc())
            .limit(30)
            .all()
        )
        visible_posts: list[FeedPost] = [
            p
            for p in feed_posts
            if _can_view_feed(db, current_user.id, p.user_id, p.visibility)
        ]
        post_ids = [p.id for p in visible_posts]
        reactions_map = _reactions_for_posts(db, post_ids, current_user.id)
        shown_posts = visible_posts[:20]
        context = _prefetch_post_context(db, shown_posts)
        posts = [
            _serialize_post(
                db,
                p,
                user,
                current_user.id,
                reactions_map.get(p.id, {"counts": [], "total": 0, "my_reaction": None}),
                context=context,
            )
            for p in shown_posts
        ]
    return {
        "user": card,
        "activities": activities,
        "achievements": achievements,
        "posts": posts,
        "is_friend": _are_friends(db, current_user.id, user_id) if not has_blocked_target else False,
        "is_blocked": has_blocked_target,
    }


@router.post("/users/{user_id}/block")
def block_user(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if user_id == current_user.id:
        raise HTTPException(400, detail="Нельзя заблокировать себя")
    
    user = db.query(User).filter(User.id == user_id).first()
    if not user:
        raise HTTPException(404, detail="Пользователь не найден")
        
    existing = db.query(UserBlock).filter_by(blocker_id=current_user.id, blocked_id=user_id).first()
    if existing:
        return {"status": "already_blocked"}
        
    block = UserBlock(blocker_id=current_user.id, blocked_id=user_id)
    db.add(block)
    
    # Remove friendship if exists
    friendship = db.query(Friendship).filter(
        or_(
            (Friendship.requester_id == current_user.id) & (Friendship.addressee_id == user_id),
            (Friendship.requester_id == user_id) & (Friendship.addressee_id == current_user.id),
        )
    ).first()
    if friendship:
        db.delete(friendship)
        
    db.commit()
    return {"status": "blocked"}


@router.delete("/users/{user_id}/block")
def unblock_user(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    block = db.query(UserBlock).filter_by(blocker_id=current_user.id, blocked_id=user_id).first()
    if not block:
        raise HTTPException(404, detail="Пользователь не заблокирован")
        
    db.delete(block)
    db.commit()
    return {"status": "unblocked"}


@router.post("/challenges", response_model=ChallengeResponse, summary="Создать челлендж")
def create_challenge(
    payload: ChallengeCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    from datetime import datetime, timezone, timedelta

    challenge_type = (payload.challenge_type or "").strip().lower()
    if challenge_type not in challenge_progress_service.SUPPORTED_TYPES:
        supported = ", ".join(sorted(challenge_progress_service.SUPPORTED_TYPES))
        raise HTTPException(
            status_code=422,
            detail=f"Неизвестный тип челленджа. Доступны: {supported}",
        )

    now = datetime.now(timezone.utc)
    challenge = Challenge(
        title=payload.title,
        description=payload.description,
        challenge_type=challenge_type,
        target_value=payload.target_value,
        is_group=payload.is_group,
        creator_id=current_user.id,
        start_date=now,
        end_date=now + timedelta(days=payload.duration_days)
    )
    db.add(challenge)
    db.commit()
    db.refresh(challenge)
    
    # Creator automatically joins
    participant = ChallengeParticipant(challenge_id=challenge.id, user_id=current_user.id)
    db.add(participant)
    db.commit()
    
    return ChallengeResponse(
        id=challenge.id,
        title=challenge.title,
        description=challenge.description,
        challenge_type=challenge.challenge_type,
        target_value=challenge.target_value,
        is_group=challenge.is_group,
        creator_id=challenge.creator_id,
        start_date=challenge.start_date.isoformat(),
        end_date=challenge.end_date.isoformat(),
        participants_count=1,
        my_progress=0
    )

@router.get("/challenges", response_model=list[ChallengeResponse], summary="Получить доступные и активные челленджи")
def get_challenges(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    challenges = db.query(Challenge).all()
    # Прогресс мог устареть, если записи появились в обход соцраздела
    challenge_progress_service.refresh_for_user(db, current_user.id)
    # Два агрегирующих запроса вместо двух запросов на каждый челлендж
    counts = dict(
        db.query(ChallengeParticipant.challenge_id, func.count(ChallengeParticipant.id))
        .group_by(ChallengeParticipant.challenge_id)
        .all()
    )
    my_participation = {
        row.challenge_id: row
        for row in db.query(ChallengeParticipant)
        .filter(ChallengeParticipant.user_id == current_user.id)
        .all()
    }
    results = []
    for c in challenges:
        p_count = counts.get(c.id, 0)
        me = my_participation.get(c.id)
        results.append(
            ChallengeResponse(
                id=c.id,
                title=c.title,
                description=c.description,
                challenge_type=c.challenge_type,
                target_value=c.target_value,
                is_group=c.is_group,
                creator_id=c.creator_id,
                start_date=c.start_date.isoformat(),
                end_date=c.end_date.isoformat(),
                participants_count=p_count,
                my_progress=me.progress if me else None
            )
        )
    return results

@router.post("/challenges/{challenge_id}/join", summary="Присоединиться к челленджу")
def join_challenge(
    challenge_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    c = db.query(Challenge).filter(Challenge.id == challenge_id).first()
    if not c:
        raise HTTPException(status_code=404, detail="Челлендж не найден")
    
    existing = db.query(ChallengeParticipant).filter(
        ChallengeParticipant.challenge_id == challenge_id, 
        ChallengeParticipant.user_id == current_user.id
    ).first()
    
    if existing:
        return {"status": "ok", "message": "Вы уже участвуете"}
        
    p = ChallengeParticipant(challenge_id=challenge_id, user_id=current_user.id)
    db.add(p)
    db.commit()
    # Челлендж мог начаться раньше, чем пользователь присоединился, — засчитываем
    # уже накопленное за окно, иначе новичок навсегда остаётся с нулём.
    challenge_progress_service.refresh_for_user(db, current_user.id)
    return {"status": "ok", "my_progress": p.progress}


@router.get("/clubs", response_model=list[ClubResponse], summary="Получить список клубов")
def get_clubs(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    clubs = db.query(Club).all()
    counts = dict(
        db.query(ClubMember.club_id, func.count(ClubMember.id))
        .group_by(ClubMember.club_id)
        .all()
    )
    my_memberships = {
        row.club_id
        for row in db.query(ClubMember)
        .filter(ClubMember.user_id == current_user.id)
        .all()
    }
    results = []
    for c in clubs:
        if _active_restriction(db, c.id, current_user.id, "ban"):
            continue
        if c.visibility == "private" and c.id not in my_memberships:
            continue
        m_count = counts.get(c.id, 0)
        me = c.id in my_memberships
        results.append(
            ClubResponse(
                id=c.id,
                name=c.name,
                description=c.description,
                avatar_url=c.avatar_url,
                rules=c.rules,
                creator_id=c.creator_id,
                owner_id=c.owner_id or c.creator_id,
                members_count=m_count,
                is_member=me,
                visibility=c.visibility,
                comments_enabled=c.comments_enabled,
                posting_policy=c.posting_policy,
                allowed_reactions=_club_reactions(c),
            )
        )
    return results


@router.post("/clubs", response_model=ClubResponse, summary="Создать клуб")
def create_club(
    payload: ClubCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = Club(
        name=payload.name,
        description=payload.description,
        avatar_url=payload.avatar_url,
        rules=payload.rules,
        visibility=payload.visibility,
        comments_enabled=payload.comments_enabled,
        posting_policy=payload.posting_policy,
        allowed_reactions=json.dumps(_normalize_club_reactions(payload.allowed_reactions), ensure_ascii=False),
        creator_id=current_user.id,
        owner_id=current_user.id,
    )
    db.add(club)
    db.flush()
    member = ClubMember(club_id=club.id, user_id=current_user.id, role="owner")
    db.add(member)
    db.commit()
    db.refresh(club)

    return _club_response(db, club, current_user.id)


@router.get("/clubs/{club_id}", response_model=ClubResponse, summary="Получить клуб")
def get_club(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)

    if _active_restriction(db, club_id, current_user.id, "ban"):
        raise HTTPException(status_code=403, detail="Нельзя вступить в сообщество после блокировки")
    _require_club_access(db, club, current_user.id)
    return _club_response(db, club, current_user.id)


@router.post("/clubs/{club_id}/join", summary="Вступить в клуб")
def join_club(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)

    if _active_restriction(db, club_id, current_user.id, "ban"):
        raise HTTPException(status_code=403, detail="Нельзя вступить в сообщество после блокировки")
    existing = db.query(ClubMember).filter(ClubMember.club_id == club_id, ClubMember.user_id == current_user.id).first()
    if existing:
        return {"status": "ok", "message": "Уже в клубе"}

    if club.visibility == "private":
        request = db.query(ClubJoinRequest).filter(
            ClubJoinRequest.club_id == club_id,
            ClubJoinRequest.user_id == current_user.id,
        ).first()
        if request and request.status == "pending":
            return {"status": "pending", "request_id": request.id}
        if request:
            request.status = "pending"
            request.reviewed_by = None
            request.reviewed_at = None
        else:
            request = ClubJoinRequest(club_id=club_id, user_id=current_user.id, status="pending")
            db.add(request)
        db.flush()
        _create_audit_log(
            db,
            club_id=club_id,
            actor_id=current_user.id,
            action="join_requested",
            target_type="user",
            target_id=current_user.id,
        )
        db.commit()
        return {"status": "pending", "request_id": request.id}

    m = ClubMember(club_id=club_id, user_id=current_user.id, role="member")
    db.add(m)
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="join_approved",
        target_type="user",
        target_id=current_user.id,
        metadata={"automatic": True},
    )
    db.commit()
    return {"status": "ok"}


@router.get("/clubs/{club_id}/join-request", summary="Статус заявки на вступление")
def get_my_club_join_request(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _get_club_or_404(db, club_id)
    request = db.query(ClubJoinRequest).filter(
        ClubJoinRequest.club_id == club_id,
        ClubJoinRequest.user_id == current_user.id,
    ).first()
    return _serialize_join_request(db, request, current_user.id) if request else {"status": "none"}


@router.delete("/clubs/{club_id}/join-request", summary="Отменить заявку на вступление")
def cancel_club_join_request(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _get_club_or_404(db, club_id)
    request = db.query(ClubJoinRequest).filter(
        ClubJoinRequest.club_id == club_id,
        ClubJoinRequest.user_id == current_user.id,
        ClubJoinRequest.status == "pending",
    ).first()
    if not request:
        return {"status": "none"}
    request.status = "cancelled"
    request.reviewed_at = datetime.now(timezone.utc)
    _create_audit_log(
        db, club_id=club_id, actor_id=current_user.id, action="join_cancelled",
        target_type="user", target_id=current_user.id,
    )
    db.commit()
    return {"status": "cancelled"}


@router.get("/clubs/{club_id}/join-requests", response_model=list[ClubJoinRequestResponse], summary="Заявки на вступление")
def list_club_join_requests(
    club_id: int,
    status: str = Query(default="pending", pattern="^(pending|approved|rejected|cancelled|all)$"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _require_management_role(db, club_id, current_user.id)
    query = db.query(ClubJoinRequest).filter(ClubJoinRequest.club_id == club_id)
    if status != "all":
        query = query.filter(ClubJoinRequest.status == status)
    requests = query.order_by(ClubJoinRequest.created_at.desc()).limit(100).all()
    return [_serialize_join_request(db, item, current_user.id) for item in requests]


def _review_club_join_request(club_id: int, request_id: int, approved: bool, current_user: User, db: Session):
    _require_management_role(db, club_id, current_user.id)
    request = db.query(ClubJoinRequest).filter(
        ClubJoinRequest.id == request_id, ClubJoinRequest.club_id == club_id,
    ).with_for_update().first()
    if not request:
        raise HTTPException(status_code=404, detail="Заявка не найдена")
    if request.status != "pending":
        raise HTTPException(status_code=409, detail="Заявка уже рассмотрена")
    request.status = "approved" if approved else "rejected"
    request.reviewed_by = current_user.id
    request.reviewed_at = datetime.now(timezone.utc)
    if approved:
        if _active_restriction(db, club_id, request.user_id, "ban"):
            raise HTTPException(status_code=409, detail="Пользователь заблокирован в сообществе")
        existing = db.query(ClubMember).filter(
            ClubMember.club_id == club_id, ClubMember.user_id == request.user_id,
        ).first()
        if not existing:
            db.add(ClubMember(club_id=club_id, user_id=request.user_id, role="member"))
    _create_audit_log(
        db, club_id=club_id, actor_id=current_user.id,
        action="join_approved" if approved else "join_rejected",
        target_type="user", target_id=request.user_id,
    )
    db.commit()
    return {"status": request.status, "request_id": request.id}


@router.post("/clubs/{club_id}/join-requests/{request_id}/approve", summary="Одобрить заявку")
def approve_club_join_request(
    club_id: int, request_id: int,
    current_user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    return _review_club_join_request(club_id, request_id, True, current_user, db)


@router.post("/clubs/{club_id}/join-requests/{request_id}/reject", summary="Отклонить заявку")
def reject_club_join_request(
    club_id: int, request_id: int,
    current_user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    return _review_club_join_request(club_id, request_id, False, current_user, db)


@router.post("/clubs/{club_id}/leave", summary="Покинуть клуб")
def leave_club(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = db.query(Club).filter(Club.id == club_id).with_for_update().first()
    m = db.query(ClubMember).filter(ClubMember.club_id == club_id, ClubMember.user_id == current_user.id).first()
    if not m:
        return {"status": "ok", "message": "Не состоит в клубе"}

    club_name = club.name if club else "Клуб"
    if club and (club.owner_id or club.creator_id) == current_user.id:
        raise HTTPException(status_code=409, detail="Сначала передайте владение сообществом")
    db.delete(m)
    db.flush()

    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="member_left",
        target_type="user",
        target_id=current_user.id,
    )
    db.commit()
    return {"status": "ok"}


@router.get("/clubs/{club_id}/members", response_model=list[ClubMemberResponse], summary="Участники клуба")
def get_club_members(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)
    _require_club_access(db, club, current_user.id)
    
    members = db.query(ClubMember).filter(ClubMember.club_id == club_id).all()
    out = []
    for m in members:
        u = db.query(User).filter(User.id == m.user_id).first()
        if u:
            out.append(ClubMemberResponse(
                id=m.id,
                club_id=m.club_id,
                user=_user_card(db, u, current_user.id, community_context=True),
                role=_role_for_member(club, m) or m.role,
                joined_at=m.joined_at.isoformat() if m.joined_at else ""
            ))
    return out

def _legacy_club_admin(db: Session, club_id: int, user_id: int) -> ClubMember:
    member = db.query(ClubMember).filter(ClubMember.club_id == club_id, ClubMember.user_id == user_id).first()
    if not member or member.role != "admin":
        raise HTTPException(status_code=403, detail="Только администратор клуба может выполнить это действие")
    return member


def _legacy_club_member(db: Session, club_id: int, user_id: int) -> ClubMember:
    member = db.query(ClubMember).filter(ClubMember.club_id == club_id, ClubMember.user_id == user_id).first()
    if not member:
        raise HTTPException(status_code=403, detail="Вы не состоите в этом клубе")
    return member


DEFAULT_CLUB_REACTIONS = ["👍", "❤️", "🔥"]


ROLE_LEVELS = {"member": 0, "moderator": 1, "admin": 2, "owner": 3}
MANAGEMENT_ROLES = {"owner", "admin"}
MODERATION_ROLES = {"owner", "admin", "moderator"}


def _role_for_member(club: Club, member: ClubMember | None) -> str | None:
    if not member:
        return None
    owner_id = club.owner_id or club.creator_id
    if member.user_id == owner_id:
        return "owner"
    if member.role == "owner":
        return "admin"
    return member.role


def _active_restriction(
    db: Session,
    club_id: int,
    user_id: int,
    restriction_type: str,
) -> ClubRestriction | None:
    now = datetime.now(timezone.utc)
    rows = (
        db.query(ClubRestriction)
        .filter(
            ClubRestriction.club_id == club_id,
            ClubRestriction.user_id == user_id,
            ClubRestriction.restriction_type == restriction_type,
            ClubRestriction.is_active.is_(True),
            ClubRestriction.revoked_at.is_(None),
        )
        .order_by(ClubRestriction.created_at.desc())
        .with_for_update()
        .all()
    )
    for row in rows:
        starts_at = row.starts_at
        ends_at = row.ends_at
        if starts_at and starts_at.tzinfo is None:
            starts_at = starts_at.replace(tzinfo=timezone.utc)
        if ends_at and ends_at.tzinfo is None:
            ends_at = ends_at.replace(tzinfo=timezone.utc)
        if starts_at and starts_at > now:
            continue
        if ends_at and ends_at <= now:
            row.is_active = False
            db.flush()
            continue
        return row
    return None


def _club_member(db: Session, club_id: int, user_id: int) -> ClubMember:
    member = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == user_id,
    ).first()
    if not member:
        raise HTTPException(status_code=403, detail="Вы не состоите в этом сообществе")
    if _active_restriction(db, club_id, user_id, "ban"):
        raise HTTPException(status_code=403, detail="Доступ к сообществу заблокирован")
    return member


def _ensure_can_publish(db: Session, club: Club, member: ClubMember) -> None:
    role = _role_for_member(club, member) or member.role
    if club.posting_policy == "admins_moderators" and role not in MODERATION_ROLES:
        raise HTTPException(status_code=403, detail="Публикации разрешены только администрации и модераторам")
    if _active_restriction(db, club.id, member.user_id, "mute"):
        raise HTTPException(status_code=403, detail="Публикации и взаимодействия временно ограничены")


def _require_management_role(db: Session, club_id: int, user_id: int) -> tuple[Club, ClubMember, str]:
    club = _get_club_or_404(db, club_id)
    member = _club_member(db, club_id, user_id)
    role = _role_for_member(club, member)
    if role not in MANAGEMENT_ROLES:
        raise HTTPException(status_code=403, detail="Недостаточно полномочий для управления сообществом")
    return club, member, role


def _require_moderation_role(db: Session, club_id: int, user_id: int) -> tuple[Club, ClubMember, str]:
    club = _get_club_or_404(db, club_id)
    member = _club_member(db, club_id, user_id)
    role = _role_for_member(club, member)
    if role not in MODERATION_ROLES:
        raise HTTPException(status_code=403, detail="Недостаточно полномочий для модерации")
    return club, member, role


def _club_admin(db: Session, club_id: int, user_id: int) -> ClubMember:
    _, member, _ = _require_management_role(db, club_id, user_id)
    return member


def _club_moderator(db: Session, club_id: int, user_id: int) -> ClubMember:
    _, member, _ = _require_moderation_role(db, club_id, user_id)
    return member


def _can_manage_role(actor_role: str, target_role: str) -> bool:
    return actor_role in MODERATION_ROLES and ROLE_LEVELS[actor_role] > ROLE_LEVELS.get(target_role, -1)


def _require_target_member(
    db: Session,
    club: Club,
    actor_role: str,
    target_user_id: int,
) -> tuple[ClubMember, str]:
    target = db.query(ClubMember).filter(
        ClubMember.club_id == club.id,
        ClubMember.user_id == target_user_id,
    ).first()
    if not target:
        raise HTTPException(status_code=404, detail="Участник не найден")
    target_role = _role_for_member(club, target) or target.role
    if not _can_manage_role(actor_role, target_role):
        raise HTTPException(status_code=403, detail="Нельзя управлять участником с равной или большей ролью")
    return target, target_role


def _require_target_member(
    db: Session,
    club: Club,
    actor_role: str,
    target_user_id: int,
) -> tuple[ClubMember, str]:
    target = db.query(ClubMember).filter(
        ClubMember.club_id == club.id,
        ClubMember.user_id == target_user_id,
    ).first()
    if not target:
        raise HTTPException(status_code=404, detail="Club member not found")
    target_role = _role_for_member(club, target) or target.role
    if not _can_manage_role(actor_role, target_role):
        raise HTTPException(status_code=403, detail="Insufficient role hierarchy")
    return target, target_role


def _create_audit_log(
    db: Session,
    *,
    club_id: int,
    actor_id: int | None,
    action: str,
    target_type: str | None = None,
    target_id: int | None = None,
    reason: str | None = None,
    starts_at: datetime | None = None,
    ends_at: datetime | None = None,
    metadata: dict | None = None,
) -> None:
    db.add(
        ClubAuditLog(
            club_id=club_id,
            actor_id=actor_id,
            action=action,
            target_type=target_type,
            target_id=target_id,
            # Existing installations may still have the original VARCHAR(500)
            # audit column. Keep the report/review note intact in its own row,
            # but bound the duplicated audit text to the deployed schema.
            reason=reason[:500] if reason else None,
            starts_at=starts_at,
            ends_at=ends_at,
            metadata_json=json.dumps(metadata, ensure_ascii=False) if metadata else None,
        )
    )


def _serialize_join_request(db: Session, request: ClubJoinRequest, viewer_id: int) -> dict:
    user = db.query(User).filter(User.id == request.user_id).first()
    return {
        "id": request.id,
        "club_id": request.club_id,
        "user": _user_card(db, user, viewer_id, community_context=True) if user else {"user_id": request.user_id, "is_self": False},
        "status": request.status,
        "created_at": request.created_at.isoformat() if request.created_at else "",
        "reviewed_at": request.reviewed_at.isoformat() if request.reviewed_at else None,
    }


def _normalize_club_reactions(values: list[str] | None) -> list[str]:
    if values is not None and any(not isinstance(value, str) for value in values):
        raise HTTPException(status_code=400, detail="Реакции должны быть строками")
    reactions = DEFAULT_CLUB_REACTIONS if values is None else [value.strip() for value in values]
    if not 1 <= len(reactions) <= 3:
        raise HTTPException(status_code=400, detail="Можно выбрать от 1 до 3 реакций")
    if any(not value or len(value) > 16 for value in reactions):
        raise HTTPException(status_code=400, detail="Каждая реакция должна быть длиной от 1 до 16 символов")
    if len(set(reactions)) != len(reactions):
        raise HTTPException(status_code=400, detail="Реакции не должны повторяться")
    return reactions


def _club_reactions(club: Club) -> list[str]:
    try:
        values = json.loads(club.allowed_reactions or "[]")
    except (TypeError, json.JSONDecodeError):
        values = []
    if not isinstance(values, list):
        values = []
    return _normalize_club_reactions(values or None)


def _poll_vote_summary(db: Session, post: ClubPost, viewer_id: int) -> tuple[dict[str, int], str | None]:
    options = json.loads(post.poll_options) if post.poll_options else []
    counts = {option: 0 for option in options if isinstance(option, str)}
    my_vote = None
    rows = db.query(ClubPollVoteModel).filter(ClubPollVoteModel.post_id == post.id).all()
    for row in rows:
        if row.option in counts:
            counts[row.option] += 1
        if row.user_id == viewer_id:
            my_vote = row.option
    return counts, my_vote


def _get_club_or_404(db: Session, club_id: int) -> Club:
    club = db.query(Club).filter(Club.id == club_id).first()
    if not club:
        raise HTTPException(status_code=404, detail="Клуб не найден")
    return club


def _require_club_access(db: Session, club: Club, user_id: int) -> ClubMember | None:
    member = db.query(ClubMember).filter(
        ClubMember.club_id == club.id,
        ClubMember.user_id == user_id,
    ).first()
    if club.visibility == "private" and not member:
        raise HTTPException(status_code=403, detail="Вступите в закрытое сообщество, чтобы просматривать его содержимое")
    if _active_restriction(db, club.id, user_id, "ban"):
        raise HTTPException(status_code=403, detail="Доступ к сообществу заблокирован")
    return member


def _club_response(db: Session, club: Club, user_id: int) -> ClubResponse:
    member = db.query(ClubMember).filter(
        ClubMember.club_id == club.id,
        ClubMember.user_id == user_id,
    ).first()
    return ClubResponse(
        id=club.id,
        name=club.name,
        description=club.description,
        avatar_url=club.avatar_url,
        rules=club.rules,
        creator_id=club.creator_id,
        owner_id=club.owner_id or club.creator_id,
        members_count=db.query(ClubMember).filter(ClubMember.club_id == club.id).count(),
        is_member=member is not None,
        visibility=club.visibility,
        comments_enabled=club.comments_enabled,
        posting_policy=club.posting_policy,
        allowed_reactions=_club_reactions(club),
    )


def _create_club_notification(
    db: Session,
    *,
    user_id: int,
    club_id: int,
    event_type: str,
    title: str,
    message: str,
    club_name: str,
) -> None:
    db.add(
        ClubNotification(
            user_id=user_id,
            club_id=club_id,
            event_type=event_type,
            title=title,
            message=message,
            club_name=club_name,
        )
    )


@router.put("/clubs/{club_id}", response_model=ClubResponse, summary="Обновить клуб")
def update_club(
    club_id: int,
    payload: ClubUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _club_admin(db, club_id, current_user.id)
    club = _get_club_or_404(db, club_id)
    data = payload.model_dump(exclude_unset=True)
    if "allowed_reactions" in data:
        data["allowed_reactions"] = json.dumps(
            _normalize_club_reactions(data["allowed_reactions"]),
            ensure_ascii=False,
        )
    for key, value in data.items():
        setattr(club, key, value)
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="settings_updated",
        metadata={"fields": sorted(data.keys())},
    )
    db.commit()
    db.refresh(club)
    return _club_response(db, club, current_user.id)


@router.patch("/clubs/{club_id}/members/{member_user_id}", summary="Изменить роль участника")
def update_club_member_role(
    club_id: int,
    member_user_id: int,
    payload: ClubMemberRoleUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_management_role(db, club_id, current_user.id)
    club = (
        db.query(Club)
        .filter(Club.id == club_id)
        .populate_existing()
        .with_for_update()
        .first()
        or club
    )
    actor = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == current_user.id,
    ).populate_existing().with_for_update().first()
    actor_role = _role_for_member(club, actor) if actor else None
    if actor_role not in MODERATION_ROLES:
        raise HTTPException(status_code=409, detail="Полномочия изменились, повторите действие")
    target = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == member_user_id,
    ).populate_existing().with_for_update().first()
    if not target:
        raise HTTPException(status_code=404, detail="Участник не найден")
    target_role = _role_for_member(club, target) or target.role
    if target_role == "owner" or target.user_id == club.owner_id:
        raise HTTPException(status_code=403, detail="Владельца можно изменить только передачей владения")
    if not _can_manage_role(actor_role, target_role):
        raise HTTPException(status_code=403, detail="Нельзя управлять участником с равной или большей ролью")
    if payload.role == "admin" and actor_role != "owner":
        raise HTTPException(status_code=403, detail="Только владелец может назначать администраторов")
    if target.user_id == current_user.id:
        raise HTTPException(status_code=400, detail="Нельзя изменить собственную роль")
    club = db.query(Club).filter(Club.id == club_id).first()
    club_name = club.name if club else "Клуб"
    old_role = target_role
    target.role = payload.role
    if old_role != payload.role:
        if payload.role == "admin":
            _create_club_notification(
                db,
                user_id=target.user_id,
                club_id=club_id,
                event_type="promoted_admin",
                title="Права администратора",
                message=f"Вам выданы права администратора в клубе «{club_name}»",
                club_name=club_name,
            )
        else:
            _create_club_notification(
                db,
                user_id=target.user_id,
                club_id=club_id,
                event_type="demoted_member",
                title="Изменение роли",
                message=f"В клубе «{club_name}» с вас сняты права администратора",
                club_name=club_name,
            )
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="role_changed",
        target_type="user",
        target_id=target.user_id,
        metadata={"from": old_role, "to": payload.role},
    )
    db.commit()
    return {"status": "ok", "role": target.role}


@router.delete("/clubs/{club_id}/members/{member_user_id}", summary="Исключить участника")
def remove_club_member(
    club_id: int,
    member_user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_management_role(db, club_id, current_user.id)
    club = (
        db.query(Club)
        .filter(Club.id == club_id)
        .populate_existing()
        .with_for_update()
        .first()
        or club
    )
    actor = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == current_user.id,
    ).populate_existing().with_for_update().first()
    actor_role = _role_for_member(club, actor) if actor else None
    if actor_role not in MODERATION_ROLES:
        raise HTTPException(status_code=409, detail="Полномочия изменились, повторите действие")
    target = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == member_user_id,
    ).populate_existing().with_for_update().first()
    if not target:
        raise HTTPException(status_code=404, detail="Участник не найден")
    if target.user_id == current_user.id:
        raise HTTPException(status_code=400, detail="Нельзя исключить себя — используйте выход из клуба")
    target_role = _role_for_member(club, target) or target.role
    if target_role == "owner" or not _can_manage_role(actor_role, target_role):
        raise HTTPException(status_code=403, detail="Нельзя управлять участником с равной или большей ролью")

    club = db.query(Club).filter(Club.id == club_id).first()
    club_name = club.name if club else "Клуб"
    _create_club_notification(
        db,
        user_id=target.user_id,
        club_id=club_id,
        event_type="kicked",
        title="Исключение из клуба",
        message=f"Вас исключили из клуба «{club_name}»",
        club_name=club_name,
    )
    db.delete(target)
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="member_removed",
        target_type="user",
        target_id=member_user_id,
    )
    db.commit()
    return {"status": "ok"}


def _serialize_restriction(row: ClubRestriction) -> ClubRestrictionResponse:
    return ClubRestrictionResponse(
        id=row.id,
        club_id=row.club_id,
        user_id=row.user_id,
        restriction_type=row.restriction_type,
        reason=row.reason,
        starts_at=_as_utc_aware(row.starts_at).isoformat() if row.starts_at else "",
        ends_at=_as_utc_aware(row.ends_at).isoformat() if row.ends_at else None,
        actor_id=row.actor_id,
        revoked_at=_as_utc_aware(row.revoked_at).isoformat() if row.revoked_at else None,
    )


def _serialize_report(row: ClubReport) -> ClubReportResponse:
    return ClubReportResponse(
        id=row.id,
        club_id=row.club_id,
        reporter_id=row.reporter_id,
        target_type=row.target_type,
        target_id=row.target_id,
        reason=row.reason,
        description=row.description,
        status=row.status,
        reviewer_id=row.reviewer_id,
        review_note=row.review_note,
        created_at=_as_utc_aware(row.created_at).isoformat() if row.created_at else "",
        updated_at=_as_utc_aware(row.updated_at).isoformat() if row.updated_at else None,
    )


def _validate_report_target(db: Session, club_id: int, target_type: str, target_id: int) -> None:
    if target_type == "post":
        exists = db.query(ClubPost.id).filter(
            ClubPost.id == target_id,
            ClubPost.club_id == club_id,
        ).first()
    elif target_type == "comment":
        exists = (
            db.query(ClubComment.id)
            .join(ClubPost, ClubPost.id == ClubComment.post_id)
            .filter(ClubComment.id == target_id, ClubPost.club_id == club_id)
            .first()
        )
    else:
        exists = db.query(ClubMember.id).filter(
            ClubMember.id == target_id,
            ClubMember.club_id == club_id,
        ).first()
    if not exists:
        raise HTTPException(status_code=404, detail="Объект жалобы не найден в этом сообществе")


@router.post(
    "/clubs/{club_id}/members/{member_user_id}/restrictions",
    response_model=ClubRestrictionResponse,
    status_code=201,
    summary="Применить ограничение к участнику",
)
def create_club_restriction(
    club_id: int,
    member_user_id: int,
    payload: ClubRestrictionCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_moderation_role(db, club_id, current_user.id)
    # Serialize restriction creation per community. The partial unique index is
    # the final guard for concurrent requests, while this lock makes expiry
    # cleanup and audit creation deterministic on PostgreSQL.
    club = (
        db.query(Club)
        .filter(Club.id == club_id)
        .populate_existing()
        .with_for_update()
        .first()
        or club
    )
    actor = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == current_user.id,
    ).with_for_update().first()
    actor_role = _role_for_member(club, actor) if actor else None
    if actor_role not in MODERATION_ROLES | {"owner"}:
        raise HTTPException(status_code=409, detail="Полномочия изменились, повторите действие")
    target, target_role = _require_target_member(db, club, actor_role, member_user_id)
    if member_user_id == current_user.id or target_role == "owner":
        raise HTTPException(status_code=403, detail="Нельзя ограничить владельца или самого себя")

    ends_at = _as_utc_aware(payload.ends_at)
    active = _active_restriction(db, club_id, member_user_id, payload.restriction_type)
    if active:
        raise HTTPException(status_code=409, detail="Такое действующее ограничение уже существует")

    row = ClubRestriction(
        club_id=club_id,
        user_id=member_user_id,
        restriction_type=payload.restriction_type,
        reason=payload.reason.strip(),
        ends_at=ends_at,
        actor_id=current_user.id,
        is_active=True,
    )
    try:
        db.add(row)
        db.flush()
    except IntegrityError:
        db.rollback()
        raise HTTPException(status_code=409, detail="Такое действующее ограничение уже существует")
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="restriction_applied",
        target_type="user",
        target_id=member_user_id,
        reason=row.reason,
        starts_at=row.starts_at,
        ends_at=ends_at,
        metadata={"restriction_type": row.restriction_type},
    )
    db.commit()
    db.refresh(row)
    return _serialize_restriction(row)


@router.delete("/clubs/{club_id}/posts/{post_id}", summary="Удалить публикацию сообщества")
def delete_club_post(
    club_id: int,
    post_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_moderation_role(db, club_id, current_user.id)
    post = db.query(ClubPost).filter(ClubPost.id == post_id, ClubPost.club_id == club_id).first()
    if not post:
        raise HTTPException(status_code=404, detail="Публикация не найдена")
    author_member = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == post.user_id,
    ).first()
    author_role = _role_for_member(club, author_member) if author_member else None
    if post.user_id != current_user.id and (
        actor_role not in MODERATION_ROLES
        or (actor_role == "moderator" and author_role == "owner")
    ):
        raise HTTPException(status_code=403, detail="Недостаточно полномочий для удаления публикации")
    db.query(ClubComment).filter(ClubComment.post_id == post_id).delete(synchronize_session=False)
    db.query(ClubPostReaction).filter(ClubPostReaction.post_id == post_id).delete(synchronize_session=False)
    db.delete(post)
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="post_deleted",
        target_type="post",
        target_id=post_id,
    )
    db.commit()
    return {"status": "deleted"}


@router.get(
    "/clubs/{club_id}/restrictions",
    response_model=list[ClubRestrictionResponse],
    summary="Получить ограничения сообщества",
)
def list_club_restrictions(
    club_id: int,
    restriction_type: str = Query(default="all", pattern="^(all|ban|mute)$"),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _require_moderation_role(db, club_id, current_user.id)
    query = db.query(ClubRestriction).filter(ClubRestriction.club_id == club_id)
    if restriction_type != "all":
        query = query.filter(ClubRestriction.restriction_type == restriction_type)
    return [_serialize_restriction(row) for row in query.order_by(ClubRestriction.created_at.desc()).limit(200).all()]


@router.delete(
    "/clubs/{club_id}/members/{member_user_id}/restrictions/{restriction_id}",
    summary="Снять ограничение с участника",
)
def revoke_club_restriction(
    club_id: int,
    member_user_id: int,
    restriction_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_moderation_role(db, club_id, current_user.id)
    row = db.query(ClubRestriction).filter(
        ClubRestriction.id == restriction_id,
        ClubRestriction.club_id == club_id,
        ClubRestriction.user_id == member_user_id,
    ).first()
    if not row:
        raise HTTPException(status_code=404, detail="Ограничение не найдено")
    target = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == member_user_id,
    ).first()
    if target:
        target_role = _role_for_member(club, target) or target.role
        if target_role == "owner":
            raise HTTPException(status_code=403, detail="Нельзя изменять ограничения владельца")
        if not _can_manage_role(actor_role, target_role):
            raise HTTPException(status_code=403, detail="Недостаточно полномочий для этого участника")
    if row.revoked_at is None:
        row.revoked_at = datetime.now(timezone.utc)
        row.revoked_by = current_user.id
        row.is_active = False
        _create_audit_log(
            db,
            club_id=club_id,
            actor_id=current_user.id,
            action="restriction_revoked",
            target_type="user",
            target_id=member_user_id,
            reason=row.reason,
            metadata={"restriction_type": row.restriction_type},
        )
        db.commit()
    return {"status": "revoked"}


@router.post(
    "/clubs/{club_id}/reports",
    response_model=ClubReportResponse,
    status_code=201,
    summary="Создать жалобу",
)
def create_club_report(
    club_id: int,
    payload: ClubReportCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _get_club_or_404(db, club_id)
    _club_member(db, club_id, current_user.id)
    _validate_report_target(db, club_id, payload.target_type, payload.target_id)
    duplicate = db.query(ClubReport).filter(
        ClubReport.club_id == club_id,
        ClubReport.reporter_id == current_user.id,
        ClubReport.target_type == payload.target_type,
        ClubReport.target_id == payload.target_id,
        ClubReport.status == "open",
    ).first()
    if duplicate:
        raise HTTPException(status_code=409, detail="Такая жалоба уже находится на рассмотрении")
    row = ClubReport(
        club_id=club_id,
        reporter_id=current_user.id,
        target_type=payload.target_type,
        target_id=payload.target_id,
        reason=payload.reason.strip(),
        description=payload.description.strip() if payload.description else None,
    )
    db.add(row)
    db.flush()
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="report_created",
        target_type=payload.target_type,
        target_id=payload.target_id,
        reason=row.reason,
    )
    db.commit()
    db.refresh(row)
    return _serialize_report(row)


@router.get(
    "/clubs/{club_id}/reports",
    response_model=list[ClubReportResponse],
    summary="Получить жалобы сообщества",
)
def list_club_reports(
    club_id: int,
    status: str = Query(default="open", pattern="^(open|reviewed|dismissed|actioned|all)$"),
    offset: int = Query(default=0, ge=0, le=10000),
    limit: int = Query(default=50, ge=1, le=100),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _require_moderation_role(db, club_id, current_user.id)
    query = db.query(ClubReport).filter(ClubReport.club_id == club_id)
    if status != "all":
        query = query.filter(ClubReport.status == status)
    rows = query.order_by(ClubReport.created_at.desc()).offset(offset).limit(limit).all()
    return [_serialize_report(row) for row in rows]


@router.patch(
    "/clubs/{club_id}/reports/{report_id}",
    response_model=ClubReportResponse,
    summary="Рассмотреть жалобу",
)
def review_club_report(
    club_id: int,
    report_id: int,
    payload: ClubReportReview,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _require_moderation_role(db, club_id, current_user.id)
    row = db.query(ClubReport).filter(
        ClubReport.id == report_id,
        ClubReport.club_id == club_id,
    ).with_for_update().first()
    if not row:
        raise HTTPException(status_code=404, detail="Жалоба не найдена")
    if row.status != "open":
        raise HTTPException(status_code=409, detail="Жалоба уже рассмотрена")
    row.status = payload.status
    row.reviewer_id = current_user.id
    row.review_note = payload.review_note.strip() if payload.review_note else None
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="report_resolved",
        target_type=row.target_type,
        target_id=row.target_id,
        reason=row.review_note,
        metadata={"status": row.status, "report_id": row.id},
    )
    db.commit()
    db.refresh(row)
    return _serialize_report(row)


@router.get("/clubs/{club_id}/audit-log", summary="Журнал действий сообщества")
def list_club_audit_log(
    club_id: int,
    offset: int = Query(default=0, ge=0, le=10000),
    limit: int = Query(default=50, ge=1, le=100),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _require_management_role(db, club_id, current_user.id)
    rows = (
        db.query(ClubAuditLog)
        .filter(ClubAuditLog.club_id == club_id)
        .order_by(ClubAuditLog.created_at.desc())
        .offset(offset)
        .limit(limit)
        .all()
    )
    result = []
    for row in rows:
        try:
            metadata = json.loads(row.metadata_json) if row.metadata_json else None
        except (TypeError, json.JSONDecodeError):
            metadata = None
        result.append({
            "id": row.id,
            "club_id": row.club_id,
            "actor_id": row.actor_id,
            "action": row.action,
            "target_type": row.target_type,
            "target_id": row.target_id,
            "reason": row.reason,
            "starts_at": _as_utc_aware(row.starts_at).isoformat() if row.starts_at else None,
            "ends_at": _as_utc_aware(row.ends_at).isoformat() if row.ends_at else None,
            "metadata": metadata,
            "created_at": _as_utc_aware(row.created_at).isoformat() if row.created_at else "",
        })
    return result


@router.post(
    "/clubs/{club_id}/owner-transfer",
    response_model=ClubResponse,
    summary="Передать владение сообществом",
)
def transfer_club_ownership(
    club_id: int,
    payload: ClubOwnershipTransfer,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_management_role(db, club_id, current_user.id)
    if actor_role != "owner":
        raise HTTPException(status_code=403, detail="Передать владение может только текущий владелец")
    if payload.user_id == current_user.id:
        raise HTTPException(status_code=400, detail="Новый владелец должен быть другим участником")
    locked_club = (
        db.query(Club)
        .filter(Club.id == club_id)
        .populate_existing()
        .with_for_update()
        .first()
    )
    if not locked_club or (locked_club.owner_id or locked_club.creator_id) != current_user.id:
        raise HTTPException(status_code=409, detail="Владелец сообщества изменился, повторите действие")
    target = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == payload.user_id,
    ).with_for_update().first()
    if not target:
        raise HTTPException(status_code=400, detail="Новый владелец должен быть участником сообщества")
    if _active_restriction(db, club_id, payload.user_id, "ban"):
        raise HTTPException(status_code=400, detail="Заблокированный участник не может стать владельцем")
    if _active_restriction(db, club_id, payload.user_id, "mute"):
        raise HTTPException(status_code=400, detail="Ограниченный участник не может стать владельцем")
    old_owner = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == current_user.id,
    ).populate_existing().with_for_update().first()
    if not old_owner or old_owner.role != "owner":
        raise HTTPException(status_code=409, detail="Текущий владелец больше не состоит в сообществе")
    db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.role == "owner",
        ClubMember.user_id != payload.user_id,
    ).update({ClubMember.role: "admin"}, synchronize_session=False)
    old_owner.role = "admin"
    target.role = "owner"
    locked_club.owner_id = payload.user_id
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="owner_transferred",
        target_type="user",
        target_id=payload.user_id,
    )
    db.commit()
    db.refresh(locked_club)
    return _club_response(db, locked_club, current_user.id)


@router.get("/clubs/notifications/recent", response_model=list[ClubNotificationResponse], summary="Недавние уведомления клубов")
def get_club_notifications_recent(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    cutoff = datetime.now(timezone.utc) - timedelta(minutes=30)
    rows = (
        db.query(ClubNotification)
        .filter(
            ClubNotification.user_id == current_user.id,
            ClubNotification.read_at.is_(None),
            ClubNotification.created_at >= cutoff,
        )
        .order_by(ClubNotification.created_at.asc())
        .limit(20)
        .all()
    )
    return [
        ClubNotificationResponse(
            id=n.id,
            club_id=n.club_id,
            event_type=n.event_type,
            title=n.title,
            message=n.message,
            club_name=n.club_name,
            created_at=n.created_at.isoformat() if n.created_at else "",
        )
        for n in rows
    ]


@router.post("/clubs/notifications/{notification_id}/read", summary="Отметить уведомление прочитанным")
def mark_club_notification_read(
    notification_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    n = (
        db.query(ClubNotification)
        .filter(ClubNotification.id == notification_id, ClubNotification.user_id == current_user.id)
        .first()
    )
    if n and n.read_at is None:
        n.read_at = datetime.now(timezone.utc)
        db.commit()
    return {"status": "ok"}


@router.get("/clubs/{club_id}/posts", response_model=list[ClubPostResponse], summary="Посты клуба")
def list_club_posts(
    club_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)
    _require_club_access(db, club, current_user.id)
    posts = db.query(ClubPost).filter(ClubPost.club_id == club_id).order_by(ClubPost.created_at.desc()).limit(100).all()
    out = []
    for p in posts:
        u = db.query(User).filter(User.id == p.user_id).first()
        if not u:
            continue
        options = json.loads(p.poll_options) if p.poll_options else None
        vote_counts, my_vote = _poll_vote_summary(db, p, current_user.id) if p.post_type == "poll" else (None, None)
        reaction_rows = db.query(ClubPostReaction.emoji, func.count(ClubPostReaction.id)).filter(
            ClubPostReaction.post_id == p.id
        ).group_by(ClubPostReaction.emoji).all()
        out.append(
            ClubPostResponse(
                id=p.id,
                club_id=p.club_id,
                user=_user_card(db, u, current_user.id, community_context=True),
                post_type=p.post_type,
                body=p.body,
                poll_options=options,
                poll_votes=vote_counts,
                my_vote=my_vote,
                created_at=p.created_at.isoformat() if p.created_at else "",
                comments_count=db.query(ClubComment).filter(ClubComment.post_id == p.id).count(),
                reactions={emoji: count for emoji, count in reaction_rows},
            )
        )
    return out


@router.post("/clubs/{club_id}/posts", response_model=ClubPostResponse, summary="Создать пост в клубе")
def create_club_post(
    club_id: int,
    payload: ClubPostCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)
    member = _club_member(db, club_id, current_user.id)
    _ensure_can_publish(db, club, member)
    options_json = None
    if payload.post_type == "poll":
        opts = [o.strip() for o in (payload.poll_options or []) if o.strip()]
        if len(opts) < 2:
            raise HTTPException(status_code=400, detail="Опрос должен содержать минимум 2 варианта")
        options_json = json.dumps(opts, ensure_ascii=False)
    post = ClubPost(
        club_id=club_id,
        user_id=current_user.id,
        post_type=payload.post_type,
        body=(payload.body or "").strip() or None,
        poll_options=options_json,
        poll_votes=None,
    )
    db.add(post)
    db.commit()
    db.refresh(post)
    u = db.query(User).filter(User.id == current_user.id).first()
    return ClubPostResponse(
        id=post.id,
        club_id=post.club_id,
        user=_user_card(db, u, current_user.id, community_context=True),
        post_type=post.post_type,
        body=post.body,
        poll_options=json.loads(post.poll_options) if post.poll_options else None,
        poll_votes={option: 0 for option in (json.loads(post.poll_options) if post.poll_options else [])}
        if post.poll_options else None,
        my_vote=None,
        created_at=post.created_at.isoformat() if post.created_at else "",
        comments_count=0,
        reactions={},
    )


@router.get(
    "/clubs/{club_id}/posts/{post_id}/comments",
    response_model=list[ClubCommentResponse],
    summary="Комментарии поста сообщества",
)
def list_club_comments(
    club_id: int,
    post_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)
    _require_club_access(db, club, current_user.id)
    post = db.query(ClubPost).filter(ClubPost.id == post_id, ClubPost.club_id == club_id).first()
    if not post:
        raise HTTPException(status_code=404, detail="Пост не найден")
    rows = db.query(ClubComment).filter(ClubComment.post_id == post_id).order_by(ClubComment.created_at.asc()).all()
    result = []
    for row in rows:
        user = db.query(User).filter(User.id == row.user_id).first()
        if user:
            result.append(
                ClubCommentResponse(
                    id=row.id,
                    post_id=row.post_id,
                    user=_user_card(db, user, current_user.id, community_context=True),
                    text=row.text,
                    created_at=row.created_at.isoformat() if row.created_at else "",
                )
            )
    return result


@router.post(
    "/clubs/{club_id}/posts/{post_id}/comments",
    response_model=ClubCommentResponse,
    summary="Добавить комментарий к посту сообщества",
)
def create_club_comment(
    club_id: int,
    post_id: int,
    payload: ClubCommentCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)
    member = _club_member(db, club_id, current_user.id)
    if _active_restriction(db, club_id, member.user_id, "mute"):
        raise HTTPException(status_code=403, detail="Комментарии и взаимодействия временно ограничены")
    if not club.comments_enabled:
        raise HTTPException(status_code=403, detail="Комментарии отключены администратором сообщества")
    post = db.query(ClubPost).filter(ClubPost.id == post_id, ClubPost.club_id == club_id).first()
    if not post:
        raise HTTPException(status_code=404, detail="Пост не найден")
    text = payload.text.strip()
    if not text:
        raise HTTPException(status_code=400, detail="Комментарий не может быть пустым")
    comment = ClubComment(post_id=post_id, user_id=current_user.id, text=text)
    db.add(comment)
    db.commit()
    db.refresh(comment)
    return ClubCommentResponse(
        id=comment.id,
        post_id=comment.post_id,
        user=_user_card(db, current_user, current_user.id, community_context=True),
        text=comment.text,
        created_at=comment.created_at.isoformat() if comment.created_at else "",
    )


@router.delete(
    "/clubs/{club_id}/posts/{post_id}/comments/{comment_id}",
    summary="Удалить комментарий сообщества",
)
def delete_club_comment(
    club_id: int,
    post_id: int,
    comment_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club, _, actor_role = _require_moderation_role(db, club_id, current_user.id)
    post = db.query(ClubPost).filter(ClubPost.id == post_id, ClubPost.club_id == club_id).first()
    if not post:
        raise HTTPException(status_code=404, detail="Публикация не найдена")
    comment = db.query(ClubComment).filter(
        ClubComment.id == comment_id,
        ClubComment.post_id == post_id,
    ).first()
    if not comment:
        raise HTTPException(status_code=404, detail="Комментарий не найден")
    author_member = db.query(ClubMember).filter(
        ClubMember.club_id == club_id,
        ClubMember.user_id == comment.user_id,
    ).first()
    author_role = _role_for_member(club, author_member) if author_member else None
    if comment.user_id != current_user.id and (
        actor_role not in MODERATION_ROLES
        or (actor_role == "moderator" and author_role == "owner")
    ):
        raise HTTPException(status_code=403, detail="Недостаточно полномочий для удаления комментария")
    db.delete(comment)
    _create_audit_log(
        db,
        club_id=club_id,
        actor_id=current_user.id,
        action="comment_deleted",
        target_type="comment",
        target_id=comment_id,
    )
    db.commit()
    return {"status": "deleted"}


@router.post(
    "/clubs/{club_id}/posts/{post_id}/reactions",
    summary="Поставить реакцию на пост сообщества",
)
def set_club_post_reaction(
    club_id: int,
    post_id: int,
    payload: ClubReactionCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    club = _get_club_or_404(db, club_id)
    member = _club_member(db, club_id, current_user.id)
    if _active_restriction(db, club_id, member.user_id, "mute"):
        raise HTTPException(status_code=403, detail="Реакции и взаимодействия временно ограничены")
    post = db.query(ClubPost).filter(ClubPost.id == post_id, ClubPost.club_id == club_id).first()
    if not post:
        raise HTTPException(status_code=404, detail="Пост не найден")
    emoji = payload.emoji.strip()
    if emoji not in _club_reactions(club):
        raise HTTPException(status_code=400, detail="Эта реакция не разрешена в сообществе")
    reaction = db.query(ClubPostReaction).filter(
        ClubPostReaction.post_id == post_id,
        ClubPostReaction.user_id == current_user.id,
    ).first()
    if reaction:
        reaction.emoji = emoji
    else:
        db.add(ClubPostReaction(post_id=post_id, user_id=current_user.id, emoji=emoji))
    db.commit()
    return {"status": "ok", "emoji": emoji}


@router.delete(
    "/clubs/{club_id}/posts/{post_id}/reactions",
    summary="Удалить свою реакцию с поста сообщества",
)
def remove_club_post_reaction(
    club_id: int,
    post_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    _get_club_or_404(db, club_id)
    _club_member(db, club_id, current_user.id)
    post = db.query(ClubPost).filter(ClubPost.id == post_id, ClubPost.club_id == club_id).first()
    if not post:
        raise HTTPException(status_code=404, detail="Пост не найден")
    reaction = db.query(ClubPostReaction).filter(
        ClubPostReaction.post_id == post_id,
        ClubPostReaction.user_id == current_user.id,
    ).first()
    if reaction:
        db.delete(reaction)
        db.commit()
    return {"status": "ok"}


@router.post("/clubs/{club_id}/posts/{post_id}/vote", summary="Голос в опросе клуба")
def vote_club_poll(
    club_id: int,
    post_id: int,
    payload: ClubPollVote,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    member = _club_member(db, club_id, current_user.id)
    if _active_restriction(db, club_id, member.user_id, "mute"):
        raise HTTPException(status_code=403, detail="Голосование и взаимодействия временно ограничены")
    post = db.query(ClubPost).filter(
        ClubPost.id == post_id,
        ClubPost.club_id == club_id,
        ClubPost.post_type == "poll",
    ).first()
    if not post:
        raise HTTPException(status_code=404, detail="Опрос не найден")
    options = json.loads(post.poll_options) if post.poll_options else []
    if payload.option not in options:
        raise HTTPException(status_code=400, detail="Неверный вариант ответа")
    vote = db.query(ClubPollVoteModel).filter(
        ClubPollVoteModel.post_id == post_id,
        ClubPollVoteModel.user_id == current_user.id,
    ).first()
    if vote:
        vote.option = payload.option
    else:
        db.add(ClubPollVoteModel(post_id=post_id, user_id=current_user.id, option=payload.option))
    try:
        db.commit()
    except IntegrityError:
        db.rollback()
        raise HTTPException(status_code=409, detail="Голос уже изменяется параллельным запросом")
    return {"status": "ok", "option": payload.option}

@router.post("/challenges/{challenge_id}/leave", summary="Покинуть челлендж")
def leave_challenge(
    challenge_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    p = db.query(ChallengeParticipant).filter(
        ChallengeParticipant.challenge_id == challenge_id, 
        ChallengeParticipant.user_id == current_user.id
    ).first()
    if not p:
        raise HTTPException(status_code=404, detail="Вы не участвуете в этом челлендже")
    
    db.delete(p)
    db.commit()
    return {"status": "ok"}

@router.get("/challenges/{challenge_id}/leaderboard", summary="Таблица лидеров челленджа")
def challenge_leaderboard(
    challenge_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    c = db.query(Challenge).filter(Challenge.id == challenge_id).first()
    if not c:
        raise HTTPException(status_code=404, detail="Челлендж не найден")

    challenge_progress_service.refresh_challenge(db, c)

    participants = db.query(ChallengeParticipant).filter(
        ChallengeParticipant.challenge_id == challenge_id
    ).order_by(ChallengeParticipant.progress.desc()).all()

    users = {
        u.id: u
        for u in db.query(User).filter(User.id.in_([p.user_id for p in participants])).all()
    }

    entries = []
    for idx, p in enumerate(participants):
        user = users.get(p.user_id)
        if not user:
            continue
        card = _user_card(db, user, current_user.id)
        entries.append({
            "user_id": p.user_id,
            "display_name": card["display_name"],
            "progress": p.progress,
            "is_me": p.user_id == current_user.id,
            "rank": idx + 1
        })

    return {
        "challenge_type": c.challenge_type,
        "target_value": c.target_value,
        "entries": entries,
    }
