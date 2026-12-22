"""Opt-in, socketless contract test against the actual Receptoria ASGI application."""
import asyncio
from datetime import datetime, timedelta, timezone
import json
import os
from pathlib import Path
import re
import sys
from types import SimpleNamespace
from urllib.parse import parse_qs, urlsplit
from uuid import uuid4

from fastapi.testclient import TestClient
import httpx
import pytest

from app.core.config import settings
from app.services import receptoria_client as service
from tests.test_resource_isolation import make_user


TOKEN = "fixture-only-M04-peer-token-not-for-production-2026"
BASE = "/integrations/receptoria"
TELEGRAM_OWNER = 410001
PEER_ORIGIN = "http://127.0.0.1:18006"


@pytest.fixture
def receptoria_peer(tmp_path, monkeypatch):
    checkout = os.getenv("M04_QA_RECEPTORIA")
    if not checkout:
        pytest.skip("Set M04_QA_RECEPTORIA to an isolated Receptoria checkout")
    checkout = Path(checkout).resolve(strict=True)
    assert (checkout / "integration_m04.py").is_file()
    dependencies = os.getenv("M04_QA_RECEPTORIA_SITE_PACKAGES")
    if dependencies:
        monkeypatch.setattr(sys, "path", [*sys.path, str(Path(dependencies).resolve(strict=True))])
    monkeypatch.syspath_prepend(str(checkout))
    recipe_db = tmp_path / "recipe.sqlite3"
    for key, value in {
        "PYTHON_DOTENV_DISABLED": "1",
        "DB_PATH": str(recipe_db),
        "M04_DB_PATH": str(tmp_path / "link.sqlite3"),
        "API_ENV": "production",
        "API_DEV_AUTH": "0",
        "API_ORIGINS": "",
        "BOT_TOKEN": "410001:fake-bot-token-no-external-use",
        "M04_ENABLED": "1",
        "M04_SERVICE_TOKEN": TOKEN,
        "M04_HEALTHAPP_RECIPE_LINK": "0",
    }.items():
        monkeypatch.setenv(key, value)
    import db as peer_db
    from api.main import create_app
    from integration_m04 import ticket_digest
    assert Path(peer_db.__file__).resolve().parent == checkout
    monkeypatch.setattr(peer_db, "DB_PATH", str(recipe_db))

    raw_recipe = {
        "title": "Synthetic cookbook dish", "category": "fixture",
        "servings": 4,
        "ingredients": [
            {"name": "Flour", "amount": 200, "unit": "g"},
            {"name": "Seasoning", "amount": None, "unit": None},
        ],
        "steps": ["Mix the ingredients"],
    }

    async def seed():
        await peer_db.init()
        return str(await peer_db.save_recipe(TELEGRAM_OWNER, raw_recipe, "https://example.invalid/never-sent"))

    recipe_id = asyncio.run(seed())
    peer = create_app()
    seen = []
    real_client = httpx.Client
    with TestClient(peer, base_url=PEER_ORIGIN) as transport:
        def route(request):
            assert request.url.host == "127.0.0.1" and request.url.port == 18006
            assert request.headers.get("authorization") == f"Bearer {TOKEN}"
            wire = json.loads(request.content) if request.content else dict(request.url.params)
            if request.url.path == "/api/integration/v1/recipes":
                assert set(wire) == {"health_ref", "limit", "offset"}
                assert 1 <= int(wire["limit"]) <= 50 and int(wire["offset"]) >= 0
            else:
                assert set(wire) == {"health_ref"}
            ref = wire["health_ref"]
            assert re.fullmatch(r"[a-f0-9]{64}", ref)
            seen.append((request.method, request.url.path, ref))
            # No stub response: forward the original HTTP request to the actual peer ASGI router.
            return transport.send(request)

        monkeypatch.setattr(service, "httpx", SimpleNamespace(
            Client=lambda **kw: real_client(transport=httpx.MockTransport(route), **kw),
            HTTPError=httpx.HTTPError,
        ))
        for key, value in {
            "RECEPTORIA_ENABLED": True, "RECEPTORIA_IMPORT_ENABLED": True,
            "RECEPTORIA_BASE_URL": PEER_ORIGIN, "RECEPTORIA_SERVICE_TOKEN": TOKEN,
            "RECEPTORIA_BOT_USERNAME": "synthetic_receptoria_bot",
        }.items():
            monkeypatch.setattr(settings, key, value)

        def confirm(telegram_url, telegram_owner=TELEGRAM_OWNER):
            payload = parse_qs(urlsplit(telegram_url).query)["start"][0]
            assert payload.startswith("link_")
            # No fake link records: invoke actual one-time confirmation as the explicit owner.
            digest = ticket_digest(payload.removeprefix("link_"))
            return transport.portal.call(peer.state.m04.confirm, digest, telegram_owner)

        def author_nutrition(telegram_owner):
            return transport.portal.call(lambda: peer_db.set_recipe_nutrition(
                telegram_owner, int(recipe_id), (480, 0, 20, 60), basis="total", estimated=True,
            ))

        def edit_recipe():
            ingredients = [{"name": "Flour", "amount": 240, "unit": "g"}, raw_recipe["ingredients"][1]]
            return transport.portal.call(
                peer_db.update_recipe, TELEGRAM_OWNER, int(recipe_id), {**raw_recipe, "ingredients": ingredients},
            )

        yield recipe_id, seen, confirm, author_nutrition, edit_recipe


