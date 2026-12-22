package com.example.healtapp.features.mealplanning

import java.time.LocalDate

internal fun canScheduleMeal(day: LocalDate, today: LocalDate): Boolean =
    day >= today && day <= today.plusDays(14)

internal fun defaultPlanningDay(start: LocalDate, today: LocalDate): LocalDate =
    if (today >= start && today <= start.plusDays(6)) today else start

internal fun recipeMatchesSlot(categories: List<String>, slot: String?): Boolean = when (slot) {
    null -> true
    "snack_1", "snack_2" -> "snack" in categories
    else -> slot in categories
}
