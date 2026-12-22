package com.example.healtapp.features.mealplanning

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PlanningWeekRulesTest {
    @Test fun schedulingWindowIsInclusiveAndUsesSelectedCalendarDay() {
        val today = LocalDate.of(2026, 12, 22)
        assertFalse(canScheduleMeal(today.minusDays(1), today))
        assertTrue(canScheduleMeal(today, today))
        assertTrue(canScheduleMeal(today.plusDays(14), today))
        assertFalse(canScheduleMeal(today.plusDays(15), today))
        assertEquals(today, defaultPlanningDay(today.minusDays(1), today))
        assertEquals(today.plusDays(6), defaultPlanningDay(today.plusDays(6), today))
    }

    @Test fun snacksShareCategoryAndUnclassifiedRecipesDoNotMatchSelectedMeal() {
        assertTrue(recipeMatchesSlot(listOf("snack"), "snack_1"))
        assertTrue(recipeMatchesSlot(listOf("snack"), "snack_2"))
        assertFalse(recipeMatchesSlot(listOf("lunch"), "snack_1"))
        assertFalse(recipeMatchesSlot(emptyList(), "breakfast"))
        assertTrue(recipeMatchesSlot(emptyList(), null))
    }
}
