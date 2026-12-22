package com.example.healtapp.features.meal.presentation

import org.junit.Assert.*
import org.junit.Test

class MealPortionInputTest {
    @Test fun explicitMassConvertsGramsToExistingMultiplierAndEnergy() {
        val input = mealPortionInput("100 г", 100f)
        assertEquals("100", input.display(1f))
        val multiplier = input.multiplier("160") ?: error("Valid grams rejected")
        assertEquals(1.6f, multiplier, 0.0001f)
        assertEquals(544f, 340f * multiplier, 0.001f)
        assertEquals(input.multiplier("160.5"), input.multiplier("160,5"))
        assertEquals("25", input.display(MIN_MEAL_PORTION_MULTIPLIER))
        assertEquals("400", input.display(MAX_MEAL_PORTION_MULTIPLIER))
    }

    @Test fun invalidInputNeverSilentlyClampsOrReusesLastValue() {
        val input = mealPortionInput("100 g", 100f)
        for (invalid in listOf("", " ", "-", "0", "24.99", "400,01", "NaN", "Infinity", "1e2", "1..6")) {
            assertNull(invalid, input.multiplier(invalid))
        }
        assertEquals(0.25f, input.multiplier("25") ?: 0f, 0f)
        assertEquals(4f, input.multiplier("400") ?: 0f, 0f)
    }

    @Test fun namedAndVolumeUnitsRemainCountsRatherThanInventedGrams() {
        for (input in listOf(
            mealPortionInput("1 piece (85 g)", 85f),
            mealPortionInput("1 plate", 210f),
            mealPortionInput("250 ml", null),
            mealPortionInput("100 г", Float.NaN),
            mealPortionInput("100 г", null),
        )) {
            assertNull(input.gramsPerServing)
            assertEquals("1", input.display(1f))
            assertEquals(1.6f, input.multiplier("1,6") ?: 0f, 0f)
            assertNull(input.multiplier("5"))
        }
        assertEquals(28.35f, mealPortionInput("1 oz", 28.35f).gramsPerServing ?: 0f, 0f)
    }
}
