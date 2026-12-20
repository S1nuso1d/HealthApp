"""Общий каталог продуктов: чужие правки не должны портить данные остальных пользователей."""

import io
import uuid

import pytest

from app.schemas.food_catalog import FoodCatalogUpsertBody, _trusted_image_url
from tests.test_resource_isolation import make_user


@pytest.fixture
def two_users(client):
    return make_user(client), make_user(client)


def _valid_ean13(body12: str) -> str:
    total = sum(int(c) * (3 if i % 2 else 1) for i, c in enumerate(body12))
    return body12 + str((10 - total % 10) % 10)


def _png() -> bytes:
    from PIL import Image

    buf = io.BytesIO()
    Image.new("RGB", (40, 40), "white").save(buf, format="PNG")
    return buf.getvalue()


def test_only_open_food_facts_image_links_are_kept():
    assert _trusted_image_url("https://images.openfoodfacts.org/images/products/1.jpg")
    assert _trusted_image_url("https://evil.example.com/pixel.gif") is None
    assert _trusted_image_url("http://images.openfoodfacts.org/x.jpg") is None  # не https
    assert _trusted_image_url("https://openfoodfacts.org.evil.com/x.jpg") is None  # подмена хоста
    assert FoodCatalogUpsertBody(name="x", off_image_url="https://evil.example.com/p.gif").off_image_url is None


def test_stranger_cannot_overwrite_existing_values_but_can_fill_gaps(client, two_users):
    owner, stranger = two_users
    code = _valid_ean13("460" + uuid.uuid4().int.__str__()[:9])
    created = client.post(
        "/meal/foods/catalog",
        data={"barcode": code, "name": "Мой кефир", "calories_100g": "40.0"},
        headers=owner,
    )
    assert created.status_code == 200, created.text
    item_id = created.json()["id"]

    client.post(
        "/meal/foods/catalog",
        data={"barcode": code, "name": "ВЗЛОМ", "calories_100g": "999.0"},
        headers=stranger,
    )
    client.put(f"/meal/foods/catalog/{item_id}", json={"name": "ВЗЛОМ", "calories_100g": 999.0}, headers=stranger)
    card = client.get(f"/meal/foods/catalog/{item_id}", headers=owner).json()
    assert card["name"] == "Мой кефир" and card["calories_100g"] == 40.0

    # дополнить пустое поле можно
    client.put(f"/meal/foods/catalog/{item_id}", json={"protein_g_100g": 3.0}, headers=stranger)
    assert client.get(f"/meal/foods/catalog/{item_id}", headers=owner).json()["protein_g_100g"] == 3.0

    # а владелец может исправить своё
    client.put(f"/meal/foods/catalog/{item_id}", json={"calories_100g": 42.0}, headers=owner)
    assert client.get(f"/meal/foods/catalog/{item_id}", headers=owner).json()["calories_100g"] == 42.0


def test_stranger_cannot_replace_an_existing_photo(client, two_users):
    owner, stranger = two_users
    code = _valid_ean13("460" + uuid.uuid4().int.__str__()[:9])
    item_id = client.post(
        "/meal/foods/catalog",
        data={"barcode": code, "name": "Хлеб"},
        headers=owner,
    ).json()["id"]
    files = {"file": ("a.png", _png(), "image/png")}
    assert client.post(f"/meal/foods/catalog/{item_id}/image", files=files, headers=owner).status_code == 200
    again = {"file": ("b.png", _png(), "image/png")}
    assert client.post(f"/meal/foods/catalog/{item_id}/image", files=again, headers=stranger).status_code == 403
