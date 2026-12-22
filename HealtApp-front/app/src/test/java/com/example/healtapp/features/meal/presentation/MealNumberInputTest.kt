package com.example.healtapp.features.meal.presentation

import org.junit.Assert.*
import org.junit.Test

class MealNumberInputTest {
    @Test fun decimalCommaAndPointAreAccepted() {
        assertEquals(2.5f, parseMealNumber(" 2,5 ")!!, 0f)
        assertEquals(2.5f, parseMealNumber("2.5")!!, 0f)
        assertEquals(0f, parseMealNumber("0")!!, 0f)
    }

    @Test fun blankStaysAbsentAndInvalidInputIsNotAccepted() {
        assertTrue(isValidOptionalMealNumber(" "))
        assertNull(parseMealNumber(" "))
        for (invalid in listOf("-2", "2,3.4", "NaN", "Infinity", "0x1p0", "1e2")) {
            assertFalse(invalid, isValidOptionalMealNumber(invalid))
        }
    }
    @Test fun editPrefillRoundTripsSmallAndNormalValuesWithoutExponents() {
        for (value in listOf(0.0001f, 2.5f, 0f, Float.MIN_VALUE, Float.MAX_VALUE)) {
            val text = formatMealNumber(value)
            assertFalse(text.contains('e', ignoreCase = true))
            assertEquals(value, parseMealNumber(text)!!, 0f)
        }
        assertEquals("", formatMealNumber(null))
        assertFalse(isValidOptionalMealNumber(formatMealNumber(Float.NaN)))
        assertFalse(isValidOptionalMealNumber(formatMealNumber(Float.POSITIVE_INFINITY)))
    }
}
