package com.example.healtapp.features.meal.presentation

import org.junit.Assert.assertEquals
import org.junit.Test

class RecentFoodQueryTest {
    @Test fun recentTermsAreBoundedAndCaseInsensitive() {
        val recent = listOf("Milk", "Tea", "Bread", "Egg", "Apple", "Rice")
        assertEquals(listOf("milk", "Tea", "Bread", "Egg", "Apple", "Rice"),
            recordExplicitFoodQuery(" milk ", recent))
        assertEquals(listOf("Coffee") + recent.take(5), recordExplicitFoodQuery("Coffee", recent))
        assertEquals(recent, recordExplicitFoodQuery("a", recent))
    }
}