def test_actual_healthapp_to_receptoria_asgi(client, auth_headers, receptoria_peer):
    recipe_id, seen, confirm, _, _ = receptoria_peer
    owner = auth_headers
    other = make_user(client)
    path = f"{BASE}/recipes/{recipe_id}"
    assert client.get(path, headers=owner).status_code == 404

    start = client.post(BASE + "/link/start", headers=owner)
    assert start.status_code == 200
    assert client.get(BASE + "/status", headers=owner).json()["linked"] is False
    assert client.get(path, headers=owner).status_code == 404
    assert confirm(start.json()["telegram_url"]) == "linked"
    assert confirm(start.json()["telegram_url"]) == "invalid"
    assert client.get(BASE + "/status", headers=owner).json()["linked"] is True

    other_start = client.post(BASE + "/link/start", headers=other)
    assert other_start.status_code == 200
    assert client.get(path, headers=other).status_code == 404
    assert client.post(BASE + "/link/revoke", headers=other).json()["linked"] is False
    assert client.get(BASE + "/status", headers=owner).json()["linked"] is True

    recipe = client.get(path, headers=owner)
    assert recipe.status_code == 200, recipe.text
    data = recipe.json()
    assert set(data) == {"recipe_id", "version", "title", "servings", "ingredients", "steps",
                         "updated_at", "nutrition_per_serving", "video_url"}
    assert data["recipe_id"] == recipe_id and data["title"] == "Synthetic cookbook dish"
    assert data["steps"] == ["Mix the ingredients"] and data["nutrition_per_serving"] is None
    page = client.get(BASE + "/recipes", headers=owner, params={"limit": 1, "offset": 0})
    assert page.status_code == 200 and page.json()["total"] == 1
    assert page.json()["items"][0]["recipe_id"] == recipe_id
    assert client.get(BASE + "/recipes", headers=other).status_code == 404
    planned = {"week_start": "2026-12-21", "date": "2026-12-22", "slot": "lunch", "source": "receptoria",
               "recipe_id": recipe_id, "version": data["version"], "servings": 2}
    week = client.put("/meal-planning/week/entries", headers=owner, json=planned)
    assert week.status_code == 200, week.text
    assert week.json()["entries"][0]["recipe"]["ingredients"][0]["amount"] == 100
    shopping = {item["name"]: item for item in week.json()["grocery_list"]}
    assert shopping["Seasoning"]["complete"] is False and shopping["Seasoning"]["amount"] is None
    assert client.put("/meal-planning/week/entries", headers=other, json=planned).status_code == 404
    assert client.get("/meal-planning/week", headers=other, params={"week_start": planned["week_start"]}).json()["entries"] == []
    assert client.get("/meal/history", headers=owner).json() == []
    portion = {"version": data["version"], "servings": 2}
    response = client.post(path + "/preview", headers=owner, json=portion)
    assert response.status_code == 200
    assert [item["amount"] for item in response.json()["ingredients"]] == [100, None]
    assert response.json()["nutrition"] is None and response.json()["import_enabled"] is False
    calls_before_import = len(seen)
    import_response = client.post(path + "/import", headers={**owner, "Idempotency-Key": uuid4().hex}, json={
        **portion, "confirmed": True, "meal_type": "lunch",
        "meal_time": (datetime.now(timezone.utc) - timedelta(minutes=5)).isoformat(),
    })
    assert import_response.status_code == 422
    assert len(seen) == calls_before_import + 1
    assert seen[-1][:2] == ("GET", f"/api/integration/v1/recipes/{recipe_id}")
    assert client.get("/meal/history", headers=owner).json() == []
    assert client.get("/meal/history", headers=other).json() == []

    assert client.post(BASE + "/link/revoke", headers=owner).json()["linked"] is False
    assert client.get(BASE + "/recipes", headers=owner).status_code == 404
    assert client.put("/meal-planning/week/entries", headers=owner, json=planned).status_code == 404
    assert client.get("/meal-planning/week", headers=owner, params={"week_start": planned["week_start"]}).json() == week.json()
    assert client.get(path, headers=owner).status_code == 404
    assert client.get(path, headers=other).status_code == 404
    peer_starts = [ref for method, route, ref in seen if method == "POST" and route.endswith("/links/start")]
    assert len(peer_starts) == len(set(peer_starts)) == 2


