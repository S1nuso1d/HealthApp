package com.example.healtapp.features.mealplanning

internal fun validShoppingIndexes(selected: List<Int>, count: Int): List<Int> =
    selected.distinct().filter { it in 0 until count }.sorted()

internal const val MaxShoppingAmount = 20_000_000.0
internal const val MaxShoppingNameLength = 200
internal const val MaxShoppingUnitLength = 40

internal fun parseShoppingAmount(raw: String): Double? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    if (!value.matches(Regex("[0-9]+([.,][0-9]+)?"))) return Double.NaN
    return value.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..MaxShoppingAmount } ?: Double.NaN
}
