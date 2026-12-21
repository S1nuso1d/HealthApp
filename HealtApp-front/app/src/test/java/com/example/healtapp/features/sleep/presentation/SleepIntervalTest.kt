package com.example.healtapp.features.sleep.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepIntervalTest {
    @Test
    fun overnightSleepCrossesYearBoundary() {
        assertEquals(
            "2024-12-31T23:15:00" to "2025-01-01T07:05:00",
            sleepInterval("2024-12-31", "23:15", "07:05"),
        )
    }

    @Test
    fun napStaysOnSelectedDate() {
        assertEquals("2024-02-29T14:37:00", sleepInterval("2024-02-29", "14:00", "14:37")?.second)
    }

    @Test
    fun invalidTimesDoNotGenerateDefaultRecords() {
        for (start in listOf("24:00", "23:60", "", "07:00")) {
            assertNull(sleepInterval("2024-03-01", start, "07:00"))
        }
    }
    @Test
    fun draftClampsWakeTimeAndKeepsWakeDay() {
        val now = java.time.LocalDateTime.of(2026, 12, 21, 7, 1)
        val draft = sleepDraftForWakeDay(now.toLocalDate(), now = now)
        assertEquals("2026-12-20", draft.day)
        assertEquals("07:01", draft.end)
        assertEquals("2026-12-21", sleepWakeDate(draft.day, draft.start, draft.end))
    }

    @Test
    fun pastWakeDayDoesNotClamp() {
        val now = java.time.LocalDateTime.of(2026, 12, 21, 7, 1)
        val draft = sleepDraftForWakeDay(now.toLocalDate().minusDays(1), now = now)
        assertEquals("2026-12-19", draft.day)
        assertEquals("07:30", draft.end)
    }
}
