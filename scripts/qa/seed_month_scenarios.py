"""Seed only missing diary slots in the isolated HealthApp QA account.

Plan without I/O by default; with HEALTHAPP_QA_PASSWORD, dry run checks real
history. Explicit --apply is accepted only for the fixed, private QA endpoint.
"""
from __future__ import annotations

import argparse
from collections import Counter, defaultdict
from datetime import date, datetime, time, timedelta, timezone
import json
import os
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode, urlsplit
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener

QA_HOST = "http://192.168.31.198:18005"
EMAIL = "test@test.com"
PATHS = {
    "sleep": ("sleep_end", "/sleep/"),
    "meal": ("meal_time", "/meal/"),
    "hydration": ("record_time", "/hydration/"),
    "activity": ("start_time", "/activity/"),
    "states": ("record_time", "/states/"),
}
PHASES = ("baseline", "balanced", "sleep_deficit", "irregular", "recovery")
# Name, serving weight, protein, fat, carbohydrates; energy is computed from macros.
MENUS = {
    "baseline": [
        ("Овсянка, яблоко и яйцо", 330, 18, 14, 58),
        ("Курица, рис и овощи", 440, 44, 18, 75),
        ("Треска, картофель и салат", 410, 38, 21, 64),
    ],
    "balanced": [
        ("Овсянка с йогуртом и ягодами", 325, 22, 16, 72),
        ("Индейка с гречкой и овощами", 455, 51, 22, 90),
        ("Лосось с картофелем и салатом", 420, 42, 30, 65),
    ],
    "sleep_deficit": [
        ("Омлет и цельнозерновой тост", 330, 28, 22, 58),
        ("Курица с рисом и овощами", 460, 45, 25, 82),
        ("Паста с индейкой", 420, 37, 27, 96),
    ],
    "irregular": [
        ("Бургер и картофель фри", 455, 35, 54, 105),
        ("Пицца, три куска", 390, 40, 43, 111),
        ("Йогурт и банан", 260, 16, 8, 41),
    ],
    "recovery": [
        ("Творог, банан и овсяные хлопья", 340, 32, 14, 73),
        ("Рыба с рисом и овощами", 440, 46, 22, 90),
        ("Гречка с индейкой и овощами", 425, 42, 22, 74),
    ],
}
# Recovery-day offset: name, category, minute, grams, protein, fat, carbs.
RECOVERY_SNACKS = {
    0: ("Яблоко с йогуртом", "healthy", 15, 225, 11, 5, 28),
    2: ("Картофель фри, малая порция", "fast_food", 25, 100, 4, 15, 39),
    4: ("Творог с ягодами", "homemade", 40, 190, 21, 7, 17),
    6: ("Слойка с шоколадом", "junk", 55, 75, 5, 16, 33),
}
SETTINGS = {
    "baseline": (440, 72, 350, 6800, 40),
    "balanced": (480, 84, 450, 8800, 55),
    "sleep_deficit": (335, 54, 420, 7100, 38),
    "irregular": (395, 65, 260, 4600, 28),
    "recovery": (450, 79, 435, 7900, 49),
}


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class ApiFailure(Exception):
    pass


def check_host(raw: str, apply: bool) -> str:
    if raw == QA_HOST:
        return raw
    parsed = urlsplit(raw)
    if (not apply and parsed.scheme == "http" and parsed.hostname in {"127.0.0.1", "::1"}
            and parsed.netloc == (f"[::1]:{parsed.port}" if parsed.hostname == "::1" else f"127.0.0.1:{parsed.port}")
            and parsed.port and not (parsed.path or parsed.query or parsed.fragment)):
        return raw
    raise ValueError("Host refused: apply requires the fixed QA host; dry run may use explicit HTTP loopback.")


def at(day: date, hour: int, minute: int = 0) -> datetime:
    return datetime.combine(day, time(hour, minute), timezone.utc)


def utc(value: str) -> datetime:
    parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
    return parsed.astimezone(timezone.utc) if parsed.tzinfo else parsed.replace(tzinfo=timezone.utc)


