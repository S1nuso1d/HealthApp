from base64 import b64decode
from datetime import datetime, timedelta, timezone

import pytest

from app.core.config import settings
from app.core.security import create_access_token
from app.models.activity import ActivityRecord
from app.models.profile import UserProfile
from app.models.social import FeedComment, FeedReaction
from app.models.user import User


def _headers(user):
    return {"Authorization": "Bearer " + create_access_token({"sub": str(user.id)})}


@pytest.fixture
def actors(db_session, test_user):
    guest = User(email="social-http-guest@example.com", hashed_password="fixture-only")
    db_session.add(guest)
    db_session.commit()
    return test_user, guest


def _activity(user, days_ago):
    start = datetime.now(timezone.utc) - timedelta(days=days_ago, minutes=40)
    return ActivityRecord(
        user_id=user.id, activity_type="walk", start_time=start,
        end_time=start + timedelta(minutes=25), duration_minutes=25, steps=2345,
    )


def test_linkable_activities_and_feed_post_comment_reaction_delete(client, db_session, actors):
    owner, guest = actors
    owner_h, guest_h = map(_headers, actors)
    current, old, guest_activity = _activity(owner, 1), _activity(owner, 16), _activity(guest, 1)
    db_session.add_all([current, old, guest_activity])
    db_session.commit()
    linkable = "/social/activities/linkable"
    assert client.get(linkable).status_code == 401
    assert [row["id"] for row in client.get(linkable, headers=owner_h).json()["activities"]] == [current.id]
    feed = "/social/feed"
    assert client.post(feed, headers=owner_h, json={}).status_code == 400
    assert client.post(feed, headers=owner_h, json={"activity_id": guest_activity.id}).status_code == 400
    private = client.post(feed, headers=owner_h, json={"body": "Private fixture", "visibility": "private"})
    created = client.post(feed, headers=owner_h, json={
        "body": "Public fixture", "visibility": "public", "activity_id": current.id,
    })
    assert private.status_code == created.status_code == 200
    post = f"{feed}/{created.json()['id']}"
    private_post = f"{feed}/{private.json()['id']}"
    comments = f"{post}/comments"
    assert client.get(f"{private_post}/comments", headers=guest_h).status_code == 403
    assert client.post(f"{private_post}/comments", headers=guest_h, json={"text": "Hidden"}).status_code == 403
    assert client.post(f"{private_post}/reactions", headers=guest_h, json={"emoji": "👍"}).status_code == 403
    assert client.post(comments, headers=guest_h, json={"text": ""}).status_code == 422
    comment = client.post(comments, headers=guest_h, json={"text": "Synthetic comment"})
    assert comment.status_code == 200
    listed = client.get(comments, headers=owner_h)
    assert listed.status_code == 200
    [reply] = listed.json()["comments"]
    assert reply["id"] == comment.json()["id"] and reply["text"] == "Synthetic comment"
    assert reply["author"]["user_id"] == guest.id and reply["author"]["is_self"] is False
    assert comment.json()["author"]["is_self"] is True
    reactions = f"{post}/reactions"
    assert client.post(reactions, headers=guest_h, json={"emoji": "invalid"}).status_code == 400
    for emoji, expected in (("👍", "added"), ("🔥", "updated"), ("🔥", "removed")):
        result = client.post(reactions, headers=guest_h, json={"emoji": emoji})
        assert result.status_code == 200 and result.json()["status"] == expected
    assert client.delete(post, headers=guest_h).status_code == 403
    assert client.delete(post, headers=owner_h).status_code == 200
    assert client.get(comments, headers=guest_h).status_code == 404


def test_feed_delete_does_not_leave_orphan_comments_and_reactions(client, db_session, actors):
    owner_h, guest_h = map(_headers, actors)
    created = client.post("/social/feed", headers=owner_h, json={"body": "Fixture", "visibility": "public"})
    post_id = created.json()["id"]
    url = f"/social/feed/{post_id}"
    assert client.post(f"{url}/comments", headers=guest_h, json={"text": "Fixture"}).status_code == 200
    assert client.post(f"{url}/reactions", headers=guest_h, json={"emoji": "👍"}).status_code == 200
    other = client.post("/social/feed", headers=guest_h, json={"body": "Other owner", "visibility": "public"})
    assert other.status_code == 200
    other_id = other.json()["id"]
    other_url = f"/social/feed/{other_id}"
    assert client.post(f"{other_url}/comments", headers=owner_h, json={"text": "Other fixture"}).status_code == 200
    assert client.post(f"{other_url}/reactions", headers=owner_h, json={"emoji": "🔥"}).status_code == 200

    def dependent_counts(pid):
        return tuple(db_session.query(model).filter_by(post_id=pid).count() for model in (FeedComment, FeedReaction))

    assert client.delete(url, headers=guest_h).status_code == 403
    assert dependent_counts(post_id) == (1, 1)
    assert client.delete(url, headers=owner_h).status_code == 200
    assert dependent_counts(post_id) == (0, 0)
    assert dependent_counts(other_id) == (1, 1)
    assert client.get(f"{other_url}/comments", headers=owner_h).status_code == 200


