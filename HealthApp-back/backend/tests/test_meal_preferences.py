import pytest
from app.core.security import create_access_token, get_password_hash
from app.models.user import User

PATH = "/profile/meal-preferences"


def headers(owner):
    return {"Authorization": f"Bearer {create_access_token({'sub': str(owner.id)})}"}


@pytest.fixture
def snapshot():
    return dict(
        diet_style="balanced", restrictions=["halal"], allergies=[" Sesame "],
        excluded_foods=["red onion"], liked_cuisines=["italian"], disliked_cuisines=["asian"],
        skill="basic", equipment=["stove"], meal_slots=["breakfast", "dinner"],
        max_cooking_minutes=None,
        priorities=dict(speed=1, variety=2, simplicity=3, taste=4, budget=5),
    )


def test_auth_isolation_and_full_replace(client, db_session, test_user, snapshot):
    assert client.get(PATH).status_code == 401
    assert client.put(PATH, json=snapshot).status_code == 401
    a = headers(test_user)
    b_user = User(email="owner-b@example.invalid", hashed_password="not-a-real-hash")
    db_session.add(b_user)
    db_session.commit()
    b = headers(b_user)
    absent = client.get(PATH, headers=a)
    assert absent.status_code == 200 and absent.json() is None
    created = client.put(PATH, headers=a, json=snapshot)
    expected = dict(snapshot, allergies=["Sesame"])
    assert created.status_code == 200 and created.json() == expected
    assert client.get(PATH, headers=b).json() is None
    assert client.put(PATH, headers=b, json=dict(snapshot, diet_style="vegan")).status_code == 200
    updated = dict(expected, restrictions=[], allergies=[], max_cooking_minutes=30)
    assert client.put(PATH, headers=a, json=updated).json() == updated
    assert client.get(PATH, headers=a).json() == updated
    assert client.get(PATH, headers=b).json()["diet_style"] == "vegan"


@pytest.mark.parametrize("change", [
    {"diet_style": "unsupported"}, {"restrictions": ["not_a_code"]},
    {"allergies": [" "]}, {"allergies": ["Sesame", " sesame "]},
    {"excluded_foods": ["a" * 65]}, {"excluded_foods": [str(i) for i in range(21)]},
    {"disliked_cuisines": ["Italian"]}, {"equipment": ["no_equipment", "stove"]},
    {"meal_slots": ["dinner"]}, {"meal_slots": ["dinner", "dinner"]},
    {"max_cooking_minutes": 20}, {"max_cooking_minutes": "15"},
    {"priorities": dict(speed=0, variety=2, simplicity=3, taste=4, budget=5)},
    {"priorities": dict(speed=True, variety=2, simplicity=3, taste=4, budget=5)},
    {"user_id": 42},
])
def test_invalid_snapshot_does_not_replace_existing(client, test_user, snapshot, change):
    auth = headers(test_user)
    assert client.put(PATH, headers=auth, json=snapshot).status_code == 200
    previous = client.get(PATH, headers=auth).json()
    assert client.put(PATH, headers=auth, json=dict(snapshot, **change)).status_code == 422
    assert client.get(PATH, headers=auth).json() == previous


def test_delete_account_removes_snapshot_without_relying_on_sqlite_fk(client, db_session, test_user, snapshot):
    from app.models.meal_preferences import MealPreferences
    uid = test_user.id
    password = "test-only-confirmation"
    test_user.hashed_password = get_password_hash(password)
    db_session.commit()
    auth = headers(test_user)
    assert client.put(PATH, headers=auth, json=snapshot).status_code == 200
    assert db_session.get(MealPreferences, uid) is not None
    assert client.post("/auth/delete-account", headers=auth, json={"password": password}).status_code == 200
    db_session.expire_all()
    assert db_session.get(MealPreferences, uid) is None
    assert client.get(PATH, headers=auth).status_code == 401

def test_omitted_optional_cooking_time_is_returned_as_null(client, test_user, snapshot):
    del snapshot["max_cooking_minutes"]
    response = client.put(PATH, headers=headers(test_user), json=snapshot)
    assert response.status_code == 200 and response.json()["max_cooking_minutes"] is None
