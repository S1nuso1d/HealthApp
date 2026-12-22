package com.example.healtapp.features.meal

private val gramsInputPattern = Regex("""(?:\d+(?:[.,]\d+)?|[.,]\d+)""")

internal fun parseDishPortionGrams(input: String): Float? {
    val value = input.trim()
    if (!gramsInputPattern.matches(value)) return null
    return value.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it > 0f }
}
