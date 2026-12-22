package com.example.healtapp.features.recommendations.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecommendationFormattingTest {
    @Test
    fun localizesKnownCategoriesAndAvoidsRawKeys() {
        assertEquals("Питание", RecommendationFormatting.categoryLabelRu(" Meals "))
        assertEquals("Связь в записях", RecommendationFormatting.categoryLabelRu("Correlation"))
        assertEquals("Самочувствие", RecommendationFormatting.categoryLabelRu("state"))
        assertEquals("Рекомендация", RecommendationFormatting.categoryLabelRu("unknown_v2"))
    }

    @Test
    fun keepsFullEvidenceAndActionInsteadOfLegacyTruncatedTip() {
        val evidence = "За 7 дн. есть несколько записей: «Гречка с индейкой и овощами»."
        val action = "Сбалансируйте оставшиеся приёмы пищи."
        val body = RecommendationFormatting.body(evidence, action, "За 7 дн. есть нес… $action")

        assertEquals(evidence, body.evidence)
        assertEquals(action, body.action)
        assertNull(body.fallback)
    }

    @Test
    fun fallbackIsShownOnlyWhenStructuredTextIsAbsent() {
        assertEquals("Исходная подсказка", RecommendationFormatting.body(" ", null, "Исходная подсказка").fallback)
        assertNull(RecommendationFormatting.body("Данные", "Данные", "Данные").action)
    }
}
