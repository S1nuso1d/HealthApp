package com.example.healtapp.features.mealplanning

import org.junit.Assert.assertEquals
import org.junit.Test

class RecipePortionLabelTest {
    @Test fun plannedPortionsAreDistinctFromCatalogPortions() {
        assertEquals("Запланировано порций: 3,5", recipePortionLabel(3.5, true))
        assertEquals("Порций в рецепте: 2", recipePortionLabel(2.0, false))
    }

    @Test fun invalidOrMissingPortionsNeverBecomeInventedNumbers() {
        assertEquals("Количество порций не указано", recipePortionLabel(null, true))
        assertEquals("Количество порций не указано", recipePortionLabel(Double.NaN, false))
        assertEquals("Количество порций не указано", recipePortionLabel(0.0, true))
    }
}