def test_pending_friend_request_decline_and_weekly_challenge_visibility(client, actors):
    owner, guest = actors
    owner_h, guest_h = map(_headers, actors)
    request = "/social/friends/request"
    incoming = "/social/friends/pending"
    initial = client.post(request, headers=owner_h, json={"user_id": guest.id})
    request_id = initial.json()["friendship_id"]
    decline = f"/social/friends/{request_id}/decline"
    assert client.get(incoming, headers=owner_h).json()["incoming"] == []
    assert [row["friendship_id"] for row in client.get(incoming, headers=guest_h).json()["incoming"]] == [request_id]
    assert client.post(decline, headers=owner_h).status_code == 404
    assert client.post(decline, headers=guest_h).json()["status"] == "declined"
    assert client.get(incoming, headers=guest_h).json()["incoming"] == []
    fresh = client.post(request, headers=owner_h, json={"user_id": guest.id}).json()["friendship_id"]
    assert client.post(f"/social/friends/{fresh}/accept", headers=guest_h).status_code == 200
    weekly = "/social/challenges/weekly"
    assert client.get(weekly).status_code == 401
    assert {row["user_id"] for row in client.get(weekly, headers=owner_h).json()["entries"]} == {owner.id, guest.id}
    assert client.put("/social/privacy", headers=guest_h, json={"show_activity_to_friends": False}).status_code == 200
    assert [row["user_id"] for row in client.get(weekly, headers=owner_h).json()["entries"]] == [owner.id]


def test_challenge_list_join_and_leave(client, actors):
    owner_h, guest_h = map(_headers, actors)
    url = "/social/challenges"
    assert client.get(url).status_code == 401
    created = client.post(url, headers=owner_h, json={
        "title": "Synthetic walk", "challenge_type": "steps", "target_value": 9000, "is_group": True,
    })
    assert created.status_code == 200
    challenge_id = created.json()["id"]
    leave = f"{url}/{challenge_id}/leave"
    assert client.post(leave, headers=guest_h).status_code == 404
    assert client.post(f"{url}/{challenge_id}/join", headers=guest_h).status_code == 200
    listing = client.get(url, headers=guest_h)
    assert listing.status_code == 200 and listing.json()[0]["my_progress"] == 0
    assert client.post(leave, headers=guest_h).status_code == 200
    assert client.get(url, headers=guest_h).json()[0]["my_progress"] is None
    assert client.post(leave, headers=guest_h).status_code == 404


def test_channel_detail_leave_member_removal_and_admin_transfer(client, actors):
    owner, guest = actors
    owner_h, guest_h = map(_headers, actors)
    channels = "/social/clubs"
    assert client.get(f"{channels}/99999", headers=owner_h).status_code == 404
    created = client.post(channels, headers=owner_h, json={"name": "Synthetic channel"})
    assert created.status_code == 200
    url = f"{channels}/{created.json()['id']}"
    assert client.get(url, headers=guest_h).json()["is_member"] is False
    assert client.post(f"{url}/join", headers=guest_h).status_code == 200
    assert client.get(url, headers=guest_h).json()["is_member"] is True
    assert client.post(f"{url}/leave", headers=guest_h).status_code == 200
    assert client.get(url, headers=guest_h).json()["is_member"] is False
    assert client.post(f"{url}/join", headers=guest_h).status_code == 200
    assert client.delete(f"{url}/members/{owner.id}", headers=guest_h).status_code == 403
    assert client.delete(f"{url}/members/{guest.id}", headers=owner_h).status_code == 200
    assert client.get(url, headers=guest_h).json()["is_member"] is False
    assert client.post(f"{url}/join", headers=guest_h).status_code == 200
    assert client.post(f"{url}/leave", headers=owner_h).status_code == 200
    assert client.get(f"{url}/members", headers=guest_h).json()[0]["role"] == "admin"


