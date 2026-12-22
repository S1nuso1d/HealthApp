"""Conservative ingredient-only checks for the small curated catalog.

This never certifies allergen absence, traces, halal/kosher status, or brand composition.
Unknown exclusions and ingredients fail closed; manually authored recipes remain unverified.
"""

from unicodedata import normalize

from app.schemas.meal_planning import Recipe
from app.schemas.meal_preferences import MealPreferencesSnapshot


def _key(value: str) -> str:
    return " ".join(normalize("NFKC", value).casefold().replace("ё", "е").split())


# Explicit ingredient taxonomy for the original curated recipes only. No guesses for
# free-text or new recipes: if an ingredient is added, review it before matching.
INGREDIENT_TAGS = {
    "овсяные хлопья": {"овсянка"}, "вода": set(), "яблоко": {"яблоки"}, "корица": set(),
    "нут консервированный": {"нут"}, "огурец": set(), "томат": {"помидоры"},
    "оливковое масло": {"оливки"}, "лимонный сок": set(),
    "гречка": {"гречка"}, "шампиньоны": {"грибы"}, "репчатый лук": {"лук"},
    # The source of generic oil is not known (e.g. peanut, coconut or sesame).
    "растительное масло": {"арахис", "кунжут", "кокос"},
    "рис": {"рис"}, "морковь": {"морковь"}, "зеленый горошек": set(),
    "красная чечевица": {"чечевица"}, "томаты протертые": {"помидоры"},
    "картофель": {"картофель"}, "розмарин": set(),
    "йогурт натуральный": {"йогурт", "молоко", "dairy"}, "груша": set(),
    "куриное яйцо": {"яйца"}, "шпинат": {"шпинат"}, "авокадо": {"авокадо"}, "петрушка": set(),
    "лосось консервированный в собственном соку": {"лосось", "рыба"}, "листовой салат": set(),
    "кабачок": {"кабачок"}, "укроп": set(),
}
# The explicit questionnaire options can be checked against the taxonomy; arbitrary
# free-form names are accepted by the questionnaire but are not automatically endorsed.
KNOWN_EXCLUSIONS = frozenset(_key(term) for term in (
    "Лук", "Чеснок", "Грибы", "Рыба", "Яйца", "Творог", "Помидоры", "Баклажаны", "Свинина",
    "Морепродукты", "Овсянка", "Гречка", "Кинза", "Креветки", "Молоко", "Арахис",
    "Говядина", "Курица", "Индейка", "Тунец", "Лосось", "Сыр", "Йогурт", "Сметана",
    "Рис", "Перловка", "Булгур", "Макароны", "Фасоль", "Чечевица", "Нут", "Тофу",
    "Картофель", "Брокколи", "Морковь", "Кабачок", "Шпинат", "Свёкла", "Сельдерей",
    "Авокадо", "Бананы", "Яблоки", "Апельсины", "Клубника", "Миндаль", "Кунжут",
    "Мёд", "Оливки", "Горчица", "Шоколад", "Майонез", "Кокос",
))


def known_ingredient_constraints_match(recipe: Recipe, preferences: MealPreferencesSnapshot) -> bool:
    if preferences.allergies or set(preferences.restrictions) - {"lactose_free", "no_alcohol"}:
        return False
    if not preferences.excluded_foods and not preferences.restrictions:
        return True
    if recipe.source != "local":
        return False
    exclusions = {_key(term) for term in preferences.excluded_foods}
    if exclusions - KNOWN_EXCLUSIONS:
        return False
    tags: set[str] = set()
    for ingredient in recipe.ingredients:
        known = INGREDIENT_TAGS.get(_key(ingredient.name))
        if known is None:
            return False
        tags.update(known)
    if "lactose_free" in preferences.restrictions and "dairy" in tags:
        return False
    return not bool(tags & exclusions)
