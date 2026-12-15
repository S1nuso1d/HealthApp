"""Сообщества: сценарии из жизни (реакции из выбранного набора, закрытые комментарии, роли, модерация)."""

from tests.test_resource_isolation import make_user


def uid(client, headers) -> int:
    return client.get("/profile/me", headers=headers).json()["user_id"]


def create(client, owner, **kw):
    body = {"name": "Бег и здоровый образ жизни", "description": "Бегаем вместе"}
    body.update(kw)
    resp = client.post("/communities", json=body, headers=owner)
    assert resp.status_code == 201, resp.text
    return resp.json()


def join(client, headers, cid):
    return client.post(f"/communities/{cid}/join", headers=headers)


def post(client, headers, cid, text="Сегодня впервые пробежал пять километров без остановки!"):
    resp = client.post(f"/communities/{cid}/posts", json={"text": text}, headers=headers)
    assert resp.status_code == 201, resp.text
    return resp.json()


def test_only_the_three_chosen_reactions_are_allowed_and_counted(client):
    owner, a, b = make_user(client), make_user(client), make_user(client)
    c = create(client, owner, allowed_reactions=["❤️", "🔥", "💪"])
    assert c["allowed_reactions"] == ["❤️", "🔥", "💪"]
    for h in (a, b):
        join(client, h, c["id"])
    p = post(client, a, c["id"])

    ok = client.put(f"/communities/{c['id']}/posts/{p['id']}/reaction", json={"emoji": "🔥"}, headers=b)
    assert ok.status_code == 200 and ok.json()["reactions"] == {"🔥": 1} and ok.json()["my_reaction"] == "🔥"
    assert client.put(f"/communities/{c['id']}/posts/{p['id']}/reaction", json={"emoji": "😂"}, headers=b).status_code == 403

    client.put(f"/communities/{c['id']}/posts/{p['id']}/reaction", json={"emoji": "❤️"}, headers=a)
    changed = client.put(f"/communities/{c['id']}/posts/{p['id']}/reaction", json={"emoji": "💪"}, headers=b).json()
    assert changed["reactions"] == {"❤️": 1, "💪": 1}  # реакцию можно заменить
    removed = client.delete(f"/communities/{c['id']}/posts/{p['id']}/reaction", headers=b).json()
    assert removed["reactions"] == {"❤️": 1} and removed["my_reaction"] is None


def test_reaction_set_must_be_real_emojis(client):
    owner = make_user(client)
    bad = client.post("/communities", json={"name": "Тест сообщество", "allowed_reactions": ["abc"]}, headers=owner)
    assert bad.status_code == 422
    too_many = client.post("/communities", json={"name": "Тест сообщество", "allowed_reactions": list("😀😁😂🤣😃😄😅😆😉")}, headers=owner)
    assert too_many.status_code == 422


def test_closing_comments_for_the_whole_community_and_for_one_post(client):
    owner, member = make_user(client), make_user(client)
    c = create(client, owner)
    join(client, member, c["id"])
    p1, p2 = post(client, owner, c["id"], "первый"), post(client, owner, c["id"], "второй")
    url = lambda p: f"/communities/{c['id']}/posts/{p['id']}/comments"

    assert client.post(url(p1), json={"text": "привет"}, headers=member).status_code == 201
    # закрыли комментарии у одной публикации
    assert client.put(url(p1), json={"closed": True}, headers=owner).status_code == 200
    assert client.post(url(p1), json={"text": "ещё"}, headers=member).status_code == 403
    assert client.post(url(p2), json={"text": "тут можно"}, headers=member).status_code == 201
    # участник не может закрывать чужие комментарии
    assert client.put(url(p2), json={"closed": True}, headers=member).status_code == 403
    # закрыли везде
    assert client.patch(f"/communities/{c['id']}/settings", json={"comments_mode": "closed"}, headers=owner).status_code == 200
    assert client.post(url(p2), json={"text": "уже нельзя"}, headers=member).status_code == 403
    posts = client.get(f"/communities/{c['id']}/posts", headers=member).json()
    assert all(item["comments_enabled"] is False for item in posts)


