from datetime import datetime

from pydantic import BaseModel, Field


class CommunityCreate(BaseModel):
    name: str = Field(min_length=3, max_length=80)
    description: str = Field(default="", max_length=1000)
    kind: str = "community"
    is_private: bool = False
    join_mode: str | None = None          # по умолчанию: открытое — open, закрытое — request
    comments_mode: str = "everyone"
    post_permission: str | None = None    # по умолчанию: сообщество — members, канал — staff
    polls_enabled: bool = True
    allowed_reactions: list[str] | None = None


class CommunitySettingsUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=3, max_length=80)
    description: str | None = Field(default=None, max_length=1000)
    is_private: bool | None = None
    join_mode: str | None = None
    comments_mode: str | None = None
    post_permission: str | None = None
    polls_enabled: bool | None = None
    allowed_reactions: list[str] | None = None


class CommunityOut(BaseModel):
    id: int
    kind: str
    name: str
    description: str
    is_private: bool
    join_mode: str
    comments_mode: str
    post_permission: str
    polls_enabled: bool
    allowed_reactions: list[str]
    members_count: int
    my_role: str | None = None
    my_status: str | None = None
    created_at: datetime | None = None


class MemberOut(BaseModel):
    user_id: int
    nickname: str | None = None
    role: str
    status: str
    muted_until: datetime | None = None
    joined_at: datetime | None = None


class RoleBody(BaseModel):
    role: str


class MuteBody(BaseModel):
    minutes: int = Field(ge=1, le=60 * 24 * 365)


class BanBody(BaseModel):
    reason: str = Field(default="", max_length=200)


class TransferBody(BaseModel):
    user_id: int


class PostCreate(BaseModel):
    text: str = Field(min_length=1, max_length=5000)


class PostOut(BaseModel):
    id: int
    author_id: int | None
    author_nickname: str | None = None
    text: str
    pinned: bool
    comments_enabled: bool
    comments_count: int
    reactions: dict[str, int]          # эмодзи -> количество (в порядке набора сообщества)
    my_reaction: str | None = None
    created_at: datetime | None = None
    edited_at: datetime | None = None


class ReactionBody(BaseModel):
    emoji: str = Field(min_length=1, max_length=16)


class CommentsToggleBody(BaseModel):
    closed: bool


class CommentCreate(BaseModel):
    text: str = Field(min_length=1, max_length=2000)


class CommentOut(BaseModel):
    id: int
    author_id: int | None
    author_nickname: str | None = None
    text: str
    created_at: datetime | None = None


class ReportCreate(BaseModel):
    post_id: int | None = None
    comment_id: int | None = None
    reason: str = Field(min_length=3, max_length=200)


class ReportOut(BaseModel):
    id: int
    reporter_id: int
    post_id: int | None
    comment_id: int | None
    reason: str
    status: str
    created_at: datetime | None = None


class AuditOut(BaseModel):
    id: int
    actor_id: int | None
    action: str
    target_user_id: int | None
    details: dict
    created_at: datetime | None = None
