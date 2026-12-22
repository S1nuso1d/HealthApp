package com.example.healtapp.features.meal.presentation

import java.math.BigDecimal

private val mealDecimalPattern = Regex("""(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)""")

internal fun parseMealNumber(input: String): Float? {
    val value = input.trim()
    if (!mealDecimalPattern.matches(value)) return null
    return value.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f }
}

internal fun isValidOptionalMealNumber(input: String): Boolean =
    input.isBlank() || parseMealNumber(input) != null

internal fun formatMealNumber(value: Float?): String = when {
    value == null -> ""
    !value.isFinite() -> value.toString()
    else -> BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
}
