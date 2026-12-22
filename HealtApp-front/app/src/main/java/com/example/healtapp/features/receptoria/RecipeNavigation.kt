package com.example.healtapp.features.receptoria

import java.net.URI

private val recipeIdPattern = Regex("[A-Za-z0-9_-]{1,128}")
internal fun validRecipeId(value: String): Boolean = recipeIdPattern.matches(value)

internal fun receptoriaRecipeFromUrl(value: String?): String? {
    val uri = runCatching { URI(value ?: return null) }.getOrNull() ?: return null
    if (uri.scheme != "https" || uri.host != "health-app.ru" || uri.rawUserInfo != null ||
        uri.port !in listOf(-1, 443) || uri.rawQuery != null || uri.rawFragment != null) return null
    val path = uri.rawPath ?: return null
    if (!path.startsWith("/recipes/")) return null
    return path.removePrefix("/recipes/").takeIf(::validRecipeId)
}

internal fun parseRecipeServings(value: String): Double? =
    value.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it <= 20 }
