"""Права в сообществах: кто что может. Чистая логика без БД и FastAPI.

Роли: участник < модератор < администратор < владелец. Каждая проверка возвращает решение
с причиной на русском: её показывают пользователю как есть.
"""

from __future__ import annotations

import unicodedata
from dataclasses import dataclass

ROLES = ("member", "moderator", "admin", "owner")
RANK = {"member": 0, "moderator": 1, "admin": 2, "owner": 3}
ROLE_TITLES = {"member": "Участник", "moderator": "Модератор", "admin": "Администратор", "owner": "Владелец"}

KINDS = ("community", "channel")          # сообщество (общение) или канал (публикации для подписчиков)
JOIN_MODES = ("open", "request", "invite")
COMMENTS_MODES = ("everyone", "members", "closed")
POST_PERMISSIONS = ("members", "staff")   # кто может публиковать

DEFAULT_REACTIONS = ("👍", "❤️", "🔥", "😂", "😮", "😢")
MAX_REACTIONS = 8

# Действия
VIEW, POST, COMMENT, REACT = "view", "post", "comment", "react"
DELETE_OTHERS_CONTENT, PIN, MODERATE_MEMBERS = "delete_others_content", "pin", "moderate_members"
APPROVE_REQUESTS, HANDLE_REPORTS = "approve_requests", "handle_reports"
SET_ROLES, EDIT_SETTINGS, VIEW_AUDIT, DELETE_COMMUNITY = "set_roles", "edit_settings", "view_audit", "delete_community"

_MIN_ROLE = {
    DELETE_OTHERS_CONTENT: "moderator",
    MODERATE_MEMBERS: "moderator",
    APPROVE_REQUESTS: "moderator",
    HANDLE_REPORTS: "moderator",
    PIN: "admin",
    SET_ROLES: "admin",
    EDIT_SETTINGS: "admin",
    VIEW_AUDIT: "admin",
    DELETE_COMMUNITY: "owner",
}


@dataclass(frozen=True)
class CommunitySettings:
    kind: str = "community"
    is_private: bool = False
    join_mode: str = "open"
    comments_mode: str = "everyone"
    post_permission: str = "members"
    polls_enabled: bool = True
    allowed_reactions: tuple[str, ...] = DEFAULT_REACTIONS


@dataclass(frozen=True)
class Membership:
    """Положение пользователя в сообществе. role=None — не участник."""

    role: str | None = None
    status: str = "active"   # active | pending | invited | banned
    muted: bool = False


@dataclass(frozen=True)
class Decision:
    allowed: bool
    reason: str = ""


def _deny(reason: str) -> Decision:
    return Decision(False, reason)


_ALLOW = Decision(True)


def _is_active_member(m: Membership) -> bool:
    return m.role is not None and m.status == "active"


def can(action: str, settings: CommunitySettings, member: Membership) -> Decision:
    if member.status == "banned":
        return _deny("Вы заблокированы в этом сообществе")

    if not _is_active_member(member):
        # Посетитель (не участник или заявка ещё не одобрена)
        if action == VIEW:
            return _ALLOW if not settings.is_private else _deny("Закрытое сообщество: сначала нужно вступить")
        if action == COMMENT and settings.comments_mode == "everyone" and not settings.is_private:
            return _ALLOW
        if member.status == "pending":
            return _deny("Заявка на вступление ещё не одобрена")
        if member.status == "invited":
            return _deny("Примите приглашение, чтобы участвовать")
        return _deny("Сначала вступите в сообщество")

    rank = RANK[member.role]  # type: ignore[index]

    if action == VIEW:
        return _ALLOW
    if action == REACT:
        return _ALLOW
    if action == POST:
        if member.muted:
            return _deny("Вам временно запрещено писать в этом сообществе")
        if settings.kind == "channel" or settings.post_permission == "staff":
            return _ALLOW if rank >= RANK["admin"] else _deny("Публиковать здесь могут только администраторы")
        return _ALLOW
    if action == COMMENT:
        if settings.comments_mode == "closed":
            return _deny("Комментарии отключены")
        if member.muted:
            return _deny("Вам временно запрещено писать в этом сообществе")
        return _ALLOW
    minimum = _MIN_ROLE.get(action)
    if minimum is None:
        return _deny("Неизвестное действие")
    if rank >= RANK[minimum]:
        return _ALLOW
    return _deny(f"Нужна роль не ниже «{ROLE_TITLES[minimum].lower()}»")


