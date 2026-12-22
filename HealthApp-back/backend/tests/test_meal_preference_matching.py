from app.api.meal_planning import _matches
from app.schemas.meal_preferences import MealPreferencesSnapshot
from app.services.local_recipe_catalog import BY_ID


def preferences(**updates):
    values = dict(diet_style="balanced", restrictions=[], allergies=[], excluded_foods=[], liked_cuisines=[],
                  disliked_cuisines=[], skill="advanced", equipment=["stove", "oven"], meal_slots=["breakfast", "lunch", "dinner"],
                  max_cooking_minutes=None, priorities={key: 3 for key in ("speed", "variety", "simplicity", "taste", "budget")})
    return MealPreferencesSnapshot.model_validate(values | updates)


def test_known_exclusions_filter_actual_ingredients_and_preserve_unrelated_matches():
    prefs = preferences(excluded_foods=["Грибы", "Лук", "ПОМИДОРЫ"])
    assert _matches(BY_ID["buckwheat-mushrooms"], prefs) is False
    assert _matches(BY_ID["tomato-lentils"], prefs) is False
    assert _matches(BY_ID["cucumber-chickpea"], prefs) is False
    assert _matches(BY_ID["oatmeal-apple"], prefs) is True


def test_lactose_and_no_alcohol_checked_only_by_explicit_ingredients():
    prefs = preferences(restrictions=["lactose_free", "no_alcohol"])
    assert _matches(BY_ID["yogurt-pear"], prefs) is False
    assert _matches(BY_ID["oatmeal-apple"], prefs) is True


def test_unverified_allergies_certification_or_unknown_exclusions_never_endorse():
    for prefs in (preferences(allergies=["Молоко"]), preferences(restrictions=["halal"]),
                  preferences(restrictions=["kosher"]), preferences(excluded_foods=["custom complex product"])):
        assert _matches(BY_ID["oatmeal-apple"], prefs) is False


def test_catalog_cuisine_choices_include_new_ui_categories_without_misclassifying():
    sample = BY_ID["oatmeal-apple"].model_copy(update={"cuisine": "italian"})
    assert _matches(sample, preferences(liked_cuisines=["italian"])) is True
    assert _matches(sample, preferences(liked_cuisines=["Итальянская"])) is True
    assert _matches(sample, preferences(disliked_cuisines=["asian"])) is True
    assert _matches(sample, preferences(disliked_cuisines=["italian"])) is False
