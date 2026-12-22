package com.example.healtapp.data.healthconnect

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

class StepHistoryTest {
    @Test
    fun rangeStartsAtMidnightAndIncludesTodayOnlyUntilNow() {
        val today = LocalDateTime.parse("2026-03-29T15:40:00")
        assertEquals(
            LocalDateTime.parse("2026-03-23T00:00:00") to today,
            stepHistoryRange(LocalDate.parse("2026-03-23"), today.toLocalDate(), today),
        )
        assertEquals(
            LocalDateTime.parse("2026-03-28T00:00:00") to LocalDateTime.parse("2026-03-29T00:00:00"),
            stepHistoryRange(LocalDate.parse("2026-03-28"), LocalDate.parse("2026-03-28"), today),
        )
    }

    @Test
    fun zeroWinsOverStaleFallbackAndMissingDoesNotReplaceIt() {
        assertEquals(0, resolveObservedSteps(0, 2500))
        assertEquals(80, resolveObservedSteps(80, 100))
        assertEquals(100, resolveObservedSteps(null, 100))
        assertEquals(Int.MAX_VALUE, normalizeDailySteps(Long.MAX_VALUE))
        assertEquals(0, normalizeDailySteps(0))
        assertNull(normalizeDailySteps(null))
    }
}
