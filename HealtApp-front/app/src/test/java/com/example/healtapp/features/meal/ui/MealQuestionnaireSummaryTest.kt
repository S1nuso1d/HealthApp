package com.example.healtapp.features.meal.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealQuestionnaireSummaryTest {
    @Test
    fun keepsZeroSeparateFromMissingAndInvalid() {
        assertEquals("0", nutritionGoalValue(0))
        assertEquals("12,5", nutritionGoalValue(12.5))
        assertNull(nutritionGoalValue(null))
        assertNull(nutritionGoalValue(-1))
        assertNull(nutritionGoalValue(Double.NaN))
    }

    @Test
    fun translatesKnownGoalsWithoutShowingTechnicalCodes() {
        assertEquals("Поддержание веса", confirmedMealGoalLabel("maintain"))
        assertEquals("Цель не указана", confirmedMealGoalLabel(null))
        assertEquals("Другая цель", confirmedMealGoalLabel("unknown_future_code"))
    }
}
