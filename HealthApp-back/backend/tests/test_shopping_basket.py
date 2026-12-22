from datetime import date

from app.core.security import create_access_token, get_password_hash
from app.models.meal_plan_entry import MealPlanEntry
from app.models.user import User

PATH = "/meal-planning/basket"
DAY = date(2026, 12, 21)


def headers(user):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(user.id)})}"}


def plan(db, user, version="v1"):
    key = (user.id, DAY, "dinner")
    row = db.get(MealPlanEntry, key) or MealPlanEntry(user_id=user.id, date=DAY, slot="dinner")
    row.recipe_snapshot = {
        "recipe_id": "sample", "version": version, "title": "Sample", "servings": 2,
        "ingredients": [{"name": "Flour", "amount": 125.5, "unit": "g"}, {"name": "Salt"},
                        {"name": "Water", "amount": 0, "unit": "ml"}],
        "steps": [], "source": "local",
    }
    db.add(row)
    db.commit()


def test_plan_snapshot_actual_quantities_retries_and_ownership(client, db_session, test_user):
    plan(db_session, test_user)
    b = User(email="basket-b@example.invalid", hashed_password="not-a-real-hash")
    db_session.add(b)
    db_session.commit()
    a_auth, b_auth = headers(test_user), headers(b)
    body = {"date": DAY.isoformat(), "slot": "dinner", "ingredient_indexes": [0, 1],
            "recipe_id": "sample", "recipe_version": "v1"}
    assert client.get(PATH).status_code == 401
    assert client.post(PATH + "/from-plan", headers=b_auth, json=body).status_code == 404
    assert client.post(PATH + "/from-plan", headers=a_auth,
                       json=dict(body, ingredient_indexes=[0, 15])).status_code == 422
    assert client.get(PATH, headers=a_auth).json() == {"items": []}
    first = client.post(PATH + "/from-plan", headers=a_auth, json=body)
    assert first.status_code == 200
    items = first.json()["items"]
    assert [(x["name"], x["amount"], x["unit"], x["source"]) for x in items] == [
        ("Flour", 125.5, "g", "plan"), ("Salt", None, None, "plan")]
    assert client.post(PATH + "/from-plan", headers=a_auth, json=body).json() == first.json()
    assert client.get(PATH, headers=b_auth).json() == {"items": []}
    assert client.delete(f"{PATH}/items/{items[0]['id']}", headers=b_auth).status_code == 404
    assert client.put(f"{PATH}/items/{items[0]['id']}", headers=b_auth, json={"name": "Other"}).status_code == 404
    everything = client.post(PATH + "/from-plan", headers=a_auth, json=dict(body, ingredient_indexes=None))
    assert everything.status_code == 200
    assert [(x["name"], x["amount"]) for x in everything.json()["items"]] == [
        ("Flour", 125.5), ("Salt", None), ("Water", 0)]
    plan(db_session, test_user, "v2")
    assert client.post(PATH + "/from-plan", headers=a_auth, json=body).status_code == 409
    assert client.get(PATH, headers=a_auth).json() == everything.json()
    assert client.post(PATH + "/from-plan", headers=a_auth, json=dict(
        body, recipe_version="v2", servings=3,
    )).status_code == 409
    flour = items[0]
    edited = client.put(
        f"{PATH}/items/{flour['id']}", headers=a_auth, json={"name": "Whole wheat flour", "amount": 200, "unit": "g"},
    ).json()
    assert edited["items"][0]["source"] == "plan"
    assert edited["items"][0]["name"] == "Whole wheat flour"


def test_manual_basket_validation_edit_and_account_deletion(client, db_session, test_user):
    from app.models.shopping_basket import ShoppingBasketItem

    uid = test_user.id
    auth = headers(test_user)
    for payload in [{"name": " "}, {"name": "Milk", "amount": -1},
                    {"name": "Milk", "amount": "2"}, {"name": "Milk", "source": "plan"}]:
        assert client.post(PATH + "/items", headers=auth, json=payload).status_code == 422
    response = client.post(PATH + "/items", headers=auth, json={"name": "  Milk  "})
    assert response.status_code == 200
    item = response.json()["items"][0]
    assert item == {"id": item["id"], "name": "Milk", "amount": None, "unit": None, "source": "manual"}
    update = client.put(f"{PATH}/items/{item['id']}", headers=auth, json={"name": "Tea", "amount": 2, "unit": "pkg"})
    assert update.status_code == 200 and update.json()["items"][0]["amount"] == 2
    assert client.delete(f"{PATH}/items/{item['id']}", headers=auth).json() == {"items": []}
    assert client.post(PATH + "/items", headers=auth, json={"name": "Test"}).status_code == 200
    password = "basket-test-password"
    test_user.hashed_password = get_password_hash(password)
    db_session.commit()
    assert db_session.query(ShoppingBasketItem).filter_by(user_id=uid).count() == 1
    assert client.post("/auth/delete-account", headers=auth, json={"password": password}).status_code == 200
    assert db_session.query(ShoppingBasketItem).filter_by(user_id=uid).count() == 0
