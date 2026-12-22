"""Isolated HealthApp QA social demo using three existing synthetic accounts."""
import argparse
import json
import os
from collections import Counter
from pathlib import Path
import re
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener

ORIGIN = "http://192.168.31.198:18005"
CONTROL_DIR = "healthapp-v51-manual-27fc3b2f84d74524b29b15d46888d6e6"
MAIN_EMAIL = "test@test.com"
TAG = "[QA-ДЕМО]"
CLUB = f"{TAG} Лаборатория привычек"
DESCRIPTION = f"{TAG} Вымышленный канал для проверки ленты, участников и опросов."
FEED = [
    f"{TAG} Открываем неделю: выберите одну привычку, которую было легко заметить в дневнике.",
    f"{TAG} Мой сценарий: выйти на короткую прогулку после обеда и записать её в дневник.",
    f"{TAG} Проверяю напоминания. Удобно выбрать одно время и посмотреть, подходит ли оно.",
]
CLUB_POST = f"{TAG} Знакомство: в этом канале тестируем публикации без реальных личных данных."
POLL = f"{TAG} Какую карточку открыть первой?"
OPTIONS = ["Сон", "Движение", "Питание"]
COMMENT = f"{TAG} Спасибо, записала идею для тестовой недели."


class Stop(RuntimeError):
    pass


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


http = build_opener(ProxyHandler({}), NoRedirect())


def call(method, route, token=None, body=None, *, form=False):
    if not route.startswith("/") or route.startswith("//") or "\\" in route:
        raise Stop("Invalid QA path")
    data = None
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    if body is not None:
        data = (urlencode(body) if form else json.dumps(body, ensure_ascii=False)).encode()
        headers["Content-Type"] = "application/x-www-form-urlencoded" if form else "application/json"
    try:
        with http.open(Request(ORIGIN + route, method=method, data=data, headers=headers), timeout=12) as res:
            return json.load(res)
    except HTTPError as exc:
        raise Stop(f"{method} {route}: HTTP {exc.code}") from None
    except (URLError, TimeoutError, ValueError):
        raise Stop(f"{method} {route}: unavailable or invalid response") from None


def load_fixtures():
    local = os.environ.get("LOCALAPPDATA")
    if not local:
        raise Stop("LOCALAPPDATA is missing")
    path = Path(local) / "Temp" / CONTROL_DIR / "iteration4-fixtures-private.json"
    try:
        items = json.loads(path.read_text(encoding="utf-8-sig"))
    except (OSError, ValueError):
        raise Stop("Private QA fixture file unavailable or invalid") from None
    if not isinstance(items, list) or len(items) != 2 or not all(isinstance(item, dict) for item in items):
        raise Stop("Expected exactly two provisioned QA fixtures")
    for item in items:
        if not (re.fullmatch(r"[a-z0-9._+-]+@example\.(?:com|invalid)", item.get("email", ""), re.I)
                and re.fullmatch(r"[a-z0-9_]{3,32}", item.get("nickname", ""), re.I)
                and isinstance(item.get("password"), str) and item["password"]):
            raise Stop("Unrecognized fixture identity")
    if len({item["email"].casefold() for item in items}) != 2:
        raise Stop("Fixture accounts must be distinct")
    return items


def login(identity):
    auth = call("POST", "/auth/login", body={
        "username": identity["email"], "password": identity["password"],
    }, form=True)
    token = auth.get("access_token")
    if not isinstance(token, str) or not token:
        raise Stop("QA login did not return a session")
    profile = call("GET", "/profile/me", token)
    expected = identity.get("nickname")
    if expected and (profile.get("nickname") or "").casefold() != expected.casefold():
        raise Stop("Existing fixture profile does not match expected nickname")
    return int(profile["user_id"]), token


def unique(items, predicate, *, cap=None, description):
    matches = [row for row in items if predicate(row)]
    if len(matches) > 1:
        raise Stop(f"Duplicate demo {description}; no automatic modification")
    if not matches and cap is not None and len(items) >= cap:
        raise Stop(f"Cannot safely seed demo {description} in a capped listing")
    return matches[0] if matches else None


