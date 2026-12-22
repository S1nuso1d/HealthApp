package com.example.healtapp.features.meal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DishPortionGramsTest {
    @Test
    fun acceptsPositiveGramsUsingEitherDecimalSeparator() {
        assertEquals(125.5f, parseDishPortionGrams("125.5")!!, 0f)
        assertEquals(125.5f, parseDishPortionGrams(" 125,5 ")!!, 0f)
        assertEquals(0.5f, parseDishPortionGrams(",5")!!, 0f)
        assertEquals(100f, parseDishPortionGrams("100")!!, 0f)
    }

    @Test
    fun invalidIncompleteAndNonFiniteInputsAreNotMeasurements() {
        listOf("", " ", "0", "0,0", "-1", "1,", "1,,2", "1e2", "NaN", "Infinity", "9".repeat(45)).forEach {
            assertNull(it, parseDishPortionGrams(it))
        }
    }
}
