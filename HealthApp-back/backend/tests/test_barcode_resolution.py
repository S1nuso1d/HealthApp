from app.services import food_catalog_service as svc


def _valid_ru_code() -> str:
    body = "460700155103"
    total = sum(int(c) * (3 if i % 2 else 1) for i, c in enumerate(body))
    return body + str((10 - total % 10) % 10)


def test_invalid_checksum_is_not_looked_up(client, auth_headers, monkeypatch):
    async def must_not_run(_code):
        raise AssertionError("внешний источник не должен вызываться для кода с ошибкой")

    monkeypatch.setattr(svc.openfoodfacts_client, "fetch_product_by_barcode", must_not_run)
    resp = client.get("/meal/foods/barcode/4607001551035", headers=auth_headers)
    assert resp.status_code == 404


def test_fatsecret_is_used_when_open_food_facts_has_nothing(client, auth_headers, monkeypatch):
    async def no_off(_code):
        return None

    async def fake_fatsecret(ean):
        return {
            "barcode": ean, "name": "Кефир 2,5%", "brand": "Тест", "calories_100g": 50.0,
            "protein_g_100g": 3.0, "fat_g_100g": 2.5, "carbs_g_100g": 4.0,
            "off_image_url": None, "source": "fatsecret", "is_complete": True,
        }

    monkeypatch.setattr(svc.openfoodfacts_client, "fetch_product_by_barcode", no_off)
    monkeypatch.setattr(svc, "_fatsecret_lookup", fake_fatsecret)
    resp = client.get(f"/meal/foods/barcode/{_valid_ru_code()}", headers=auth_headers)
    assert resp.status_code == 200, resp.text
    assert resp.json()["name"] == "Кефир 2,5%" and resp.json()["source"] == "fatsecret"
