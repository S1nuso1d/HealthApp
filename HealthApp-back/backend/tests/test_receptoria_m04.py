"""HealthApp M04 contract tests; synthetic provider via strict HTTP transport."""
from datetime import datetime, timedelta, timezone
import json
import uuid
import httpx
import pytest

from app.core.config import settings
from app.services import receptoria_client as service
from tests.test_resource_isolation import make_user

BASE = "/integrations/receptoria"
RECIPE = {
    "recipe_id": "r123", "version": "version-1", "title": "Synthetic recipe",
    "servings": 4, "ingredients": [{"name": "Flour", "amount": 200, "unit": "g"},
                                  {"name": "Spice", "amount": None, "unit": None}],
    "steps": ["Mix"], "updated_at": "2026-01-01T10:00:00Z",
    "nutrition_per_serving": {"calories": 100, "protein_g": 0, "fat_g": None,
                              "carbs_g": 12, "source": "synthetic", "estimated": True},
    "owner_id": "never return this",
}

@pytest.fixture
def peer(monkeypatch):
    for key, value in {
        "RECEPTORIA_ENABLED": True, "RECEPTORIA_IMPORT_ENABLED": True,
        "RECEPTORIA_BASE_URL": "http://127.0.0.1:18006",
        "RECEPTORIA_SERVICE_TOKEN": "s" * 40,
        "RECEPTORIA_BOT_USERNAME": "synthetic_recipe_bot",
    }.items():
        monkeypatch.setattr(settings, key, value)
    linked = set()
    seen = []
    pending = []
    recipe = dict(RECIPE)
    real_client = httpx.Client
    def handler(req):
        assert req.headers["Authorization"] == "Bearer " + "s" * 40
        path = req.url.path.removeprefix("/api/integration/v1")
        payload = json.loads(req.content) if req.content else dict(req.url.params)
        assert set(payload) == ({"health_ref", "limit", "offset"} if path == "/recipes" else {"health_ref"})
        ref = payload["health_ref"]
        assert len(ref) == 64
        seen.append((path, ref))
        if path == "/links/start":
            pending.append(ref)
            return httpx.Response(200, json={"ticket": "a" * 43, "expires_at": "2026-12-22T11:00:00Z"})
        if path == "/links/status":
            return httpx.Response(200, json={"linked": ref in linked})
        if path == "/links/revoke":
            linked.discard(ref)
            return httpx.Response(200, json={"linked": False})
        if path == "/recipes" and ref in linked:
            return httpx.Response(200, json={
                "items": [{"recipe_id": "r123", "title": "Synthetic recipe", "servings": 4,
                           "time_minutes": None, "owner_id": "never return this"}],
                "total": 1, "limit": int(payload["limit"]), "offset": int(payload["offset"]),
            })
        if path == "/recipes/r123" and ref in linked:
            return httpx.Response(200, json=recipe)
        return httpx.Response(404, json={"secret": "never echo this"})
    monkeypatch.setattr(service.httpx, "Client", lambda **kwargs: real_client(transport=httpx.MockTransport(handler), **kwargs))
    return linked, seen, pending, recipe

def link(client, headers, peer):
    linked, seen, pending, recipe = peer
    result = client.post(BASE+"/link/start", headers=headers)
    assert result.status_code == 200 and result.json()["telegram_url"].startswith("https://t.me/")
    assert client.get(BASE+"/status", headers=headers).json()["linked"] is False
    linked.add(pending[-1])  # simulated explicit Telegram-side confirmation
    assert client.get(BASE+"/status", headers=headers).json()["linked"] is True

def test_disabled_and_anonymous(client, auth_headers, monkeypatch):
    monkeypatch.setattr(settings, "RECEPTORIA_ENABLED", False)
    assert client.get(BASE+"/status", headers=auth_headers).json() == {
        "enabled": False, "linked": False, "import_enabled": False}
    assert client.get(BASE+"/status").status_code == 401
    assert client.post(BASE+"/link/start", headers=auth_headers).status_code == 503
    assert client.get(BASE+"/recipes/r123", headers=auth_headers).status_code == 503

def test_owner_read_revoke_and_no_health_payload(client, auth_headers, peer):
    other = make_user(client)
    assert client.get(BASE+"/recipes/r123", headers=auth_headers).status_code == 404
    link(client, auth_headers, peer)
    assert client.get(BASE+"/status", headers=other).json()["linked"] is False
    assert client.get(BASE+"/recipes/r123", headers=other).status_code == 404
    r = client.get(BASE+"/recipes/r123", headers=auth_headers)
    assert r.status_code == 200 and "owner_id" not in r.json()
    assert r.json()["ingredients"][1]["amount"] is None
    assert client.post(BASE+"/link/revoke", headers=auth_headers).json()["linked"] is False
    assert client.get(BASE+"/recipes/r123", headers=auth_headers).status_code == 404

