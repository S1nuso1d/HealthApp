package com.example.healtapp.features.meal.presentation

import java.util.Locale

internal fun foodSearchCacheKey(query: String, remote: Boolean): String =
    "${if (remote) "remote" else "local"}:${query.trim().lowercase(Locale.ROOT)}"

internal fun cacheFoodSearchResult(count: Int, status: String?): Boolean =
    count > 0 && status !in setOf("unavailable", "rate_limited")


internal fun shouldRunLocalSearch(query: String, lastExplicitSearch: String?): Boolean =
    query != lastExplicitSearch

internal fun resolveSelectedFood(id: Int?, source: String, barcode: String?): Boolean =
    id == null && source == "openfoodfacts" && !barcode.isNullOrBlank()
internal fun recordExplicitFoodQuery(query: String, recent: List<String>): List<String> {
    val term = query.trim()
    if (term.length < 2) return recent
    return (listOf(term) + recent).distinctBy { foodSearchCacheKey(it, remote = true) }.take(6)
}
