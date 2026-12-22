from datetime import datetime, timezone

from app.core.security import create_access_token
from app.models.meal import MealRecord
from app.models.user import User
from app.schemas.receptoria import RecipeView

WEEK = "/meal-planning/week"
ENTRIES = WEEK + "/entries"
START = "2026-03-09"


def headers(owner):
    return {"Authorization": "Bearer " + create_access_token({"sub": str(owner.id)})}


def test_manual_plan_is_owner_scoped_single_slot_immutable_and_not_diary(client, db_session, test_user):
    h = headers(test_user)
    outsider = User(email="planner-other@example.test", hashed_password="fixture-only")
    db_session.add(outsider)
    db_session.commit()
    assert client.get("/meal-planning/recipes").status_code == 401
    recipes = client.get("/meal-planning/recipes", headers=h).json()["items"]
    assert len(recipes) >= 8 and len({item["recipe_id"] for item in recipes}) == len(recipes)
    item = recipes[0]
    day = {"week_start": START, "date": START, "slot": "breakfast"}
    selection = {**day, "recipe_id": item["recipe_id"], "servings": item["servings"] * 2, "source": "local", "version": item["version"]}
    first = client.put(ENTRIES, headers=h, json=selection)
    assert first.status_code == 200
    snapshot = first.json()["entries"][0]["recipe"]
    assert snapshot["version"] == item["version"]
    assert snapshot["ingredients"][0]["amount"] == item["ingredients"][0]["amount"] * 2
    assert snapshot["servings"] == item["servings"] * 2
    assert client.put(ENTRIES, headers=h, json=selection).json() == first.json()
    assert client.get(WEEK, headers=h, params={"week_start": START}).json() == first.json()
    assert client.get(WEEK, headers=headers(outsider), params={"week_start": START}).json()["entries"] == []
    assert client.delete(ENTRIES, headers=headers(outsider), params=day).json()["entries"] == []
    assert db_session.query(MealRecord).count() == 0
    assert client.delete(ENTRIES, headers=h, params=day).json()["entries"] == []


def test_invalid_dates_portions_and_recipe_fail_without_writes(client, test_user):
    h = headers(test_user)
    item = client.get("/meal-planning/recipes", headers=h).json()["items"][0]
    selection = dict(week_start=START, date=START, slot="snack_1", source="local",
                     recipe_id=item["recipe_id"], servings=1, version=item["version"])
    for changes in ({"week_start": "2026-03-10"}, {"date": "2026-03-16"}, {"slot": "snack"},
                    {"servings": 0}, {"servings": 21}, {"servings": True}):
        assert client.put(ENTRIES, headers=h, json=selection | changes).status_code == 422
    assert client.put(ENTRIES, headers=h, json=selection | {"recipe_id": "missing"}).status_code == 404
    assert client.put(ENTRIES, headers=h, json={k: v for k, v in selection.items() if k != "version"}).status_code == 422
    assert client.get(WEEK, headers=h, params={"week_start": START}).json()["entries"] == []


def test_linked_peer_uses_owner_only_and_unknown_totals_stay_unknown(client, test_user, monkeypatch):
    from app.api import receptoria

    def peer(db, owner_id, recipe_id):
        assert (owner_id, recipe_id) == (test_user.id, "41")
        return RecipeView(recipe_id="41", version="confirmed-version", title="Fixture soup", servings=2,
                          updated_at=datetime.now(timezone.utc), ingredients=[
                              {"name": "Rice", "unit": "g", "amount": 100},
                              {"name": " rice ", "unit": "G", "amount": None},
                              {"name": "rice", "unit": "kg", "amount": 1},
                              {"name": "salt", "unit": None, "amount": 1},
                          ], steps=["Cook"])
    monkeypatch.setattr(receptoria, "_recipe", peer)
    body = dict(week_start=START, date=START, slot="lunch", source="receptoria", recipe_id="41", servings=4, version="confirmed-version")
    response = client.put(ENTRIES, headers=headers(test_user), json=body)
    assert response.status_code == 200
    snapshot = response.json()["entries"][0]["recipe"]
    assert snapshot["ingredients"][0]["amount"] == 200 and snapshot["ingredients"][1]["amount"] is None
    assert snapshot["meal_categories"] == [] and snapshot["description"] is None and snapshot["image_key"] is None
    grocery = {row["unit"]: row for row in response.json()["grocery_list"]}
    assert grocery["g"]["amount"] is None and not grocery["g"]["complete"]
    assert grocery["kg"]["amount"] == 2 and grocery["kg"]["complete"]
    assert grocery[None]["amount"] is None and not grocery[None]["complete"]
    stale = client.put(ENTRIES, headers=headers(test_user), json=body | {"version": "outdated", "servings": 6})
    assert stale.status_code == 409
    assert client.get(WEEK, headers=headers(test_user), params={"week_start": START}).json() == response.json()

