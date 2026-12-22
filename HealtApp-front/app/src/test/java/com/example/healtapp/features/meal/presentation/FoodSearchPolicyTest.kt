package com.example.healtapp.features.meal.presentation

import org.junit.Assert.*
import org.junit.Test

class FoodSearchPolicyTest {
    @Test fun localAndRemoteCacheNeverShareKeys() {
        assertNotEquals(foodSearchCacheKey("Milk", false), foodSearchCacheKey("milk", true))
        assertEquals(foodSearchCacheKey(" Milk ", false), foodSearchCacheKey("milk", false))
    }

    @Test fun emptyOrTemporarilyUnavailableResultsAreNotCachedAsAbsence() {
        assertFalse(cacheFoodSearchResult(0, "success"))
        assertFalse(cacheFoodSearchResult(1, "unavailable"))
        assertFalse(cacheFoodSearchResult(1, "rate_limited"))
        assertTrue(cacheFoodSearchResult(1, "success"))
        assertTrue(cacheFoodSearchResult(1, "local_only"))
    }
    @Test fun delayedLocalLookupCannotCancelExplicitSameQuery() {
        assertFalse(shouldRunLocalSearch("Milk", "Milk"))
        assertTrue(shouldRunLocalSearch("Milk", null))
        assertTrue(shouldRunLocalSearch("Bread", "Milk"))
    }
    @Test fun onlyTransientExternalSelectionNeedsBarcodeResolution() {
        assertTrue(resolveSelectedFood(null, "openfoodfacts", "3017620422003"))
        assertFalse(resolveSelectedFood(1, "openfoodfacts", "3017620422003"))
        assertFalse(resolveSelectedFood(null, "user", "3017620422003"))
        assertFalse(resolveSelectedFood(null, "openfoodfacts", null))
    }
}