def can_manage_member(actor_role: str, target_role: str | None) -> Decision:
    """Действовать на участника (мут, бан, исключение) можно только если вы старше его по роли."""
    if target_role is None:
        return _ALLOW
    if RANK[actor_role] > RANK[target_role]:
        return _ALLOW
    return _deny("Нельзя применять это действие к участнику той же или более высокой роли")


def can_assign_role(actor_role: str, target_role: str | None, new_role: str) -> Decision:
    """Назначать можно роль ниже своей; владельцем становятся только через передачу владения."""
    if new_role not in ROLES:
        return _deny("Неизвестная роль")
    if new_role == "owner":
        return _deny("Чтобы передать владение, используйте передачу владельца")
    if RANK[actor_role] < RANK["admin"]:
        return _deny("Менять роли могут администраторы и владелец")
    if target_role is not None and RANK[target_role] >= RANK[actor_role]:
        return _deny("Нельзя менять роль участника той же или более высокой роли")
    if RANK[new_role] >= RANK[actor_role]:
        return _deny("Нельзя назначить роль, равную своей или выше")
    return _ALLOW


# ---------- Реакции ----------

def is_valid_emoji(value: str) -> bool:
    """Один эмодзи (допускает составные: флаги, ZWJ-последовательности, цвет кожи, ❤️)."""
    value = value.strip()
    if not value or len(value) > 16:
        return False
    has_symbol = False
    for ch in value:
        category = unicodedata.category(ch)
        code = ord(ch)
        if ch.isspace() or (code < 128 and (ch.isalnum() or category.startswith("P"))):
            return False
        if code >= 0x1F000 or 0x2190 <= code <= 0x2BFF or 0x2600 <= code <= 0x27BF or code in (0x00A9, 0x00AE, 0x203C, 0x2049, 0x2122, 0x3030, 0x303D):
            has_symbol = True
    return has_symbol


def validate_reactions(values: list[str] | tuple[str, ...]) -> tuple[str, ...]:
    """Проверяет набор реакций сообщества: от 1 до 8 разных эмодзи."""
    cleaned: list[str] = []
    for raw in values:
        item = (raw or "").strip()
        if not is_valid_emoji(item):
            raise ValueError(f"«{raw}» не похоже на эмодзи")
        if item not in cleaned:
            cleaned.append(item)
    if not cleaned:
        raise ValueError("Выберите хотя бы одну реакцию")
    if len(cleaned) > MAX_REACTIONS:
        raise ValueError(f"Реакций может быть не больше {MAX_REACTIONS}")
    return tuple(cleaned)


def reaction_allowed(emoji: str, settings: CommunitySettings) -> Decision:
    if emoji in settings.allowed_reactions:
        return _ALLOW
    return _deny("Эта реакция не разрешена в сообществе")


def validate_settings_values(
    *,
    kind: str | None = None,
    join_mode: str | None = None,
    comments_mode: str | None = None,
    post_permission: str | None = None,
) -> None:
    for name, value, allowed in (
        ("kind", kind, KINDS),
        ("join_mode", join_mode, JOIN_MODES),
        ("comments_mode", comments_mode, COMMENTS_MODES),
        ("post_permission", post_permission, POST_PERMISSIONS),
    ):
        if value is not None and value not in allowed:
            raise ValueError(f"Недопустимое значение {name}: {value}")
