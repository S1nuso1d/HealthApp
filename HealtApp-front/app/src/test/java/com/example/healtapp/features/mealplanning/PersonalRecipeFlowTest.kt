package com.example.healtapp.features.mealplanning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PersonalRecipeFlowTest {
    private val ingredient = RecipeIngredientInput("Чечевица", "125,5", "г")

    @Test
    fun supportsIngredientOnlyRecipeWithoutInventedTimers() {
        val (request, error) = buildPersonalRecipe("Суп", "", "2", listOf("lunch"), listOf(ingredient), emptyList())
        assertNull(error)
        assertNotNull(request)
        assertEquals(125.5, requireNotNull(request?.ingredients?.single()?.amount), 0.001)
        assertEquals(emptyList<PlanningStep>(), request?.steps)
    }

    @Test
    fun preservesActualOptionalTimersAndRejectsBadMinutes() {
        val steps = listOf(RecipeStepInput("Промыть"), RecipeStepInput("Сварить", "15"))
        val (request, _) = buildPersonalRecipe("Суп", "", "2", listOf("lunch"), listOf(ingredient), steps)
        assertEquals(listOf(null, 900), request?.steps?.map(PlanningStep::timerSeconds))
        val bad = buildPersonalRecipe("Суп", "", "2", listOf("lunch"), listOf(ingredient), listOf(RecipeStepInput("Сварить", "1441")))
        assertNull(bad.first)
        assertNotNull(bad.second)
    }

    @Test
    fun countdownUsesDeadlineNotRenderedTicks() {
        assertEquals(9L, cookingRemainingSeconds(10_000L, 1_050L))
        assertEquals(1L, cookingRemainingSeconds(10_000L, 9_999L))
        assertEquals(0L, cookingRemainingSeconds(10_000L, 10_125L))
    }

    @Test
    fun unknownImportedAmountsStayEmptyAndServingsNeedConfirmation() {
        assertEquals("", personalRecipeNumberText(null))
        assertEquals("1,5", personalRecipeNumberText(1.5))
        val rows = listOf(RecipeIngredientInput("Соль", "", ""))
        val steps = listOf(RecipeStepInput("Взбить", preservedSeconds = 75))
        val missing = buildPersonalRecipe("Соус", "", "", listOf("lunch"), rows, steps)
        assertNull(missing.first)
        val accepted = requireNotNull(buildPersonalRecipe("Соус", "", "2", listOf("lunch"), rows, steps).first)
        assertNull(accepted.ingredients.single().amount)
        assertNull(accepted.ingredients.single().unit)
        assertEquals(75, accepted.steps.single().timerSeconds)
    }
}
