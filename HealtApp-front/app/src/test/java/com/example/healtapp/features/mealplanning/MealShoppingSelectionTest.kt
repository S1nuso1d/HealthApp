package com.example.healtapp.features.mealplanning

import org.junit.Assert.*
import org.junit.Test

class MealShoppingSelectionTest {
    @Test fun selectedIndexesAreValidatedAndSorted() {
        assertEquals(listOf(0, 2), validShoppingIndexes(listOf(2, 0, 2, -1, 3), 3))
        assertTrue(validShoppingIndexes(listOf(0), 0).isEmpty())
    }

    @Test fun amountMayBeBlankButInvalidIsNotUnknown() {
        assertEquals(2.5, parseShoppingAmount("2,5")!!, 0.0)
        assertNull(parseShoppingAmount(""))
        assertTrue(parseShoppingAmount("NaN")!!.isNaN())
        assertEquals(0.0, parseShoppingAmount("0")!!, 0.0)
        assertTrue(parseShoppingAmount("20000001")!!.isNaN())
        assertTrue(parseShoppingAmount("-1")!!.isNaN())
        assertTrue(parseShoppingAmount("1e3")!!.isNaN())
    }
}
