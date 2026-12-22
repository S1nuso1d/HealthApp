"""Remaining nutrition HTTP routes; synthetic data and mocked providers only."""
from datetime import datetime, timedelta

import pytest

from app.api import integrations, nutrition_label
from app.core.config import settings
from app.models.integration_credential import IntegrationCredential
from app.models.meal import MealRecord
from app.models.user import User
from app.services import food_image_storage
from tests.test_resource_isolation import PNG_BYTES, make_user


def test_today_returns_latest_owned_entry_and_never_others(client, auth_headers, db_session):
    other = make_user(client)
    now = datetime.now().replace(microsecond=0)
    # Seed two deterministic times before this request within the current local day.
    start = now.replace(hour=0, minute=0, second=0)
    owners = db_session.query(User).order_by(User.id).all()
    db_session.add_all([
        MealRecord(user_id=owners[0].id, meal_type="breakfast", name="first", meal_time=start),
        MealRecord(user_id=owners[0].id, meal_type="lunch", name="latest", meal_time=start + timedelta(seconds=1)),
    ])
    db_session.commit()
    assert client.get("/meal/today").status_code == 401
    assert client.get("/meal/today", headers=auth_headers).json()["name"] == "latest"
    assert client.get("/meal/today", headers=other).json() is None


def test_copy_day_keeps_values_rejects_bad_date_and_protects_owner(client, auth_headers):
    other = make_user(client)
    body = {"source_date": "2026-03-01", "target_date": "2026-03-02"}
    created = client.post("/meal/", json={
        "meal_type": "lunch", "name": "Copy fixture", "calories": 0, "portion_g": 1.25, "meal_time": "2026-03-01T10:00:00",
    }, headers=auth_headers)
    assert created.status_code == 200
    assert client.post("/meal/copy-day", json=body).status_code == 401
    assert client.post("/meal/copy-day", json={"source_date": "bad-date"}, headers=auth_headers).status_code == 422
    assert client.post("/meal/copy-day", json=body, headers=other).json()["copied"] == 0
    assert client.post("/meal/copy-day", json=body, headers=auth_headers).json() == {"copied": 1, "target_date": "2026-03-02"}
    copied = next(row for row in client.get("/meal/history", headers=auth_headers).json() if row["source"] == "copy_day")
    assert copied["name"] == "Copy fixture" and copied["calories"] == 0 and copied["portion_g"] == 1.25
    assert copied["meal_time"].startswith("2026-03-02T10:00:00")


def test_food_mine_and_shared_catalog_image_read(client, auth_headers, tmp_path, monkeypatch):
    other = make_user(client)
    monkeypatch.setattr(food_image_storage, "food_images_dir", lambda: tmp_path)
    assert client.get("/meal/foods/mine").status_code == 401
    created = client.post("/meal/foods/catalog", data={"name": "Image fixture"}, headers=auth_headers)
    assert created.status_code == 200
    item_id = created.json()["id"]
    assert [row["id"] for row in client.get("/meal/foods/mine", headers=auth_headers).json()["items"]] == [item_id]
    assert client.get("/meal/foods/mine", headers=other).json()["items"] == []
    path = f"/meal/foods/catalog/{item_id}/image"
    assert client.get(path).status_code == 401
    assert client.get(path, headers=auth_headers).status_code == 404
    uploaded = client.post(path, files={"file": ("safe.png", PNG_BYTES, "image/png")}, headers=auth_headers)
    assert uploaded.status_code == 200
    for headers in (auth_headers, other):  # Shared catalogue images, not personal diary attachments.
        response = client.get(path, headers=headers)
        assert response.status_code == 200 and response.headers["content-type"] == "image/png"
        assert response.content == PNG_BYTES


_LABEL = "Nutrition per 100 g\nEnergy 250 kcal\nProtein 12.5 g\nFat 0 g\nCarbohydrate 30 g"


def test_label_parse_preserves_zero_and_validates_body(client, auth_headers):
    path = "/meal/label/parse"
    assert client.post(path, json={"text": _LABEL}).status_code == 401
    assert client.post(path, json={"text": ""}, headers=auth_headers).status_code == 422
    assert client.post(path, json={"text": "x" * 20001}, headers=auth_headers).status_code == 422
    result = client.post(path, json={"text": _LABEL}, headers=auth_headers)
    assert result.status_code == 200
    assert result.json()["protein_g_100g"] == 12.5 and result.json()["fat_g_100g"] == 0


