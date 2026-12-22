package com.example.healtapp.features.sleep.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepIntervalLabelsTest {
    @Test
    fun overnightAtMonthBoundaryShowsBothDatesAndHoursMinutes() {
        val record = night("2026-02-28T23:30:00+03:00", "2026-03-01T07:00:00+03:00")
        assertEquals(SleepIntervalLabels("28.02 · 23:30", "01.03 · 07:00"), record.intervalLabels())
        assertEquals("7 ч 30 мин", record.durationLabel())
    }

    @Test
    fun yearBoundaryKeepsEncodedLocalDatesAndIncludesYears() {
        val record = night("2025-12-31T23:30:00-03:00", "2026-01-01T07:00:00-03:00")
        assertEquals(SleepIntervalLabels("31.12.2025 · 23:30", "01.01.2026 · 07:00"), record.intervalLabels())
    }

    @Test
    fun sameDayNapAndInvalidLegacyDatesKeepClockOnly() {
        val labels = SleepIntervalLabels("13:00", "13:45")
        assertEquals(labels, sleepIntervalLabels("13:00", "13:45", "2026-02-28", "2026-02-28"))
        assertEquals(labels, sleepIntervalLabels("13:00", "13:45", "", "2026-02-28"))
        assertEquals("45 мин", sleepDurationLabel(45))
    }

    @Test
    fun midnightEndpointAndMissingQualityDoNotDisplayFakeZero() {
        val record = night("2026-02-27T23:30:00", "2026-02-28T00:00:00").copy(endTime = "00:00")
        assertEquals(SleepIntervalLabels("27.02 · 23:30", "28.02 · 00:00"), record.intervalLabels())
        assertNull(record.qualityLabel())
        assertEquals("0%", record.copy(hasQuality = true).qualityLabel())
    }

    private fun night(start: String, end: String) = SleepRecordUi(
        id = 1, date = start.take(10), startTime = "23:30", endTime = "07:00",
        durationHours = 7.5f, qualityScore = 0, sleepStartIso = start, sleepEndIso = end,
        hasQuality = false,
    )
}
