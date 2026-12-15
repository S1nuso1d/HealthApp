"""Права в сообществах (чистая логика, без БД)."""

import pytest

from app.services.communities.policy import (
    APPROVE_REQUESTS, COMMENT, DELETE_COMMUNITY, DELETE_OTHERS_CONTENT, EDIT_SETTINGS, MODERATE_MEMBERS, PIN,
    POST, REACT, SET_ROLES, VIEW, CommunitySettings, Membership, can, can_assign_role, can_manage_member,
    is_valid_emoji, reaction_allowed, validate_reactions,
)

OPEN = CommunitySettings()
member = Membership("member")
moderator = Membership("moderator")
admin = Membership("admin")
owner = Membership("owner")


def test_visitor_sees_public_but_not_private_communities():
    assert can(VIEW, OPEN, Membership()).allowed
    private = CommunitySettings(is_private=True)
    assert not can(VIEW, private, Membership()).allowed
    assert not can(POST, OPEN, Membership()).allowed


def test_closed_comments_block_everyone_including_staff():
    closed = CommunitySettings(comments_mode="closed")
    for who in (member, moderator, admin, owner):
        assert not can(COMMENT, closed, who).allowed
    assert can(COMMENT, CommunitySettings(comments_mode="members"), member).allowed


def test_only_admins_post_in_channels_and_staff_only_communities():
    channel = CommunitySettings(kind="channel")
    staff_only = CommunitySettings(post_permission="staff")
    for s in (channel, staff_only):
        assert not can(POST, s, member).allowed
        assert not can(POST, s, moderator).allowed
        assert can(POST, s, admin).allowed and can(POST, s, owner).allowed
    assert can(POST, OPEN, member).allowed


def test_muted_member_cannot_write_but_can_still_react():
    muted = Membership("member", muted=True)
    assert not can(POST, OPEN, muted).allowed and not can(COMMENT, OPEN, muted).allowed
    assert can(REACT, OPEN, muted).allowed


def test_banned_and_pending_are_blocked():
    assert not can(VIEW, OPEN, Membership("member", status="banned")).allowed
    assert "заблокированы" in can(REACT, OPEN, Membership("member", status="banned")).reason
    assert not can(REACT, OPEN, Membership("member", status="pending")).allowed


def test_role_ladder_for_staff_actions():
    assert not can(DELETE_OTHERS_CONTENT, OPEN, member).allowed
    assert can(DELETE_OTHERS_CONTENT, OPEN, moderator).allowed and can(MODERATE_MEMBERS, OPEN, moderator).allowed
    assert can(APPROVE_REQUESTS, OPEN, moderator).allowed
    assert not can(PIN, OPEN, moderator).allowed and can(PIN, OPEN, admin).allowed
    assert not can(EDIT_SETTINGS, OPEN, moderator).allowed and can(EDIT_SETTINGS, OPEN, admin).allowed
    assert can(SET_ROLES, OPEN, admin).allowed
    assert not can(DELETE_COMMUNITY, OPEN, admin).allowed and can(DELETE_COMMUNITY, OPEN, owner).allowed


def test_you_cannot_act_on_equal_or_higher_roles():
    assert can_manage_member("moderator", "member").allowed
    assert not can_manage_member("moderator", "moderator").allowed
    assert not can_manage_member("admin", "owner").allowed
    assert can_manage_member("owner", "admin").allowed


def test_role_assignment_rules():
    assert can_assign_role("admin", "member", "moderator").allowed
    assert not can_assign_role("admin", "member", "admin").allowed       # свою роль или выше не выдать
    assert not can_assign_role("admin", "admin", "member").allowed       # и нельзя разжаловать равного
    assert can_assign_role("owner", "member", "admin").allowed
    assert not can_assign_role("owner", "member", "owner").allowed       # только через передачу владения
    assert not can_assign_role("moderator", "member", "moderator").allowed


def test_emoji_validation_accepts_real_emojis_and_rejects_text():
    for ok in ("❤️", "🔥", "💪", "👍🏽", "🏳️‍🌈", "😂", "🇷🇺", "✅", "⭐"):
        assert is_valid_emoji(ok), ok
    for bad in ("a", "1", "ok", "", " ", "!!", "привет", "<script>"):
        assert not is_valid_emoji(bad), bad


def test_community_reaction_set_is_limited_and_deduplicated():
    assert validate_reactions(["❤️", "🔥", "💪", "🔥"]) == ("❤️", "🔥", "💪")
    with pytest.raises(ValueError):
        validate_reactions([])
    with pytest.raises(ValueError):
        validate_reactions(["❤️", "abc"])
    with pytest.raises(ValueError):
        validate_reactions(["😀", "😁", "😂", "🤣", "😃", "😄", "😅", "😆", "😉"])


def test_only_chosen_reactions_are_allowed():
    s = CommunitySettings(allowed_reactions=("❤️", "🔥", "💪"))
    assert reaction_allowed("🔥", s).allowed
    assert not reaction_allowed("😂", s).allowed
