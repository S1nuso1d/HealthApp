package com.example.healtapp.features.meal.presentation

import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class MealQuestionnaireOptionsTest {
    @Test fun serverContractRequiresTwoDistinctMealsAndFivePriorities() {
        val standard = MealPreferencesDto()
        assertTrue(standard.mealPreferencesValid())
        assertFalse(standard.copy(meal_slots = listOf("lunch")).mealPreferencesValid())
        assertFalse(standard.copy(meal_slots = listOf("lunch", "lunch")).mealPreferencesValid())
        assertFalse(standard.copy(priorities = standard.priorities + ("speed" to 0)).mealPreferencesValid())
        assertEquals(listOf("snack_1", "dinner"),
            standard.copy(meal_slots = listOf("dinner", "snack_1")).normalizedMealSlots().meal_slots)
    }

    @Test fun equipmentAndCuisinesCannotBeContradictory() {
        val standard = MealPreferencesDto()
        val none = standard.toggleMealEquipment("stove").toggleMealEquipment("no_equipment")
        assertEquals(listOf("no_equipment"), none.equipment)
        assertEquals(listOf("oven"), none.toggleMealEquipment("oven").equipment)
        val moved = standard.toggleCuisine("italian", liked = true).toggleCuisine("italian", liked = false)
        assertTrue(moved.liked_cuisines.isEmpty())
        assertEquals(listOf("italian"), moved.disliked_cuisines)
        assertTrue(moved.mealPreferencesValid())
    }

    @Test fun cuisineRatingCanReturnToNeutral() {
        val standard = MealPreferencesDto()
        val cleared = standard.toggleCuisine("russian", liked = false).toggleCuisine("russian", liked = false)
        assertTrue(cleared.liked_cuisines.isEmpty())
        assertTrue(cleared.disliked_cuisines.isEmpty())
    }

    @Test fun localSuggestionsMatchCaseAndYoButNotUnrelatedNames() {
        assertTrue(mealSuggestionMatches("Свёкла", "  СВЕК "))
        assertTrue(mealSuggestionMatches("Мёд", "мед"))
        assertFalse(mealSuggestionMatches("Курица", "рыба"))
    }

    @Test fun selectedSuggestionsStayInPlaceAndCustomChoicesAreRemovable() {
        val suggestions = listOf("Лук", "Молоко", "Свёкла")
        val selected = listOf("молоко", "Мой продукт")
        assertEquals(listOf("Лук", "молоко", "Свёкла", "Мой продукт"),
            mealLiteralOptions(suggestions, selected, ""))
        assertEquals(listOf("молоко"), mealLiteralOptions(suggestions, selected, "мол"))
        assertEquals(listOf("Мой продукт"), mealLiteralOptions(suggestions, selected, "мой"))
    }

    @Test fun literalChoicesTrimRejectDuplicatesAndRespectLength() {
        val added = addMealLiteral(emptyList(), "  Peanuts  ")
        assertEquals(listOf("Peanuts"), added)
        assertEquals(added, addMealLiteral(added, "peanuts"))
        assertEquals(added, addMealLiteral(added, " "))
        assertEquals(added, addMealLiteral(added, "z".repeat(65)))
    }

    @Test fun noLimitIsSerializedAndBodyUsesOnlyCanonicalFields() {
        val payload = JsonParser.parseString(GsonBuilder().serializeNulls().create()
            .toJson(MealPreferencesDto())).asJsonObject
        assertTrue(payload["max_cooking_minutes"].isJsonNull)
        assertEquals("balanced", payload["diet_style"].asString)
        assertEquals(5, payload["priorities"].asJsonObject.size())
        assertEquals(setOf("diet_style", "restrictions", "allergies", "excluded_foods", "liked_cuisines",
            "disliked_cuisines", "skill", "equipment", "meal_slots", "max_cooking_minutes", "priorities"), payload.keySet())
    }
}
