package com.example.healtapp.features.sleep.presentation

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SleepWeekPagingTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test fun noRecordsAndOnlyRecentRecordsStillHaveFivePages() {
        assertEquals(5, sleepWeekPageCount(today, sleepHistoryStart(today, null, null)))
        assertEquals(5, sleepWeekPageCount(today, sleepHistoryStart(today, today.minusDays(2), null)))
        assertEquals(5, sleepWeekPageCount(today, sleepHistoryStart(today, today.minusDays(6), null)))
    }

    @Test fun olderRecordedOrSelectedDatesExtendTheRange() {
        val old = today.minusDays(91)
        assertEquals(14, sleepWeekPageCount(today, sleepHistoryStart(today, old, null)))
        assertEquals(14, sleepWeekPageCount(today, sleepHistoryStart(today, null, old)))
    }

    @Test fun selectedDateMapsToTheCorrectRollingWeek() {
        assertEquals(0, sleepWeekPage(today, today.minusDays(6)))
        assertEquals(1, sleepWeekPage(today, today.minusDays(7)))
        assertEquals(4, sleepWeekPage(today, today.minusDays(29)))
        assertEquals(0, sleepWeekPage(today, today.plusDays(1)))
    }
}
