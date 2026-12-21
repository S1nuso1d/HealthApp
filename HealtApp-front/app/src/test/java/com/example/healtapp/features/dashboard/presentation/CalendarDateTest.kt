package com.example.healtapp.features.dashboard.presentation

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarDateTest {

    @Test
    fun utcEveningBelongsToNextDayInMoscow() {
        assertEquals(
            "2026-12-21",
            "2026-12-20T21:30:00Z"
                .calendarDate(ZoneId.of("Europe/Moscow"))
        )
    }

    @Test
    fun utcMorningBelongsToPreviousDayInNewYork() {
        assertEquals(
            "2026-12-20",
            "2026-12-21T02:00:00Z"
                .calendarDate(ZoneId.of("America/New_York"))
        )
    }

    @Test
    fun explicitOffsetPreservesInstant() {
        assertEquals(
            "2026-12-21",
            "2026-12-21T00:30:00+03:00"
                .calendarDate(ZoneId.of("Europe/Moscow"))
        )
    }

    @Test
    fun legacyTimestampKeepsOriginalDate() {
        assertEquals(
            "2026-12-21",
            "2026-12-21T00:30:00"
                .calendarDate(ZoneId.of("Europe/Moscow"))
        )
    }

    @Test
    fun dateOnlyValueRemainsUnchanged() {
        assertEquals(
            "2026-12-21",
            "2026-12-21"
                .calendarDate(ZoneId.of("Europe/Moscow"))
        )
    }

    @Test
    fun daylightSavingOffsetIsRespected() {
        assertEquals(
            "2026-07-02",
            "2026-07-01T22:30:00Z"
                .calendarDate(ZoneId.of("Europe/Berlin"))
        )
    }
}