def seed(main, peers):
    counts = Counter()
    main_id, main_token = main

    def get(path, account=main):
        return call("GET", "/social" + path, account[1])

    def post(path, account, body=None):
        return call("POST", "/social" + path, account[1], body)

    accounts = [main, *peers]
    # Before any mutation, refuse profiles with visibility other than friends.
    if any(get("/privacy", account).get("feed_visibility") != "friends" for account in accounts):
        raise Stop("Expected existing friends-only feed privacy; no settings changed")
    for peer in peers:
        peer_id, _ = peer
        if any(row["user_id"] == peer_id for row in get("/friends")["friends"]):
            continue
        incoming = get("/friends/pending")["incoming"]
        incoming = next((row for row in incoming if row["user_id"] == peer_id), None)
        receiver = main
        if incoming is None:
            receiver = peer
            post("/friends/request", main, {"user_id": peer_id})
            incoming = next((row for row in get("/friends/pending", peer)["incoming"]
                             if row["user_id"] == main_id), None)
        if incoming is None:
            raise Stop("No matching synthetic friend request appeared")
        assert post(f"/friends/{int(incoming['friendship_id'])}/accept", receiver)["status"] == "accepted"
        counts["friendships"] += 1

    club = unique(get("/clubs"), lambda row: row["name"] == CLUB, description="club")
    if club and (club["creator_id"] != main_id or club["description"] != DESCRIPTION):
        raise Stop("Existing club marker is not owned by this demo")
    if club is None:
        club = post("/clubs", main, {"name": CLUB, "description": DESCRIPTION,
                                    "rules": f"{TAG} Только вымышленные материалы."})
        counts["clubs"] += 1
    club_id = int(club["id"])
    path = f"/clubs/{club_id}"
    for account in peers:
        if not get(path, account)["is_member"]:
            post(path + "/join", account)
            counts["memberships"] += 1

    for account, text, kind in ((main, CLUB_POST, "discussion"), (peers[0], POLL, "poll")):
        endpoint = path + "/posts"
        row = unique(get(endpoint, account),
                     lambda row: row.get("body") == text and row["user"]["user_id"] == account[0],
                     cap=100, description="club post")
        if row is None:
            row = post(endpoint, account, {"body": text, "post_type": kind,
                                           **({"poll_options": OPTIONS} if kind == "poll" else {})})
            counts["club_posts"] += 1
        if kind == "poll":
            voter = peers[1]
            poll = next((item for item in get(endpoint, voter) if item["id"] == row["id"]), None)
            if poll and poll["my_vote"] is None:
                post(endpoint + f"/{int(row['id'])}/vote", voter, {"option": OPTIONS[0]})
                counts["votes"] += 1

    for index, (author, text) in enumerate(zip(accounts, FEED)):
        reader = accounts[1] if index == 0 else main
        row = unique(get("/feed", author)["posts"],
                     lambda row: row["body"] == text and row["author"]["user_id"] == author[0],
                     cap=40, description="feed post")
        if row is None:
            row = post("/feed", author, {"body": text, "visibility": "friends"})
            counts["feed_posts"] += 1
        pid = int(row["id"])
        visible = next((item for item in get("/feed", reader)["posts"] if item["id"] == pid), None)
        if visible is None:
            raise Stop("New demo post is not visible to its intended synthetic friend")
        if visible["my_reaction"] is None:
            post(f"/feed/{pid}/reactions", reader, {"emoji": "\U0001f44d"})
            counts["reactions"] += 1
        endpoint = f"/feed/{pid}/comments"
        if not any(item["text"] == COMMENT and (item["author"] or {}).get("user_id") == reader[0]
                   for item in get(endpoint, reader)["comments"]):
            post(endpoint, reader, {"text": COMMENT})
            counts["comments"] += 1
    return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Write only this demo to the fixed QA server")
    args = parser.parse_args()
    if not args.apply:
        print("DRY RUN (no network): three existing QA profiles, two friendships, one club, three feed posts, two club posts, reactions, comments and one vote.")
        return
    password = os.environ.get("HEALTHAPP_QA_PASSWORD")
    if not password:
        raise Stop("HEALTHAPP_QA_PASSWORD is required")
    fixture = load_fixtures()
    health = call("GET", "/healthz")
    if health.get("environment") != "dev" or health.get("database") != "ok":
        raise Stop("Expected isolated dev QA with healthy database")
    primary = login({"email": MAIN_EMAIL, "password": password})
    peers = [login(account) for account in fixture]
    if len({entry[0] for entry in [primary, *peers]}) != 3:
        raise Stop("QA accounts did not resolve to three distinct profiles")
    print(json.dumps({"applied": True, "created": dict(seed(primary, peers))}, ensure_ascii=False))


if __name__ == "__main__":
    try:
        main()
    except (Stop, AssertionError, TypeError, KeyError) as error:
        # Never echo HTTP response bodies or arbitrary exceptions containing credentials.
        raise SystemExit(str(error) if isinstance(error, Stop) else "Unexpected QA contract; stopped.") from None