def test_catalog_is_manual_for_unknown_or_legacy_allergy_and_never_deleted(client, db_session, test_user):
    from app.models.meal_preferences import MealPreferences
    from app.models.profile import UserProfile

    h = headers(test_user)
    path = "/meal-planning/recipes"
    before = client.get(path, headers=h).json()["items"]
    assert before and all(recipe["matches_preferences"] is None for recipe in before)
    prefs = MealPreferences(user_id=test_user.id, snapshot={
        "diet_style": "vegan", "restrictions": [], "allergies": [], "excluded_foods": [], "liked_cuisines": [],
        "disliked_cuisines": [], "skill": "beginner", "equipment": ["no_equipment"], "meal_slots": ["breakfast", "lunch"],
        "max_cooking_minutes": 15, "priorities": {field: 3 for field in ("speed", "variety", "simplicity", "taste", "budget")},
    })
    profile = UserProfile(user_id=test_user.id, has_allergies=True)
    db_session.add(prefs)
    db_session.commit()
    matched = client.get(path, headers=h).json()["items"]
    assert {r["recipe_id"] for r in matched if r["matches_preferences"]} == {"cucumber-chickpea", "avocado-cucumber", "orange-apple-salad", "beet-apple-salad"}
    db_session.add(profile)
    db_session.commit()
    restricted = client.get(path, headers=h).json()["items"]
    assert len(before) == len(restricted)
    assert all(r["matches_preferences"] is False for r in restricted)

def test_recipe_categories_are_explicit_and_server_filter_is_real(client, test_user):
    h = headers(test_user)
    path = "/meal-planning/recipes"
    all_cards = client.get(path, headers=h).json()["items"]
    assert all(card["description"] and card["meal_categories"] for card in all_cards)
    expected_photos = {"oatmeal-apple", "spinach-omelette", "rice-vegetables"}
    assert {card["recipe_id"] for card in all_cards if card["image_key"] is not None} == expected_photos
    assert all(card["image_key"] == card["recipe_id"] for card in all_cards if card["image_key"] is not None)
    assert all(card["video_url"] is None for card in all_cards)
    for category in ("breakfast", "lunch", "dinner", "snack"):
        rows = client.get(path, headers=h, params={"category": category}).json()["items"]
        assert rows and len(rows) < len(all_cards)
        assert all(category in recipe["meal_categories"] for recipe in rows)
    assert client.get(path, headers=h, params={"category": "guess"}).status_code == 422


def test_new_slots_stop_at_day_fourteen_but_existing_future_slot_can_be_managed(client, test_user, monkeypatch):
    from app.api import meal_planning

    clock = datetime(2026, 3, 9, tzinfo=timezone.utc)
    monkeypatch.setattr(meal_planning, "_planning_today", lambda: clock.date(), raising=False)
    h = headers(test_user)
    item = client.get("/meal-planning/recipes", headers=h).json()["items"][0]
    pick = dict(week_start="2026-03-23", date="2026-03-23", slot="breakfast", source="local",
                recipe_id=item["recipe_id"], servings=1, version=item["version"])
    assert client.put(ENTRIES, headers=h, json=pick).status_code == 200
    assert client.put(ENTRIES, headers=h, json=pick | {"date": "2026-03-24"}).status_code == 422
    clock = datetime(2026, 3, 8, tzinfo=timezone.utc)
    assert client.put(ENTRIES, headers=h, json=pick | {"servings": 2}).status_code == 200
    result = client.get(WEEK, headers=h, params={"week_start": pick["week_start"]}).json()
    assert result["entries"][0]["recipe"]["servings"] == 2
    assert result["entries"][0]["recipe"]["description"] == item["description"]
    assert result["entries"][0]["recipe"]["meal_categories"] == item["meal_categories"]
    assert client.delete(ENTRIES, headers=h, params={key: pick[key] for key in ("week_start", "date", "slot")}).json()["entries"] == []
