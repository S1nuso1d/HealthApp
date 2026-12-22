from app.core.security import create_access_token
from app.models.social import FeedComment, FeedPost, FeedReaction
from app.models.user import User
import pytest


DEFAULT = ["👍", "❤️", "🔥", "👏", "😊"]
FEED = "/social/feed"


def headers(user):
    return {"Authorization": "Bearer " + create_access_token({"sub": str(user.id)})}


def create(client, user, **payload):
    response = client.post(FEED, headers=headers(user), json={"body": "Fixture", "visibility": "public", **payload})
    assert response.status_code == 200, response.json()
    return response.json()["id"]


def test_old_rows_and_omitted_or_null_settings_keep_legacy_defaults(client, db_session, test_user):
    assert client.get(FEED, headers=headers(test_user)).json()["interaction_settings_supported"] is True
    old = FeedPost(user_id=test_user.id, body="Existing legacy post", visibility="public")
    db_session.add(old)
    db_session.commit()
    omitted = create(client, test_user)
    explicit_null = create(client, test_user, allowed_reactions=None)
    rows = {row["id"]: row for row in client.get(FEED, headers=headers(test_user)).json()["posts"]}
    for post_id in (old.id, omitted, explicit_null):
        assert rows[post_id]["comments_enabled"] is True
        assert rows[post_id]["allowed_reactions"] == DEFAULT
    assert client.post(f"{FEED}/{old.id}/reactions", headers=headers(test_user), json={"emoji": "👍"}).status_code == 200
    assert client.post(f"{FEED}/{old.id}/reactions", headers=headers(test_user), json={"emoji": "🫶"}).status_code == 400
    assert client.post(f"{FEED}/{old.id}/comments", headers=headers(test_user), json={"text": "Allowed"}).status_code == 200


def test_personal_policy_controls_writes_but_preserves_comment_reads_and_acl(client, db_session, test_user):
    other = User(email="post-policy-reader@example.com", hashed_password="fixture-only")
    db_session.add(other)
    db_session.commit()
    reader, author = headers(other), headers(test_user)
    disabled = create(client, test_user, comments_enabled=False, allowed_reactions=[])
    private = create(client, test_user, comments_enabled=False, allowed_reactions=[], visibility="private")
    one = create(client, test_user, allowed_reactions=["🫶"])
    db_session.add(FeedComment(post_id=disabled, user_id=other.id, text="Existing comment"))
    db_session.commit()
    path = f"{FEED}/{disabled}"
    for actor in (reader, author):
        assert client.post(f"{path}/comments", headers=actor, json={"text": "Blocked"}).status_code == 403
        assert client.post(f"{path}/reactions", headers=actor, json={"emoji": "👍"}).status_code == 403
        assert [x["text"] for x in client.get(f"{path}/comments", headers=actor).json()["comments"]] == ["Existing comment"]
    list_result = client.get(FEED, headers=reader).json()["posts"]
    row = next(post for post in list_result if post["id"] == disabled)
    assert row["comments_enabled"] is False and row["allowed_reactions"] == [] and row["comments_count"] == 1
    assert not any(post["id"] == private for post in list_result)
    for endpoint, body in (("comments", {"text": "Blocked"}), ("reactions", {"emoji": "not-an-emoji"})):
        denial = client.post(f"{FEED}/{private}/{endpoint}", headers=reader, json=body)
        assert denial.status_code == 403
        assert denial.json()["detail"] == client.get(f"{FEED}/{private}/comments", headers=reader).json()["detail"]
    assert db_session.query(FeedComment).filter_by(post_id=disabled).count() == 1
    assert db_session.query(FeedReaction).filter_by(post_id=disabled).count() == 0
    assert client.post(f"{FEED}/{one}/reactions", headers=reader, json={"emoji": "👍"}).status_code == 400
    assert client.post(f"{FEED}/{one}/reactions", headers=reader, json={"emoji": "🫶"}).json()["status"] == "added"
    assert client.post(f"{FEED}/{one}/reactions", headers=reader, json={"emoji": "🫶"}).json()["status"] == "removed"
    assert db_session.query(FeedReaction).filter_by(post_id=one).count() == 0


@pytest.mark.parametrize("value", [["😊", "😊"], ["not-an-emoji"], DEFAULT + ["🫶", "😮", "👀"]])
def test_invalid_reaction_settings_do_not_create_posts(client, db_session, test_user, value):
    assert client.post(FEED, headers=headers(test_user), json={"body": "Invalid", "allowed_reactions": value}).status_code == 422
    assert db_session.query(FeedPost).filter_by(user_id=test_user.id).count() == 0


def test_seven_reactions_keep_author_order(client, test_user):
    allowed = ["🫶", "👀", "😊", "👍", "🎉", "✨", "🚀"]
    post_id = create(client, test_user, allowed_reactions=allowed)
    [post] = [row for row in client.get(FEED, headers=headers(test_user)).json()["posts"] if row["id"] == post_id]
    assert post["allowed_reactions"] == allowed
    profile = client.get(f"/social/users/{test_user.id}/profile", headers=headers(test_user))
    assert profile.status_code == 200
    [profile_post] = profile.json()["posts"]
    assert profile_post["allowed_reactions"] == allowed
    assert profile_post["comments_enabled"] is True