def test_only_staff_can_change_settings_and_everything_is_logged(client):
    owner, member = make_user(client), make_user(client)
    c = create(client, owner)
    join(client, member, c["id"])
    assert client.patch(f"/communities/{c['id']}/settings", json={"polls_enabled": False}, headers=member).status_code == 403
    assert client.patch(f"/communities/{c['id']}/settings", json={"allowed_reactions": ["🔥", "💪"]}, headers=owner).status_code == 200
    log = client.get(f"/communities/{c['id']}/audit", headers=owner).json()
    assert any(item["action"] == "settings_changed" for item in log)
    assert client.get(f"/communities/{c['id']}/audit", headers=member).status_code == 403


def test_channel_only_admins_publish_but_everyone_can_react(client):
    owner, sub = make_user(client), make_user(client)
    c = create(client, owner, kind="channel")
    assert c["post_permission"] == "staff"
    join(client, sub, c["id"])
    assert client.post(f"/communities/{c['id']}/posts", json={"text": "я тоже"}, headers=sub).status_code == 403
    p = post(client, owner, c["id"], "новость")
    assert client.put(f"/communities/{c['id']}/posts/{p['id']}/reaction", json={"emoji": "🔥"}, headers=sub).status_code == 200
    assert client.patch(f"/communities/{c['id']}/settings", json={"post_permission": "members"}, headers=owner).status_code == 422


def test_join_modes_requests_and_private_visibility(client):
    owner, u1, u2 = make_user(client), make_user(client), make_user(client)
    closed = create(client, owner, name="Закрытый клуб", is_private=True)
    assert closed["join_mode"] == "request"
    assert client.get(f"/communities/{closed['id']}/posts", headers=u1).status_code == 403
    assert all(x["id"] != closed["id"] for x in client.get("/communities?scope=discover", headers=u1).json())

    pending = join(client, u1, closed["id"]).json()
    assert pending["my_status"] == "pending"
    assert client.post(f"/communities/{closed['id']}/posts", json={"text": "x"}, headers=u1).status_code == 403
    requests = client.get(f"/communities/{closed['id']}/requests", headers=owner).json()
    assert len(requests) == 1
    assert client.post(f"/communities/{closed['id']}/requests/{requests[0]['user_id']}/approve", headers=owner).status_code == 200
    assert client.get(f"/communities/{closed['id']}/posts", headers=u1).status_code == 200

    by_invite = create(client, owner, name="Только по приглашению", join_mode="invite")
    assert join(client, u2, by_invite["id"]).status_code == 403
    assert client.post(f"/communities/{by_invite['id']}/invite/{uid(client, u2)}", headers=owner).status_code == 200
    assert join(client, u2, by_invite["id"]).json()["my_status"] == "active"


def test_moderation_ladder_mute_ban_and_rank_rules(client):
    owner, moderator, other_mod, member = (make_user(client) for _ in range(4))
    c = create(client, owner)
    for h in (moderator, other_mod, member):
        join(client, h, c["id"])
    cid = c["id"]
    for h in (moderator, other_mod):
        assert client.put(f"/communities/{cid}/members/{uid(client, h)}/role", json={"role": "moderator"}, headers=owner).status_code == 200

    # модератор не может назначать роли и банить равного
    assert client.put(f"/communities/{cid}/members/{uid(client, member)}/role", json={"role": "moderator"}, headers=moderator).status_code == 403
    assert client.post(f"/communities/{cid}/members/{uid(client, other_mod)}/ban", json={"reason": "x"}, headers=moderator).status_code == 403
    assert client.post(f"/communities/{cid}/members/{uid(client, owner)}/mute", json={"minutes": 5}, headers=moderator).status_code == 403

    # но может заглушить участника: писать нельзя, реагировать можно
    p = post(client, owner, cid, "пост")
    assert client.post(f"/communities/{cid}/members/{uid(client, member)}/mute", json={"minutes": 30}, headers=moderator).status_code == 200
    assert client.post(f"/communities/{cid}/posts/{p['id']}/comments", json={"text": "привет"}, headers=member).status_code == 403
    assert client.put(f"/communities/{cid}/posts/{p['id']}/reaction", json={"emoji": "🔥"}, headers=member).status_code == 200

    # и заблокировать: после бана доступа нет совсем, повторно вступить нельзя
    assert client.post(f"/communities/{cid}/members/{uid(client, member)}/ban", json={"reason": "спам"}, headers=moderator).status_code == 200
    assert client.get(f"/communities/{cid}/posts", headers=member).status_code == 403
    assert join(client, member, cid).status_code == 403
    assert client.delete(f"/communities/{cid}/members/{uid(client, member)}/ban", headers=moderator).status_code == 200
    actions = [x["action"] for x in client.get(f"/communities/{cid}/audit", headers=owner).json()]
    assert {"muted", "banned", "unbanned", "role_changed"} <= set(actions)


