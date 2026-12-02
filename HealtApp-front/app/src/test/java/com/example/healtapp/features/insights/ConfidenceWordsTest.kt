package com.example.healtapp.features.insights

import com.example.healtapp.features.insights.presentation.ConfidenceWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConfidenceWordsTest {
    @Test
    fun levelGrowsWithConfidence() {
        assertEquals(1, ConfidenceWords.level(null))
        assertEquals(1, ConfidenceWords.level(0.30))
        assertEquals(2, ConfidenceWords.level(0.50))
        assertEquals(3, ConfidenceWords.level(0.70))
        assertEquals(4, ConfidenceWords.level(0.90))
    }

    @Test
    fun luckChanceIsReadable() {
        assertNull(ConfidenceWords.luckChance(null))
        assertEquals("меньше 1 из 100", ConfidenceWords.luckChance(0.001))
        assertEquals("около 3 из 100", ConfidenceWords.luckChance(0.03))
        assertEquals("почти наверняка случайность", ConfidenceWords.luckChance(0.999))
    }
}
