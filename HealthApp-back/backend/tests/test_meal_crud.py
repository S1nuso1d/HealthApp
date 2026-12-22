def test_meal_put_delete(client, auth_headers):
    create = client.post(
        "/meal/",
        json={
            "meal_type": "breakfast",
            "name": "Тестовый завтрак",
            "calories": 400.0,
            "meal_time": "2026-05-14T08:30:00",
            "source": "manual",
        },
        headers=auth_headers,
    )
    assert create.status_code == 200, create.text
    meal_id = create.json()["id"]

    upd = client.put(
        f"/meal/{meal_id}",
        json={
            "meal_type": "breakfast",
            "name": "Обновлённо",
            "calories": 350.0,
            "meal_time": "2026-05-14T08:30:00",
            "source": "manual",
        },
        headers=auth_headers,
    )
    assert upd.status_code == 200, upd.text
    assert upd.json()["name"] == "Обновлённо"

    delete = client.delete(f"/meal/{meal_id}", headers=auth_headers)
    assert delete.status_code == 200, delete.text

    hist = client.get("/meal/history", headers=auth_headers)
    assert hist.status_code == 200
    ids = [m["id"] for m in hist.json()]
    assert meal_id not in ids


def test_catalog_update_preserves_meal_portion_snapshot(client, auth_headers):
    card = client.post("/meal/foods/catalog", data={
        "name": "Snapshot product", "calories_100g": 100, "protein_g_100g": 10,
        "fat_g_100g": 8, "carbs_g_100g": 6,
    }, headers=auth_headers)
    assert card.status_code == 200
    card_path = f"/meal/foods/catalog/{card.json()['id']}"
    original = {
        "meal_type": "lunch", "name": card.json()["name"], "meal_time": "2026-05-14T12:30:00",
        "source": card.json()["source"], "portion_g": 150, "calories": 150,
        "protein_g": 15, "fat_g": 12, "carbs_g": 9,
    }
    meal = client.post("/meal/", json=original, headers=auth_headers)
    assert meal.status_code == 200
    meal_path = f"/meal/{meal.json()['id']}"
    assert client.put(card_path, json={"calories_100g": 200}, headers=auth_headers).status_code == 200
    assert client.get(card_path, headers=auth_headers).json()["calories_100g"] == 200
    history = client.get("/meal/history", headers=auth_headers).json()
    snapshot = next(row for row in history if row["id"] == meal.json()["id"])
    assert {key: snapshot[key] for key in ("portion_g", "calories", "protein_g", "fat_g", "carbs_g", "source")} == {
        key: original[key] for key in ("portion_g", "calories", "protein_g", "fat_g", "carbs_g", "source")
    }
    edit = client.put(meal_path, json={**original, "portion_g": 75, "calories": 75,
                                      "protein_g": 7.5, "fat_g": 6, "carbs_g": 4.5}, headers=auth_headers)
    assert edit.status_code == 200
    assert edit.json()["portion_g"] == 75
    assert edit.json()["source"] == original["source"]
    assert client.delete(meal_path, headers=auth_headers).status_code == 200
    assert not any(row["id"] == meal.json()["id"] for row in client.get("/meal/history", headers=auth_headers).json())
    assert client.get(card_path, headers=auth_headers).json()["calories_100g"] == 200
