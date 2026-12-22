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
    assert Path(peer_db.DB_PATH).resolve() == recipe_db.resolve()

    async def seed():
        await peer_db.init()
        return str(await peer_db.save_recipe(TELEGRAM_OWNER, {
            "title": "Synthetic cookbook dish", "category": "fixture",
            "servings": 4,
            "ingredients": [
                {"name": "Flour", "amount": 200, "unit": "g"},
                {"name": "Seasoning", "amount": None, "unit": None},
            ],
            "steps": ["Mix the ingredients"],
        }, "https://example.invalid/never-sent"))

    recipe_id = asyncio.run(seed())
    peer = create_app()
    seen = []
    real_client = httpx.Client
    with TestClient(peer, base_url=PEER_ORIGIN) as transport:
        def route(request):
            assert request.url.host == "127.0.0.1" and request.url.port == 18006
            assert request.headers.get("authorization") == f"Bearer {TOKEN}"
            wire = json.loads(request.content) if request.content else dict(request.url.params)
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

        def confirm(telegram_url):
            payload = parse_qs(urlsplit(telegram_url).query)["start"][0]
            assert payload.startswith("link_")
            # No fake link records: invoke actual one-time confirmation as the explicit owner.
            digest = ticket_digest(payload.removeprefix("link_"))
            return transport.portal.call(peer.state.m04.confirm, digest, TELEGRAM_OWNER)

        yield recipe_id, seen, confirm


def test_actual_healthapp_to_receptoria_asgi(client, auth_headers, receptoria_peer):
    recipe_id, seen, confirm = receptoria_peer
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
                         "updated_at", "nutrition_per_serving"}
    assert data["recipe_id"] == recipe_id and data["title"] == "Synthetic cookbook dish"
    assert data["steps"] == ["Mix the ingredients"] and data["nutrition_per_serving"] is None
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
    assert client.get(path, headers=owner).status_code == 404
    assert client.get(path, headers=other).status_code == 404
    peer_starts = [ref for method, route, ref in seen if method == "POST" and route.endswith("/links/start")]
    assert len(peer_starts) == len(set(peer_starts)) == 2