def test_label_ocr_http_without_native_tesseract(client, auth_headers, monkeypatch):
    path = "/meal/label/ocr"
    upload = {"file": ("image.png", PNG_BYTES, "image/png")}
    assert client.post(path, files=upload).status_code == 401
    assert client.post(path, headers=auth_headers).status_code == 422
    assert client.post(path, files={"file": ("invalid.txt", b"no image", "text/plain")}, headers=auth_headers).status_code == 400
    monkeypatch.setattr(nutrition_label, "extract_text", lambda data: _LABEL if data == PNG_BYTES else "")
    parsed = client.post(path, files=upload, headers=auth_headers)
    assert parsed.status_code == 200 and parsed.json()["parsed"]["fat_g_100g"] == 0

    def unavailable(_data):
        raise nutrition_label.LabelOcrUnavailable("synthetic")

    monkeypatch.setattr(nutrition_label, "extract_text", unavailable)
    assert client.post(path, files=upload, headers=auth_headers).status_code == 503


def test_fatsecret_link_replaces_only_own_row_and_never_echoes_credentials(client, auth_headers, db_session):
    other = make_user(client)
    path = "/integrations/fatsecret/link"
    body = {"access_token": "fixture-token", "access_secret": "fixture-secret"}
    assert client.post(path, json=body).status_code == 401
    assert client.delete(path).status_code == 401
    incomplete = client.post(path, json={"access_secret": "fixture-must-not-echo"}, headers=auth_headers)
    assert incomplete.status_code == 422 and "fixture-must-not-echo" not in incomplete.text
    for invalid in ({"access_token": " "}, {"access_secret": " "}):
        rejected = client.post(path, json={**body, **invalid}, headers=auth_headers)
        assert rejected.status_code == 422 and "fixture-" not in rejected.text
    assert client.post(path, json={}, headers=auth_headers).status_code == 422
    for headers in (auth_headers, other):
        linked = client.post(path, json=body, headers=headers)
        assert linked.status_code == 200 and "fixture-" not in linked.text
    assert client.post(path, json={**body, "access_token": " fixture-replaced "}, headers=auth_headers).status_code == 200
    assert {row.access_token for row in db_session.query(IntegrationCredential)} == {"fixture-token", " fixture-replaced "}
    assert client.delete(path, headers=auth_headers).status_code == 200
    assert [row.access_token for row in db_session.query(IntegrationCredential)] == ["fixture-token"]


@pytest.mark.parametrize(("suffix", "field", "adapter", "value"), [
    ("foods/search", "q", "foods_search", "milk"),
    ("foods/barcode", "barcode", "food_get_by_barcode", "4006381333931"),
    ("food", "food_id", "food_get_by_id", "123"),
])
def test_fatsecret_data_routes_auth_invalid_disabled_and_provider_error(client, auth_headers, monkeypatch, suffix, field, adapter, value):
    path = f"/integrations/fatsecret/{suffix}"
    calls = []

    def fixture(key, token, arg):
        calls.append(arg)
        return {"fixture": "provider result"}

    monkeypatch.setattr(integrations, adapter, fixture)
    monkeypatch.setattr(settings, "FATSECRET_CONSUMER_KEY", "")
    monkeypatch.setattr(settings, "FATSECRET_CONSUMER_SECRET", "")
    assert client.get(path, params={field: value}).status_code == 401
    assert client.get(path, params={field: value}, headers=auth_headers).status_code == 503
    assert calls == []
    monkeypatch.setattr(settings, "FATSECRET_CONSUMER_KEY", "synthetic-client")
    monkeypatch.setattr(settings, "FATSECRET_CONSUMER_SECRET", "synthetic-secret")
    assert client.get(path, headers=auth_headers).status_code == 422
    invalid_value = "4006381333932" if field == "barcode" else " "
    assert client.get(path, params={field: invalid_value}, headers=auth_headers).status_code == 400
    assert calls == []
    good = client.get(path, params={field: value}, headers=auth_headers)
    assert good.status_code == 200 and good.json() == {"raw": {"fixture": "provider result"}}
    assert calls == [value]

    def offline(*_args):
        raise RuntimeError("controlled provider outage secret-sentinel-fs")

    monkeypatch.setattr(integrations, adapter, offline)
    unavailable = client.get(path, params={field: value}, headers=auth_headers)
    assert unavailable.status_code == 502
    assert "secret-sentinel-fs" not in unavailable.text
