package com.example.healtapp.data.network.dto.profile

data class MealPreferencesDto(
    val diet_style: String = "balanced",
    val restrictions: List<String> = emptyList(),
    val allergies: List<String> = emptyList(),
    val excluded_foods: List<String> = emptyList(),
    val liked_cuisines: List<String> = emptyList(),
    val disliked_cuisines: List<String> = emptyList(),
    val skill: String = "basic",
    val equipment: List<String> = emptyList(),
    val meal_slots: List<String> = listOf("breakfast", "lunch", "dinner"),
    val max_cooking_minutes: Int? = null,
    val priorities: Map<String, Int> = listOf("speed", "variety", "simplicity", "taste", "budget").associateWith { 3 },
)