def test_preview_import_receipt_and_snapshot(client, auth_headers, peer):
    link(client, auth_headers, peer)
    peer[3]["nutrition_per_serving"] = {**RECIPE["nutrition_per_serving"], "fat_g": 1.5}
    path = BASE+"/recipes/r123"
    p = client.post(path+"/preview", headers=auth_headers, json={"version":"version-1","servings":2})
    assert p.status_code == 200
    data = p.json()
    assert data["ingredients"][0]["amount"] == 100
    assert data["ingredients"][1]["amount"] is None
    assert data["nutrition"]["calories"] == 200 and data["nutrition"]["protein_g"] == 0
    assert data["nutrition"]["fat_g"] == 3 and data["nutrition"]["estimated"]
    body = {"version":"version-1","servings":2,"meal_type":"lunch","confirmed":True,
            "meal_time": (datetime.now(timezone.utc)-timedelta(minutes=1)).isoformat()}
    assert client.post(path+"/import",headers=auth_headers,json={**body,"confirmed":False}).status_code==422
    assert client.post(path+"/import",headers=auth_headers,json=body).status_code==422
    hdr={**auth_headers,"Idempotency-Key":uuid.uuid4().hex}
    a=client.post(path+"/import",headers=hdr,json=body)
    b=client.post(path+"/import",headers=hdr,json=body)
    assert a.status_code == b.status_code == 200, a.text
    assert a.json()["id"] == b.json()["id"] and a.json()["fat_g"] == 3
    assert a.json()["source"]=="receptoria"
    peer[3]["version"]="version-2"
    assert client.post(path+"/preview",headers=auth_headers,json={"version":"version-1","servings":2}).status_code==409
    history=client.get("/meal/history",headers=auth_headers).json()
    assert len(history)==1 and history[0]["calories"]==200
    assert json.loads(history[0]["notes"])["version"]=="version-1"

def test_unknown_nutrition_is_not_zero_and_import_feature_gate(client, auth_headers, peer, monkeypatch):
    link(client, auth_headers, peer)
    peer[3]["nutrition_per_serving"]=None
    path = BASE+"/recipes/r123"
    p=client.post(path+"/preview",headers=auth_headers,json={"version":"version-1","servings":1})
    assert p.json()["nutrition"] is None and p.json()["import_enabled"] is False
    hdr={**auth_headers,"Idempotency-Key":uuid.uuid4().hex}
    body={"version":"version-1","servings":1,"meal_type":"snack","confirmed":True,
          "meal_time":(datetime.now(timezone.utc)-timedelta(minutes=1)).isoformat()}
    monkeypatch.setattr(settings,"RECEPTORIA_IMPORT_ENABLED",False)
    assert client.post(path+"/import",headers=hdr,json=body).status_code==503
    monkeypatch.setattr(settings,"RECEPTORIA_IMPORT_ENABLED",True)
    p=client.post(path+"/import",headers=hdr,json=body)
    assert p.status_code==422
    assert client.get("/meal/history",headers=auth_headers).json()==[]

def test_reference_not_reused_after_erasure_even_if_peer_unreachable(db_session, peer, monkeypatch, tmp_path):
    from app.models.user import User
    from app.services.account_deletion import delete_user_and_related_data
    from fastapi import HTTPException

    monkeypatch.setattr(settings, "AVATAR_DIR_PATH", tmp_path)
    u=User(email="synthetic-old@example.com", hashed_password="not-real")
    db_session.add(u); db_session.commit()
    uid=u.id
    old_ref=service.account_ref(db_session, uid, create=True)
    assert service.account_ref(db_session, uid)==old_ref
    peer[0].add(old_ref)
    monkeypatch.setattr(service, "revoke", lambda ref: (_ for _ in ()).throw(HTTPException(503)))
    delete_user_and_related_data(db_session, uid)
    new=User(email="synthetic-new@example.com", hashed_password="not-real")
    db_session.add(new); db_session.commit()
    assert new.id==uid  # SQLite recycled the highest numeric ID
    assert service.account_ref(db_session,new.id) is None
    ref=service.account_ref(db_session,new.id,create=True)
    assert ref!=old_ref and not service.status(ref)

def test_linked_list_is_paginated_and_owner_scoped(client, auth_headers, peer):
    path = BASE + "/recipes"
    other = make_user(client)
    assert client.get(path).status_code == 401
    assert client.get(path, headers=auth_headers).status_code == 404
    link(client, auth_headers, peer)
    assert client.get(path, headers=other).status_code == 404
    assert client.get(path + "?limit=51", headers=auth_headers).status_code == 422
    assert client.get(path + "?owner_id=17", headers=auth_headers).status_code == 422
    response = client.get(path + "?limit=1&offset=0", headers=auth_headers)
    assert response.status_code == 200 and response.headers["cache-control"] == "no-store"
    assert response.json() == {"items": [{"recipe_id": "r123", "title": "Synthetic recipe", "servings": 4,
                                          "time_minutes": None}], "total": 1, "limit": 1, "offset": 0}
    assert client.post(BASE + "/link/revoke", headers=auth_headers).status_code == 200
    assert client.get(path, headers=auth_headers).status_code == 404


def test_video_only_passes_canonical_links_from_peer(client, auth_headers, peer):
    link(client, auth_headers, peer)
    path = BASE + "/recipes/r123"
    assert client.get(path, headers=auth_headers).json()["video_url"] is None
    peer[3]["video_url"] = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    assert client.get(path, headers=auth_headers).json()["video_url"] == peer[3]["video_url"]
    peer[3]["video_url"] = "https://www.youtube.com.example.invalid/watch?v=dQw4w9WgXcQ"
    assert client.get(path, headers=auth_headers).status_code == 503
