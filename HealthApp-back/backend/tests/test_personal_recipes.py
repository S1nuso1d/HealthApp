from app.models.user import User
from test_meal_planning import ENTRIES, START, headers

PATH = "/meal-planning/recipes"
RECIPE = dict(title=" Demo soup ", description="A test recipe", servings=2, meal_categories=["lunch"],
              ingredients=[dict(name="Carrot", amount=100, unit="g")],
              steps=[dict(text="Slice and cook", timer_seconds=300)])


def test_personal_recipe_creation_listing_planning_and_owner_isolation(client, db_session, test_user):
    owner = headers(test_user)
    outsider = User(email="personal-other@example.test", hashed_password="fixture-only")
    db_session.add(outsider)
    db_session.commit()
    assert client.post(PATH, json=RECIPE).status_code == 401
    created = client.post(PATH, json=RECIPE, headers=owner)
    assert created.status_code == 201
    recipe = created.json()
    assert recipe["title"] == "Demo soup"
    assert recipe["source"] == "personal" and recipe["matches_preferences"] is None
    assert recipe["steps"][0]["timer_seconds"] == 300
    assert recipe in client.get(PATH, headers=owner, params={"category": "lunch"}).json()["items"]
    assert recipe not in client.get(PATH, headers=owner, params={"category": "dinner"}).json()["items"]
    assert recipe not in client.get(PATH, headers=headers(outsider)).json()["items"]
    selection = dict(week_start=START, date=START, slot="lunch", source="personal",
                     recipe_id=recipe["recipe_id"], servings=3, version=recipe["version"])
    assert client.put(ENTRIES, headers=headers(outsider), json=selection).status_code == 404
    assert client.put(ENTRIES, headers=owner, json=selection | {"version": "outdated"}).status_code == 409
    planned = client.put(ENTRIES, headers=owner, json=selection)
    assert planned.status_code == 200
    snapshot = planned.json()["entries"][0]["recipe"]
    assert snapshot["ingredients"][0]["amount"] == 150
    assert snapshot["source"] == "personal"
    assert planned.json()["grocery_list"][0]["amount"] == 150


def test_personal_recipe_rejects_empty_or_invalid_nested_values(client, test_user):
    owner = headers(test_user)
    for changes in ({"title": "  "}, {"servings": True}, {"servings": "2"}, {"servings": 21},
                    {"meal_categories": []}, {"meal_categories": ["lunch", "lunch"]},
                    {"ingredients": []}, {"ingredients": [{"name": "a", "amount": 0, "unit": "g"}]},
                    {"ingredients": [{"name": "a", "amount": 1, "unit": " "}]},
                    {"steps": [{"text": " "}]},
                    {"steps": [{"text": "cook", "timer_seconds": True}]},
                    {"matches_preferences": True}):
        assert client.post(PATH, headers=owner, json=RECIPE | changes).status_code == 422
    assert all(item["source"] != "personal" for item in client.get(PATH, headers=owner).json()["items"])


def test_personal_recipe_without_steps_is_erased_on_account_deletion(client, db_session, test_user):
    from app.core.security import get_password_hash
    from app.models.personal_recipe import PersonalRecipe

    uid = test_user.id
    password = "test-only-confirmation"
    test_user.hashed_password = get_password_hash(password)
    db_session.commit()
    auth = headers(test_user)
    body = {key: value for key, value in RECIPE.items() if key != "steps"}
    response = client.post(PATH, headers=auth, json=body)
    assert response.status_code == 201 and response.json()["steps"] == []
    key = (uid, response.json()["recipe_id"])
    assert db_session.get(PersonalRecipe, key) is not None
    assert client.post("/auth/delete-account", headers=auth, json={"password": password}).status_code == 200
    db_session.expire_all()
    assert db_session.get(PersonalRecipe, key) is None
