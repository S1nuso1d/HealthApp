from math import isfinite

from app.schemas.meal_preferences import MealPreferencesSnapshot
from app.services.local_recipe_catalog import BY_ID, CATALOG, PHOTO_RECIPE_IDS
from app.services.meal_preference_match import INGREDIENT_TAGS, _key, known_ingredient_constraints_match


def _prefs(**changes):
    defaults = dict(diet_style="balanced", restrictions=[], allergies=[], excluded_foods=[], liked_cuisines=[],
                    disliked_cuisines=[], skill="advanced", equipment=[], meal_slots=["breakfast", "lunch"],
                    max_cooking_minutes=None,
                    priorities={key: 3 for key in ("speed", "variety", "simplicity", "taste", "budget")})
    return MealPreferencesSnapshot.model_validate(defaults | changes)


def test_catalog_is_diverse_and_all_ingredients_are_reviewed():
    assert 35 <= len(CATALOG) <= 45
    assert len(BY_ID) == len(CATALOG)
    assert len({recipe.title for recipe in CATALOG}) == len(CATALOG)
    assert len({recipe.cuisine for recipe in CATALOG}) >= 6
    for category in ("breakfast", "snack", "lunch", "dinner"):
        assert sum(category in recipe.meal_categories for recipe in CATALOG) >= 8
    for recipe in CATALOG:
        assert recipe.description and recipe.servings > 0 and recipe.cooking_minutes > 0
        assert recipe.steps and recipe.ingredients and recipe.equipment and recipe.skill
        assert all(isfinite(x.amount) and x.amount > 0 and x.unit for x in recipe.ingredients)
        assert all(_key(x.name) in INGREDIENT_TAGS for x in recipe.ingredients)
        assert sum(x.timer_seconds or 0 for x in recipe.steps) <= recipe.cooking_minutes * 60
        assert recipe.video_url is None
        assert recipe.image_key == (recipe.recipe_id if recipe.recipe_id in PHOTO_RECIPE_IDS else None)
    assert PHOTO_RECIPE_IDS == {"oatmeal-apple", "spinach-omelette", "rice-vegetables"}


def test_new_catalog_does_not_claim_certification_or_allergy_safety():
    for prefs in (
        _prefs(allergies=["рыба"]),
        _prefs(restrictions=["halal"]),
        _prefs(restrictions=["kosher"]),
        _prefs(excluded_foods=["непроверенная добавка"]),
    ):
        assert all(not known_ingredient_constraints_match(r, prefs) for r in CATALOG)


def test_new_exclusion_families_filter_related_ingredients():
    for id_, excluded in (
        ("chicken-quinoa", "Курица"), ("cod-potato", "Рыба"), ("turkey-cabbage", "Индейка"),
        ("kiwi-yogurt", "Молоко"), ("chickpea-tahini", "Кунжут"), ("tofu-broccoli", "Тофу"),
    ):
        assert not known_ingredient_constraints_match(BY_ID[id_], _prefs(excluded_foods=[excluded]))
    prefs = _prefs(excluded_foods=["Курица", "Тофу"], restrictions=["lactose_free"])
    assert known_ingredient_constraints_match(BY_ID["quinoa-parsley"], prefs)