def plan(end: date, include_self_reports=True, include_recovery_snacks=False):
    result = []
    for index in range(30):
        day = end - timedelta(days=29 - index)
        phase = PHASES[0 if index < 2 else 1 + (index - 2) // 7]
        hours, quality, water, steps, movement = SETTINGS[phase]
        wobble = (index % 5) - 2
        wake = at(day, 5 if phase == "sleep_deficit" else 6, 30 + 3 * wobble)
        bedtime = wake - timedelta(minutes=hours + wobble * 13)
        # Nights end on the selected day; short nights may legitimately start after midnight.
        marker = f"QA-DEMO-v1:{phase}:{day}"
        slots = [("sleep", "night", {
            "sleep_start": bedtime.isoformat(), "sleep_end": wake.isoformat(), "quality_score": quality + wobble * 3,
            "awakenings_count": 1 if phase in ("balanced", "recovery") else 2, "notes": marker, "source": "manual",
        })]
        timing = [("breakfast", 7), ("lunch", 12), ("dinner", 17)]
        if phase == "irregular":
            timing = [("lunch", 14), ("dinner", 21), ("snack", 18)]
        for (slot, hour), (name, grams, protein, fat, carb) in zip(timing, MENUS[phase], strict=True):
            c = carb + wobble * 3
            slots.append(("meal", slot, {
                "meal_type": slot, "name": name, "portion_g": grams + wobble * 8,
                "calories": 4 * (protein + c) + 9 * fat, "protein_g": protein, "fat_g": fat, "carbs_g": c,
                "meal_time": at(day, hour, 15 + (index % 4) * 5).isoformat(),
                "meal_category": "fast_food" if phase == "irregular" and slot != "snack" else "homemade",
                "notes": f"{marker}:{slot}", "source": "manual",
            }))
        snack = RECOVERY_SNACKS.get(index - 23) if include_recovery_snacks and phase == "recovery" else None
        if snack is not None:
            name, category, minute, grams, protein, fat, carb = snack
            slots.append(("meal", "snack", {
                "meal_type": "snack", "name": name, "portion_g": grams,
                "calories": 4 * (protein + carb) + 9 * fat, "protein_g": protein, "fat_g": fat, "carbs_g": carb,
                "meal_time": at(day, 15, minute).isoformat(), "meal_category": category,
                "notes": f"{marker}:snack", "source": "manual",
            }))
        for drinks, hour in enumerate((7, 10, 13, 16, 19), 1):
            slots.append(("hydration", str(drinks), {
                "amount_ml": water + (drinks % 3 - 1) * 25 + wobble * 10,
                "record_time": at(day, hour, 5 + index % 20).isoformat(), "source": "manual",
            }))
        start = at(day, 15 if phase != "irregular" else 18, 30)
        duration = movement + wobble * 3
        slots.append(("activity", "walk", {
            "activity_type": "walk", "start_time": start.isoformat(),
            "end_time": (start + timedelta(minutes=duration)).isoformat(),
            "duration_minutes": duration, "steps": steps + wobble * 310,
            "distance_km": round(duration * 0.079, 2), "calories_burned": duration * 4.5,
            "intensity": "low" if phase == "irregular" else "medium",
            "notes": marker, "source": "manual",
        }))
        if include_self_reports:
            mood, energy, stress = {
                "baseline": (7, 7, 4), "balanced": (8, 8, 3), "sleep_deficit": (6, 5, 6),
                "irregular": (6, 6, 5), "recovery": (7, 7, 4),
            }[phase]
            slots.append(("states", "evening", {
                "mood": mood + wobble // 2, "energy": energy + wobble // 2, "stress": stress - wobble // 2,
                "record_time": at(day, 19, 50).isoformat(), "notes": f"{marker}:self-report",
            }))
        result.append((day, phase, slots))
    return result


class Api:
    def __init__(self, base: str):
        self.base = base
        self.opener = build_opener(ProxyHandler({}), NoRedirect())
        self.token = None

    def request(self, path, *, json_body=None, login_form=None, key=None):
        headers = {"Accept": "application/json"}
        if self.token is not None:
            headers["Authorization"] = "Bearer " + self.token
        if key:
            headers["Idempotency-Key"] = key
        data = None
        if json_body is not None:
            data = json.dumps(json_body, ensure_ascii=False).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if login_form is not None:
            data = urlencode(login_form).encode("ascii")
            headers["Content-Type"] = "application/x-www-form-urlencoded"
        try:
            with self.opener.open(Request(self.base + path, data=data, headers=headers), timeout=30) as reply:
                return json.load(reply), reply.headers
        except HTTPError as exc:
            raise ApiFailure(f"{path.split('?')[0]} returned HTTP {exc.code}") from None
        except (URLError, TimeoutError, ValueError):
            raise ApiFailure(f"{path.split('?')[0]} unavailable or unexpected response") from None

    def login(self, password: str) -> None:
        health, _ = self.request("/healthz")
        if not isinstance(health, dict) or health.get("environment") != "dev" or health.get("database") != "ok":
            raise ApiFailure("Refused: missing healthy dev QA server marker.")
        tokens, _ = self.request("/auth/login", login_form={"username": EMAIL, "password": password})
        token = tokens.get("access_token") if isinstance(tokens, dict) else None
        if not isinstance(token, str) or not token or len(token) > 8192:
            raise ApiFailure("Refused: QA account login did not return an access token.")
        self.token = token

    def history(self, entity: str):
        offset = 0
        while True:
            path = "/states/" if entity == "states" else f"/{entity}/history"
            rows, headers = self.request(f"{path}?limit=500&offset={offset}")
            flag = headers.get("X-Has-More", "").lower()
            if not isinstance(rows, list) or flag not in {"true", "false"}:
                raise ApiFailure(f"Refused: {entity} history is not verifiably complete.")
            yield from rows
            if flag == "false":
                return
            if not rows or offset >= 25_000:
                raise ApiFailure(f"Refused: {entity} history pagination does not terminate.")
            offset += len(rows)


def owner_from_login_token(token: str) -> int:
    # Not local authentication: the allowlisted dev server already authenticated
    # the fixed email; this only checks API response ownership against token sub.
    import base64

    try:
        payload = token.split(".")[1]
        sub = json.loads(base64.urlsafe_b64decode(payload + "=" * (-len(payload) % 4)))["sub"]
        if not isinstance(sub, str) or not sub.isascii() or not sub.isdecimal() or int(sub) <= 0:
            raise ValueError
        return int(sub)
    except (ValueError, KeyError, IndexError, TypeError):
        raise ApiFailure("Refused: no valid QA owner reference in login response.") from None


def occupancy(api: Api, owner: int, names):
    result = defaultdict(list)
    for name in names:
        field, _ = PATHS[name]
        for row in api.history(name):
            if type(row.get("user_id")) is not int or row["user_id"] != owner:
                raise ApiFailure("Refused: history owner does not match the fixed QA account login.")
            result[name].append(row)
            utc(row[field])  # Validate the history before deciding that any slot is empty.
            if name == "sleep":
                utc(row["sleep_start"])
    return result


def occupied(history, day, entity, body):
    field, _ = PATHS[entity]
    for row in history[entity]:
        stamp = utc(row[field])
        if entity == "sleep":
            if stamp.date() == day or (utc(row["sleep_start"]) < utc(body["sleep_end"]) and stamp > utc(body["sleep_start"])):
                return True
        elif stamp.date() == day:
            if entity != "meal" or row.get("meal_type") == body["meal_type"] or stamp == utc(body[field]):
                return True
    return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--host", default=QA_HOST)
    parser.add_argument("--end", type=date.fromisoformat, default=datetime.now(timezone.utc).date() - timedelta(days=1))
    parser.add_argument("--no-self-reports", action="store_true", help="Skip synthetic mood/energy/stress entries.")
    parser.add_argument("--recovery-snacks", action="store_true", help="Include four optional recovery-week snacks.")
    parser.add_argument("--apply", action="store_true", help="Write missing entries to the allowlisted QA host only.")
    args = parser.parse_args()
    base = check_host(args.host, args.apply)
    if args.end >= datetime.now(timezone.utc).date():
        parser.error("--end must be a completed UTC date.")
    phases = defaultdict(list)
    counts = Counter()
    entries = plan(args.end, include_self_reports=not args.no_self_reports, include_recovery_snacks=args.recovery_snacks)
    for day, phase, slots in entries:
        phases[phase].append(day)
        counts.update(entity for entity, _, _ in slots)
    for phase, dates in phases.items():
        print(f"{phase}: {dates[0]} .. {dates[-1]} ({len(dates)} days)", flush=True)
    print("Planned:", dict(counts), flush=True)
    password = os.environ.get("HEALTHAPP_QA_PASSWORD")
    if not password:
        if args.apply:
            parser.error("Set HEALTHAPP_QA_PASSWORD for the fixed synthetic account.")
        print("Offline dry run; no requests or writes. Set HEALTHAPP_QA_PASSWORD to check occupied slots.")
        return
    api = Api(base)
    api.login(password)
    owner = owner_from_login_token(api.token)
    history = occupancy(api, owner, counts)
    ready = Counter()
    skipped = Counter()
    sent = Counter()
    try:
        # Insert all missing nights before any meal so timing enrichment can see
        # the next relevant bedtime, not only completed earlier nights.
        work = [(day, entity, slot, body) for day, _, slots in entries for entity, slot, body in slots]
        for day, entity, slot, body in sorted(work, key=lambda item: item[1] != "sleep"):
            if occupied(history, day, entity, body):
                skipped[entity] += 1
                continue
            ready[entity] += 1
            if args.apply:
                _, path = PATHS[entity]
                key = None if entity == "states" else f"qa-month-v1-{entity}-{day}-{slot}"
                reply, _ = api.request(path, json_body=body, key=key)
                if not isinstance(reply, dict) or reply.get("user_id") != owner:
                    raise ApiFailure("Write response owner mismatch; stopped without subsequent writes.")
                sent[entity] += 1
                # Protect same-slot state even without receipt support. A failed
                # request is never retried; next invocation rereads all history.
                if entity == "states":
                    history[entity].append(reply)
    finally:
        print("Skipped existing:", dict(skipped), "Eligible:", dict(ready), "Confirmed writes:", dict(sent))
    if args.apply:
        print("Complete. Weekly evidence: GET /analytics/overview?days=7 (no new saved analysis runs).")


if __name__ == "__main__":
    try:
        main()
    except (ApiFailure, ValueError, TypeError, KeyError) as error:
        # Never echo HTTP response bodies, credentials, JWTs or diary payloads.
        raise SystemExit(str(error) if isinstance(error, ApiFailure) else "Invalid QA configuration or history format; stopped.") from None
