package com.example.healtapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.core.security.SecureText
import com.example.healtapp.data.network.dto.meal.FoodCatalogItemDto
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject

private val Context.foodFavorites by preferencesDataStore(name = "food_favorites")

class FoodFavorites @Inject constructor(@ApplicationContext private val context: Context) {
    private val gson = Gson()
    private fun key(user: Int) = stringPreferencesKey("favorites_$user")

    private fun decode(raw: String?): List<FoodCatalogItemDto> {
        if (raw == null) return emptyList()
        return gson.fromJson(SecureText.decrypt(raw), Array<FoodCatalogItemDto>::class.java).toList()
    }

    suspend fun load(user: Int) = decode(context.foodFavorites.data.first()[key(user)])

    suspend fun toggle(user: Int, item: FoodCatalogItemDto): List<FoodCatalogItemDto> {
        val key = key(user)
        val prefs = context.foodFavorites.edit { values ->
            val old = decode(values[key])
            val updated = if (old.any { it.sameFood(item) }) old.filterNot { it.sameFood(item) } else listOf(item) + old
            values[key] = SecureText.encrypt(gson.toJson(updated))
        }
        return decode(prefs[key])
    }
}

fun FoodCatalogItemDto.sameFood(other: FoodCatalogItemDto): Boolean = when {
    id != null && other.id != null -> id == other.id
    !barcode.isNullOrBlank() -> barcode == other.barcode
    else -> this == other
}