def test_public_user_avatar_and_private_access(client, db_session, actors, tmp_path, monkeypatch):
    owner, guest = actors
    owner_h, guest_h = map(_headers, actors)
    monkeypatch.setattr(settings, "AVATAR_DIR_PATH", tmp_path)
    db_session.add(UserProfile(user_id=owner.id))
    db_session.commit()
    avatar = f"/social/users/{owner.id}/avatar"
    assert client.get(avatar).status_code == 401
    assert client.get(avatar, headers=owner_h).status_code == 404
    png = b64decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jB9sAAAAASUVORK5CYII=")
    response = client.post("/profile/me/avatar", headers=owner_h, files={"file": ("sample.png", png, "image/png")})
    assert response.status_code == 200
    assert client.get(avatar, headers=guest_h).status_code == 403
    assert client.put("/social/privacy", headers=owner_h, json={"profile_visibility": "public"}).status_code == 200
    returned = client.get(avatar, headers=guest_h)
    assert returned.status_code == 200 and returned.content == png



def test_social_list_and_owner_update_positive_with_friend_visibility(client, actors):
    owner, guest = actors
    owner_h, guest_h = map(_headers, actors)
    channels = "/social/clubs"
    created = client.post(channels, headers=owner_h, json={"name": "Synthetic original"})
    assert created.status_code == 200
    club_id = created.json()["id"]
    updated = client.put(
        f"{channels}/{club_id}", headers=owner_h,
        json={"name": "Synthetic renamed", "description": "Fixture update"},
    )
    assert updated.status_code == 200 and updated.json()["name"] == "Synthetic renamed"
    listing = client.get(channels, headers=guest_h)
    assert listing.status_code == 200
    assert [(club["id"], club["name"]) for club in listing.json()] == [(club_id, "Synthetic renamed")]

    requested = client.post("/social/friends/request", headers=owner_h, json={"user_id": guest.id})
    request_id = requested.json()["friendship_id"]
    assert client.post(f"/social/friends/{request_id}/accept", headers=guest_h).status_code == 200
    friends = client.get("/social/friends", headers=guest_h)
    assert friends.status_code == 200
    assert [friend["user_id"] for friend in friends.json()["friends"]] == [owner.id]

    privacy = client.put(
        "/social/privacy", headers=owner_h,
        json={"profile_visibility": "friends", "feed_visibility": "friends"},
    )
    assert privacy.status_code == 200
    feed = "/social/feed"
    public_to_friends = client.post(feed, headers=owner_h, json={"body": "Fixture for friends", "visibility": "friends"})
    private = client.post(feed, headers=owner_h, json={"body": "Private fixture", "visibility": "private"})
    assert public_to_friends.status_code == private.status_code == 200
    post_id = public_to_friends.json()["id"]
    timeline = client.get(feed, headers=guest_h)
    assert timeline.status_code == 200
    assert [post["id"] for post in timeline.json()["posts"]] == [post_id]
    profile = client.get(f"/social/users/{owner.id}/profile", headers=guest_h)
    assert profile.status_code == 200
    assert profile.json()["user"]["user_id"] == owner.id and profile.json()["is_friend"] is True
    assert [post["id"] for post in profile.json()["posts"]] == [post_id]


def test_auth_rejects_malformed_recovery_email_and_invalid_registration_code(client, monkeypatch):
    from app.api import auth

    outbound = {}
    monkeypatch.setattr(auth, "send_registration_verification_email", lambda email, code: outbound.update({email: code}))
    monkeypatch.setattr(auth, "send_password_reset_code_email", lambda email, code: pytest.fail("unexpected recovery delivery"))
    assert client.post("/auth/forgot-password", json={"email": "not-an-email"}).status_code == 422
    complete = "/auth/register/complete"
    assert client.post(complete, json={"email": "not-an-email"}).status_code == 422
    email = "registration-negative@example.com"
    started = client.post("/auth/register/start", json={"email": email, "password": "Synthetic-fixture"})
    assert started.status_code == 200
    wrong_code = "000000" if outbound[email] != "000000" else "000001"
    assert client.post(complete, json={"email": email, "code": wrong_code, "password": "Synthetic-fixture"}).status_code == 400
