package com.example.healtapp.features.meal.presentation

import com.example.healtapp.data.network.dto.meal.FoodCatalogItemDto
import com.example.healtapp.data.network.dto.meal.FoodCatalogSearchResponseDto
import org.junit.Assert.*
import org.junit.Test

class FoodCatalogPageTest {
    private val first = FoodCatalogItemDto(id = 7, barcode = "4601234567893", name = "Молоко", source = "user")
    private val duplicate = FoodCatalogItemDto(barcode = "4601234567893", name = "Milk", source = "openfoodfacts")
    private val second = FoodCatalogItemDto(id = 8, name = "Ряженка", source = "user")

    @Test
    fun deduplicatesAcrossPagesAndUsesRawServerOffset() {
        val page = FoodCatalogSearchResponseDto(listOf(duplicate, second), has_more = true)
        val result = applyFoodCatalogPage(listOf(first), 20, page)
        assertEquals(listOf(first, second), result.items)
        assertEquals(22, result.nextOffset)
    }

    @Test
    fun unavailablePageDoesNotConsumeOffsetOrReplaceResults() {
        val page = FoodCatalogSearchResponseDto(listOf(second), "unavailable", has_more = true)
        val result = applyFoodCatalogPage(listOf(first), 20, page)
        assertEquals(listOf(first), result.items)
        assertEquals(20, result.nextOffset)
        assertNull(applyFoodCatalogPage(emptyList(), 0, page).nextOffset)
    }

    @Test
    fun unavailableOrRateLimitedFirstPageKeepsExistingCardsAndTheirOrder() {
        for (status in listOf("unavailable", "rate_limited")) {
            val partialLocal = FoodCatalogSearchResponseDto(listOf(duplicate, second), status)
            val page = applyFoodCatalogPage(listOf(first), 0, partialLocal)
            assertEquals(listOf(first, second), page.items)
            assertNull(page.nextOffset)
            assertTrue(foodProviderRetryDelayMillis(status) > 0)
        }
        assertEquals(60_000L, foodProviderRetryDelayMillis("rate_limited"))
        assertEquals(0L, foodProviderRetryDelayMillis("success"))
    }

    @Test
    fun requestedPortionUsesTheAmountAndActualSource() {
        assertEquals(175f, foodPortionGrams(100f, 1.75f))
        assertNull(foodPortionGrams(null, 2f))
        assertNull(foodPortionGrams(Float.NaN, 1f))
        assertEquals("openfoodfacts", foodDiarySource("openfoodfacts"))
        assertEquals("user_completed", foodDiarySource("user_completed"))
        assertEquals("manual", foodDiarySource(null))
    }

    @Test
    fun fatSecretVolumeIsNotRecordedAsMass() {
        val serving = com.google.gson.JsonObject().apply {
            addProperty("metric_serving_amount", 250)
            addProperty("metric_serving_unit", "ml")
        }
        val food = com.google.gson.JsonObject().apply {
            add("servings", com.google.gson.JsonObject().apply { add("serving", serving) })
        }
        assertNull(com.example.healtapp.features.meal.util.FatSecretParse.parseServings(food).single().metricGrams)
        serving.addProperty("metric_serving_unit", "g")
        assertEquals(250f, com.example.healtapp.features.meal.util.FatSecretParse.parseServings(food).single().metricGrams)
    }
}
