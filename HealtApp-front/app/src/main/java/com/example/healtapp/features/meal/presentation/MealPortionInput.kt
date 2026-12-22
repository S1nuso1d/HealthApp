package com.example.healtapp.features.meal.presentation

import java.util.Locale

internal const val MIN_MEAL_PORTION_MULTIPLIER = 0.25f
internal const val MAX_MEAL_PORTION_MULTIPLIER = 4f

private val massServing = Regex(
    """[0-9]+(?:[.,][0-9]+)?\s*(?:g|kg|mg|gr|gram(?:s)?|kilogram(?:s)?|milligram(?:s)?|oz|ounce(?:s)?|lb|pound(?:s)?|г|гр|кг|грамм(?:а|ов)?|килограмм(?:а|ов)?)\.?""",
)

internal data class MealPortionInput(val gramsPerServing: Float?) {
    fun display(multiplier: Float): String = formatMealNumber(multiplier * (gramsPerServing ?: 1f))

    fun multiplier(input: String): Float? {
        val quantity = parseMealNumber(input) ?: return null
        val base = gramsPerServing ?: 1f
        return (quantity / base).takeIf { it.isFinite() && it in MIN_MEAL_PORTION_MULTIPLIER..MAX_MEAL_PORTION_MULTIPLIER }
    }
}

internal fun mealPortionInput(description: String, metricGrams: Float?): MealPortionInput {
    val label = description.replace('\u00A0', ' ').trim().lowercase(Locale.ROOT)
    val grams = metricGrams?.takeIf { it.isFinite() && it > 0f && massServing.matches(label) }
    return MealPortionInput(grams)
}
