package com.example.healtapp.features.meal.presentation

import com.example.healtapp.data.network.dto.meal.FoodCatalogItemDto
import com.example.healtapp.data.network.dto.meal.FoodCatalogSearchResponseDto
import java.util.Locale

internal const val FOOD_CATALOG_PAGE_SIZE = 20
private const val FOOD_CATALOG_MAX_OFFSET = 200

internal data class FoodCatalogPage(val items: List<FoodCatalogItemDto>, val nextOffset: Int?)

internal fun applyFoodCatalogPage(
    previous: List<FoodCatalogItemDto>,
    offset: Int,
    response: FoodCatalogSearchResponseDto,
): FoodCatalogPage {
    val transient = response.remote_status == "unavailable" || response.remote_status == "rate_limited"
    if (transient && offset > 0) return FoodCatalogPage(previous, offset)
    if (transient && response.items.isEmpty()) return FoodCatalogPage(previous, null)
    val items = (if (offset == 0) response.items else previous + response.items).distinctBy(::foodIdentity)
    val next = (offset + response.items.size).takeIf {
        !transient && response.has_more && response.items.isNotEmpty() && it <= FOOD_CATALOG_MAX_OFFSET
    }
    return FoodCatalogPage(items, next)
}

private fun foodIdentity(item: FoodCatalogItemDto): String =
    item.barcode?.trim()?.takeIf(String::isNotEmpty)?.let { "barcode:$it" }
        ?: item.id?.let { "id:$it" }
        ?: "name:" + item.name.trim().lowercase(Locale.ROOT) + ":" + item.brand.orEmpty().trim().lowercase(Locale.ROOT)

internal fun foodPortionGrams(base: Float?, multiplier: Float): Float? =
    base?.times(multiplier)?.takeIf { it.isFinite() && it > 0f }

internal fun foodDiarySource(source: String?): String =
    source?.trim()?.takeIf(String::isNotEmpty) ?: "manual"
