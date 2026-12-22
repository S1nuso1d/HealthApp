"""Preview or seed two fixture-owned stories on the fixed isolated QA origin only."""

import argparse
import re
import struct
import uuid
import zlib
from urllib.error import HTTPError, URLError
from urllib.request import Request

from seed_social_demo import ORIGIN, Stop, call, http, load_fixtures, login

MEDIA_PATH = re.compile(r"/social/feed/media/[a-f0-9]{32}\.png")
WIDTH, HEIGHT = 240, 420


def image(index):
    colors = ((31, 77, 146), (104, 49, 126))
    ink = bytes(colors[index])
    paper = bytes((236, 241, 252))
    # Two distinct fictional geometric cards, no photographs or embedded metadata.
    rows = bytearray()
    for y in range(HEIGHT):
        rows.append(0)
        for x in range(WIDTH):
            border = 22 <= x <= 217 and 42 <= y <= 377 and (
                x < 30 or x > 209 or y < 50 or y > 369
            )
            stripes = 66 <= x <= 174 and any(a <= y < a + 12 for a in range(148, 260, 34))
            rows.extend(paper if border or stripes else ink)

    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body))

    header = struct.pack(">IIBBBBB", WIDTH, HEIGHT, 8, 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(
        b"IDAT", zlib.compress(rows)
    ) + chunk(b"IEND", b"")


def upload(token, png):
    boundary = uuid.uuid4().hex
    part = (
        f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="qa-story.png"\r\n'
        'Content-Type: image/png\r\n\r\n'
    ).encode() + png + f"\r\n--{boundary}--\r\n".encode()
    return media_request("POST", "/social/feed/media", token, part,
                         f"multipart/form-data; boundary={boundary}")


def media_request(method, path, token, body=None, content_type=None):
    if (method == "POST" and path != "/social/feed/media") or (
        method == "GET" and not MEDIA_PATH.fullmatch(path)
    ) or method not in {"GET", "POST"}:
        raise Stop("Unexpected QA media path")
    headers = {"Authorization": f"Bearer {token}"}
    if content_type:
        headers["Content-Type"] = content_type
    try:
        req = Request(ORIGIN + path, data=body, headers=headers, method=method)
        with http.open(req, timeout=12) as res:
            return res.read(128 * 1024)
    except HTTPError as exc:
        raise Stop(f"QA media {method}: HTTP {exc.code}") from None
    except (URLError, TimeoutError):
        raise Stop(f"QA media {method}: unavailable") from None


def stories(owner):
    user_id, token = owner
    groups = call("GET", "/social/stories", token)["stories"]
    return [
        item for group in groups if group["author"]["user_id"] == user_id
        for item in group["items"]
    ]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Write only to authenticated QA fixtures")
    args = parser.parse_args()
    if not args.apply:
        print("Dry run: no requests sent. Will seed up to two synthetic fixture owners on", ORIGIN)
        return
    health = call("GET", "/healthz")
    if health.get("environment") != "dev" or health.get("database") != "ok":
        raise Stop("Expected isolated dev QA with healthy database")
    accounts = [login(identity) for identity in load_fixtures()]
    if accounts[0][0] == accounts[1][0]:
        raise Stop("Fixture owners are not distinct")
    for index, owner in enumerate(accounts):
        if stories(owner):
            print(f"Fixture {index + 1}: skipped; an active owner story already exists")
            continue
        png = image(index)
        token = owner[1]
        import json
        try:
            url = json.loads(upload(token, png))["url"]
        except (ValueError, KeyError, TypeError):
            raise Stop("Upload did not return a valid QA media path") from None
        if not isinstance(url, str) or not MEDIA_PATH.fullmatch(url):
            raise Stop("Unexpected QA media URL")
        if media_request("GET", url, token) != png:
            raise Stop("Uploaded QA PNG did not verify; no story published")
        created = call("POST", "/social/stories", token, {"media_url": url})
        if not any(row["id"] == created["id"] and row["media_url"] == url for row in stories(owner)):
            raise Stop("Published story was not found on the fixture owner")
        print(f"Fixture {index + 1}: published and read back one synthetic story (24h)")


if __name__ == "__main__":
    try:
        main()
    except Stop as exc:
        raise SystemExit(str(exc)) from None
