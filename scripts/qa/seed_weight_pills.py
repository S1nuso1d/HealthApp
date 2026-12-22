"""Seed safe QA reminder fixtures via HealthApp API; this does not change weight.

Default is a dry run. Apply sequentially only on the dedicated fixed QA host.
"""
from __future__ import annotations

import argparse
import base64
import json
import os
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener

QA_HOST = "http://192.168.31.198:18005"
EMAIL = "test@test.com"
PASSWORD_ENV = "HEALTHAPP_QA_PASSWORD"
PILLS = (
    {"name": "QA · напоминание 1", "dosage": "", "time_of_day": "09:00:00", "is_active": False},
    {"name": "QA · напоминание 2", "dosage": "", "time_of_day": "20:00:00", "is_active": False},
)
LIMITATIONS = {
    "weight_history": "unsupported: device-local; profile weight and goals left untouched",
    "pill_history": "unsupported: device-local; only inactive reminder records are seeded",
}


class Refused(Exception):
    pass


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class Api:
    def __init__(self):
        self.opener = build_opener(ProxyHandler({}), NoRedirect())
        self.token = None

    def request(self, path, *, payload=None, form=None):
        headers = {"Accept": "application/json"}
        data = None
        if self.token is not None:
            headers["Authorization"] = "Bearer " + self.token
        if payload is not None:
            data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if form is not None:
            data = urlencode(form).encode("ascii")
            headers["Content-Type"] = "application/x-www-form-urlencoded"
        try:
            with self.opener.open(Request(QA_HOST + path, headers=headers, data=data), timeout=12) as res:
                return json.load(res)
        except HTTPError as exc:
            raise Refused(f"{path} returned HTTP {exc.code}; stopped.") from None
        except (URLError, TimeoutError, ValueError):
            raise Refused(f"{path} unavailable or invalid response; stopped.") from None

    def authenticate(self, password: str) -> int:
        health = self.request("/healthz")
        if not isinstance(health, dict) or health.get("environment") != "dev" or health.get("database") != "ok":
            raise Refused("Refused: missing healthy dev QA server marker.")
        result = self.request("/auth/login", form={"username": EMAIL, "password": password})
        token = result.get("access_token") if isinstance(result, dict) else None
        if not isinstance(token, str) or not token or len(token) > 8192:
            raise Refused("Refused: invalid QA login response.")
        # Not a local authenticator: the fixed QA server authenticated the fixed email.
        # The owner claim is checked against every returned reminder before writing.
        try:
            payload = token.split(".")[1]
            sub = json.loads(base64.urlsafe_b64decode(payload + "=" * (-len(payload) % 4)))["sub"]
            if not isinstance(sub, str) or not sub.isascii() or not sub.isdecimal() or int(sub) <= 0:
                raise ValueError
        except (ValueError, KeyError, IndexError, TypeError):
            raise Refused("Refused: invalid QA owner reference.") from None
        self.token = token
        return int(sub)


def missing_pills(rows, owner: int):
    if not isinstance(rows, list) or any(
        not isinstance(row, dict) or type(row.get("user_id")) is not int or row["user_id"] != owner
        or not isinstance(row.get("name"), str)
        for row in rows
    ):
        raise Refused("Refused: reminder list owner or format mismatch.")
    missing = []
    for expected in PILLS:
        matches = [row for row in rows if row["name"].strip().casefold() == expected["name"].casefold()]
        if not matches:
            missing.append(expected.copy())
        elif len(matches) != 1 or any(matches[0].get(k) != v for k, v in expected.items()) \
                or matches[0].get("is_active") is not False:
            raise Refused("Refused: existing QA reminder marker conflicts; no overwrite.")
    return missing


def seed(api: Api, owner: int, apply: bool):
    todo = missing_pills(api.request("/pills/"), owner)
    if not apply:
        return {"mode": "dry-run", "missing_inactive_reminders": len(todo), **LIMITATIONS}
    created = 0
    for payload in todo:
        # Re-check all owners and markers immediately before each POST. Do not retry
        # an ambiguous POST automatically; another run can inspect the stable marker.
        if payload not in missing_pills(api.request("/pills/"), owner):
            continue
        result = api.request("/pills/", payload=payload)
        if (not isinstance(result, dict) or result.get("user_id") != owner
                or result.get("is_active") is not False
                or any(result.get(k) != v for k, v in payload.items())):
            raise Refused("Refused: created reminder could not be verified; stopped.")
        created += 1
    if missing_pills(api.request("/pills/"), owner):
        raise Refused("Refused: reminder read-back is incomplete; stopped.")
    return {"mode": "apply", "created_inactive_reminders": created, "verified_inactive_reminders": len(PILLS), **LIMITATIONS}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Create only missing inactive QA reminders.")
    args = parser.parse_args()
    password = os.getenv(PASSWORD_ENV)
    if not password:
        if args.apply:
            parser.exit(2, f"Refused: set {PASSWORD_ENV} without putting it on the command line.\n")
        print(json.dumps({"mode": "offline dry-run", "planned_inactive_reminders": len(PILLS), **LIMITATIONS}))
        return 0
    api = Api()
    try:
        owner = api.authenticate(password)
        print(json.dumps(seed(api, owner, args.apply)))
    except Refused as exc:
        parser.exit(2, f"{exc}\n")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