def test_moderators_remove_member_content_but_not_staff_content(client):
    owner, moderator, member = make_user(client), make_user(client), make_user(client)
    c = create(client, owner)
    cid = c["id"]
    for h in (moderator, member):
        join(client, h, cid)
    client.put(f"/communities/{cid}/members/{uid(client, moderator)}/role", json={"role": "moderator"}, headers=owner)
    member_post, owner_post = post(client, member, cid, "от участника"), post(client, owner, cid, "от владельца")
    assert client.delete(f"/communities/{cid}/posts/{owner_post['id']}", headers=moderator).status_code == 403
    assert client.delete(f"/communities/{cid}/posts/{member_post['id']}", headers=moderator).status_code == 200
    assert client.delete(f"/communities/{cid}/posts/{owner_post['id']}", headers=member).status_code == 403
    assert [p["id"] for p in client.get(f"/communities/{cid}/posts", headers=owner).json()] == [owner_post["id"]]


def test_pinned_posts_come_first_and_are_limited(client):
    owner = make_user(client)
    c = create(client, owner)
    ids = [post(client, owner, c["id"], f"пост {i}")["id"] for i in range(5)]
    for pid in ids[:3]:
        assert client.put(f"/communities/{c['id']}/posts/{pid}/pin", headers=owner).status_code == 200
    assert client.put(f"/communities/{c['id']}/posts/{ids[3]}/pin", headers=owner).status_code == 409
    feed = client.get(f"/communities/{c['id']}/posts", headers=owner).json()
    assert [p["pinned"] for p in feed][:3] == [True, True, True]


def test_reports_flow(client):
    owner, member, reporter = make_user(client), make_user(client), make_user(client)
    c = create(client, owner)
    for h in (member, reporter):
        join(client, h, c["id"])
    p = post(client, member, c["id"], "плохой пост")
    rep = client.post(f"/communities/{c['id']}/reports", json={"post_id": p["id"], "reason": "спам"}, headers=reporter)
    assert rep.status_code == 201
    assert client.get(f"/communities/{c['id']}/reports", headers=reporter).status_code == 403
    queue = client.get(f"/communities/{c['id']}/reports", headers=owner).json()
    assert len(queue) == 1
    assert client.post(f"/communities/{c['id']}/reports/{queue[0]['id']}/delete_content", headers=owner).status_code == 200
    assert client.get(f"/communities/{c['id']}/posts", headers=owner).json() == []


def test_owner_cannot_leave_but_can_transfer_and_delete(client):
    owner, heir = make_user(client), make_user(client)
    c = create(client, owner)
    join(client, heir, c["id"])
    assert client.post(f"/communities/{c['id']}/leave", headers=owner).status_code == 400
    assert client.post(f"/communities/{c['id']}/transfer", json={"user_id": uid(client, heir)}, headers=owner).status_code == 200
    assert client.delete(f"/communities/{c['id']}", headers=owner).status_code == 403   # теперь он админ
    assert client.delete(f"/communities/{c['id']}", headers=heir).status_code == 200
    assert client.get(f"/communities/{c['id']}", headers=heir).status_code == 404


def test_deleting_the_owner_account_passes_the_community_on(client):
    owner, member = make_user(client), make_user(client)
    c = create(client, owner)
    join(client, member, c["id"])
    post(client, owner, c["id"], "до удаления")
    assert client.post("/auth/delete-account", json={"password": "testpassword123"}, headers=owner).status_code == 200
    card = client.get(f"/communities/{c['id']}", headers=member).json()
    assert card["my_role"] == "owner"
    feed = client.get(f"/communities/{c['id']}/posts", headers=member).json()
    assert feed[0]["author_id"] is None and feed[0]["text"] == "до удаления"
