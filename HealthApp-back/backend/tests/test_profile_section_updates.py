import pytest

from app.core.security import create_access_token
from app.models.profile import UserProfile


@pytest.mark.parametrize(
    "section",
    [
        {"first_name": "Pat", "last_name": "Sample"},
        {"target_sleep_hours": 7.5, "target_water_ml": 2750, "target_steps": 8500},
        {"is_vegetarian": True, "has_allergies": True, "allergies_text": "Peanuts"},
    ],
    ids=["name", "daily-targets", "diet"],
)
def test_independent_profile_sections_preserve_manual_macros_and_existing_goals(
    client, test_user, db_session, section,
):
    preserved = {
        "goal": "lose_weight", "activity_level": "medium",
        "target_daily_calories": 2173, "target_protein_g": 123.5,
        "target_fat_g": 71.5, "target_carbs_g": 242.0,
    }
    profile = UserProfile(
        user_id=test_user.id, age=32, sex="female", height_cm=172, weight_kg=72,
        onboarding_completed=True, first_name="Before", last_name="Example",
        target_sleep_hours=8, target_water_ml=2100, target_steps=10500,
        **preserved,
    )
    db_session.add(profile)
    db_session.commit()
    token = create_access_token({"sub": str(test_user.id)})
    headers = {"Authorization": f"Bearer {token}"}

    response = client.put("/profile/me", headers=headers, json=section)
    assert response.status_code == 200
    updated = response.json()
    assert {key: updated[key] for key in preserved} == preserved
    assert {key: updated[key] for key in section} == section

    read = client.get("/profile/me", headers=headers)
    assert read.status_code == 200
    expected = preserved | section
    assert {key: read.json()[key] for key in expected} == expected
