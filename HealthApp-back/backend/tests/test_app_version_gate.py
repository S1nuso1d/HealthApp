from app.core.config import settings


def test_old_app_gets_426_but_meta_stays_open(client, monkeypatch):
    monkeypatch.setattr(settings, "APP_MIN_VERSION_CODE", 5)

    old = client.get("/profile/me", headers={"X-App-Version-Code": "3"})
    assert old.status_code == 426
    assert old.json()["code"] == "app_update_required"
    assert old.json()["min_version_code"] == 5

    assert client.get("/meta/app-config", headers={"X-App-Version-Code": "3"}).status_code == 200


def test_current_app_and_requests_without_header_pass(client, monkeypatch):
    monkeypatch.setattr(settings, "APP_MIN_VERSION_CODE", 5)
    # Ворота пропустили: дальше обычный 401 без токена, а не 426
    assert client.get("/profile/me", headers={"X-App-Version-Code": "7"}).status_code == 401
    assert client.get("/profile/me").status_code == 401


def test_gate_is_off_by_default(client):
    assert client.get("/profile/me", headers={"X-App-Version-Code": "1"}).status_code == 401