def test_actual_peer_nutrition_import_snapshot_and_stale_preview(client, auth_headers, receptoria_peer):
    recipe_id, _, confirm, author_nutrition, edit_recipe = receptoria_peer
    owner = auth_headers
    other = make_user(client)
    path = f"{BASE}/recipes/{recipe_id}"
    for headers, telegram_user in ((owner, TELEGRAM_OWNER), (other, TELEGRAM_OWNER + 1)):
        start = client.post(BASE + "/link/start", headers=headers)
        assert start.status_code == 200
        assert confirm(start.json()["telegram_url"], telegram_user) == "linked"

    before = client.get(path, headers=owner)
    assert before.status_code == 200 and before.json()["nutrition_per_serving"] is None
    assert author_nutrition(TELEGRAM_OWNER + 1) is False
    assert client.get(path, headers=owner).json()["version"] == before.json()["version"]
    assert author_nutrition(TELEGRAM_OWNER) is True

    recipe = client.get(path, headers=owner)
    assert recipe.status_code == 200
    data = recipe.json()
    assert data["version"] != before.json()["version"]
    assert data["nutrition_per_serving"] == {
        "calories": 120, "protein_g": 0, "fat_g": 5, "carbs_g": 15,
        "source": "user_entered", "estimated": True,
    }
    assert client.get(path, headers=other).status_code == 404

    portion = {"version": data["version"], "servings": 2}
    preview = client.post(path + "/preview", headers=owner, json=portion)
    assert preview.status_code == 200 and preview.json()["import_enabled"] is True
    assert [item["amount"] for item in preview.json()["ingredients"]] == [100, None]
    nutrition = {"calories": 240, "protein_g": 0, "fat_g": 10, "carbs_g": 30}
    assert preview.json()["nutrition"] == {**nutrition, "source": "user_entered", "estimated": True}
    assert client.post(path + "/preview", headers=other, json=portion).status_code == 404

    body = {**portion, "confirmed": True, "meal_type": "lunch",
            "meal_time": (datetime.now(timezone.utc) - timedelta(minutes=5)).isoformat()}
    headers = {**owner, "Idempotency-Key": uuid4().hex}
    assert client.post(path + "/import", headers={**other, "Idempotency-Key": headers["Idempotency-Key"]},
                       json=body).status_code == 404
    assert client.post(path + "/import", headers=headers, json={**body, "confirmed": False}).status_code == 422
    created = client.post(path + "/import", headers=headers, json=body)
    repeated = client.post(path + "/import", headers=headers, json=body)
    assert created.status_code == repeated.status_code == 200, created.text
    assert created.json()["id"] == repeated.json()["id"]
    saved = client.get("/meal/history", headers=owner).json()
    assert len(saved) == 1
    assert {key: saved[0][key] for key in nutrition} == nutrition
    assert saved[0]["source"] == "receptoria"
    assert json.loads(saved[0]["notes"]) == {
        "recipe_id": recipe_id, "version": data["version"], "servings": 2,
        "nutrition_source": "user_entered", "estimated": True,
    }

    assert edit_recipe() is True
    edited = client.get(path, headers=owner)
    assert edited.status_code == 200
    assert edited.json()["version"] != data["version"]
    assert edited.json()["nutrition_per_serving"] is None
    assert edited.json()["ingredients"][0]["amount"] == 240
    assert client.post(path + "/preview", headers=owner, json=portion).status_code == 409
    assert client.post(path + "/import", headers={**owner, "Idempotency-Key": uuid4().hex},
                       json=body).status_code == 409
    assert client.get("/meal/history", headers=owner).json() == saved
    assert client.get("/meal/history", headers=other).json() == []
