package com.example.healtapp.features.meal.presentation

import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import java.util.Locale

internal val mealDietOptions = linkedMapOf(
    "balanced" to "Без специальной диеты",
    "low_carb" to "Низкоуглеводное",
    "keto" to "Кето",
    "mediterranean" to "Средиземноморское",
    "paleo" to "Палео",
    "vegetarian" to "Вегетарианское",
    "vegan" to "Веганское",
)
internal val mealRestrictionOptions = linkedMapOf(
    "halal" to "Халяль", "kosher" to "Кошерное", "no_alcohol" to "Без алкоголя",
    "lactose_free" to "Без лактозы",
)
internal val mealCuisineOptions = linkedMapOf(
    "russian" to "Русская", "italian" to "Итальянская", "asian" to "Азиатская",
    "caucasian" to "Кавказская", "mexican" to "Мексиканская", "middle_eastern" to "Ближневосточная",
    "indian" to "Индийская", "japanese" to "Японская", "european" to "Европейская",
    "mediterranean" to "Средиземноморская",
)
internal val mealSkillOptions = linkedMapOf(
    "beginner" to "Новичок", "basic" to "Базовый", "intermediate" to "Средний",
    "advanced" to "Продвинутый",
)
internal val mealEquipmentOptions = linkedMapOf(
    "stove" to "Плита", "oven" to "Духовка", "microwave" to "Микроволновка",
    "air_fryer" to "Аэрогриль", "multicooker" to "Мультиварка",
    "blender" to "Блендер", "grill" to "Гриль", "no_equipment" to "Без техники",
)
internal val mealSlotOptions = linkedMapOf(
    "breakfast" to "Завтрак", "snack_1" to "Первый перекус", "lunch" to "Обед",
    "snack_2" to "Второй перекус", "dinner" to "Ужин",
)
internal val mealPriorityOptions = linkedMapOf(
    "speed" to "Быстро", "variety" to "Разнообразно", "simplicity" to "Просто",
    "taste" to "Вкусно", "budget" to "Бюджетно",
)
internal val mealDurationOptions = listOf(15, 30, 60, null)

internal const val MEAL_QUESTIONNAIRE_STEPS = 10
internal const val MIN_PLANNED_MEAL_SLOTS = 2
internal const val MEAL_FREE_CHOICES_LIMIT = 20
internal const val MEAL_FREE_CHOICE_LENGTH = 64

internal fun toggleMealChoice(items: List<String>, choice: String): List<String> =
    if (choice in items) items - choice else items + choice

internal fun MealPreferencesDto.toggleMealEquipment(code: String): MealPreferencesDto {
    if (code !in mealEquipmentOptions) return this
    val current = if (code == "no_equipment") {
        if (code in equipment) emptyList() else listOf(code)
    } else {
        toggleMealChoice(equipment - "no_equipment", code)
    }
    return copy(equipment = current)
}

internal fun MealPreferencesDto.toggleCuisine(code: String, liked: Boolean): MealPreferencesDto =
    if (liked) copy(liked_cuisines = toggleMealChoice(liked_cuisines, code), disliked_cuisines = disliked_cuisines - code)
    else copy(disliked_cuisines = toggleMealChoice(disliked_cuisines, code), liked_cuisines = liked_cuisines - code)

internal fun canAddMealLiteral(items: List<String>, value: String): Boolean {
    val term = value.trim()
    return items.size < MEAL_FREE_CHOICES_LIMIT && term.length in 1..MEAL_FREE_CHOICE_LENGTH &&
        term.none(Char::isISOControl) && items.none { it.equals(term, ignoreCase = true) }
}

internal fun addMealLiteral(items: List<String>, value: String): List<String> =
    if (canAddMealLiteral(items, value)) items + value.trim() else items

internal fun MealPreferencesDto.mealPreferencesValid(): Boolean =
    diet_style in mealDietOptions && skill in mealSkillOptions &&
        meal_slots.size >= MIN_PLANNED_MEAL_SLOTS && meal_slots.all { it in mealSlotOptions } &&
        meal_slots.distinct().size == meal_slots.size &&
        max_cooking_minutes in mealDurationOptions &&
        priorities.keys == mealPriorityOptions.keys && priorities.values.all { it in 1..5 } &&
        ("no_equipment" !in equipment || equipment.size == 1) &&
        liked_cuisines.map { it.lowercase(Locale.ROOT) }
            .none { liked -> disliked_cuisines.any { it.equals(liked, ignoreCase = true) } }

/** GET /ai/meal_plan predates the questionnaire. Do not promise it honors saved choices. */
internal fun MealPreferencesDto.canUseLegacyMealPlan(): Boolean =
    this == MealPreferencesDto()

internal fun MealPreferencesDto.normalizedMealSlots(): MealPreferencesDto =
    copy(meal_slots = mealSlotOptions.keys.filter { it in meal_slots })

internal val mealSkillDescriptions = mapOf(
    "beginner" to "Соберу бутерброд", "basic" to "Готовлю простое",
    "intermediate" to "Пробую новое", "advanced" to "Приготовлю что угодно",
)

internal val mealDietHelp = mapOf(
    "balanced" to "Без дополнительных правил по стилю. Ваши ограничения и исключения задаются отдельно.",
    "low_carb" to "Меньше продуктов с высоким содержанием углеводов. Это не то же самое, что кето.",
    "keto" to "Стиль питания с очень низкой долей углеводов и большей долей жиров.",
    "mediterranean" to "Акцент на овощах, бобовых, цельных злаках, оливковом масле и рыбе.",
    "paleo" to "Акцент на мясе, рыбе, яйцах, овощах, фруктах и орехах. Обычно без зерновых, бобовых и молочных продуктов.",
    "vegetarian" to "Без мяса и рыбы. Яйца и молочные продукты могут входить в рацион.",
    "vegan" to "Без продуктов животного происхождения, включая яйца и молочные продукты.",
)

internal val mealRestrictionDescriptions = mapOf(
    "halal" to "Учитывать требования халяль.",
    "kosher" to "Учитывать правила кашрута.",
    "no_alcohol" to "Исключать алкоголь из состава блюд.",
    "lactose_free" to "Учитывать ограничение на продукты с лактозой.",
)

internal fun mealSuggestionMatches(term: String, search: String): Boolean {
    fun normalize(text: String) = text.trim().lowercase(Locale.ROOT).replace('ё', 'е')
    return normalize(term).contains(normalize(search))
}

internal fun mealLiteralOptions(suggestions: List<String>, selected: List<String>, search: String): List<String> =
    (suggestions.map { suggestion -> selected.firstOrNull { it.equals(suggestion, ignoreCase = true) } ?: suggestion } + selected)
        .distinctBy { it.lowercase(Locale.ROOT) }
        .filter { mealSuggestionMatches(it, search) }
