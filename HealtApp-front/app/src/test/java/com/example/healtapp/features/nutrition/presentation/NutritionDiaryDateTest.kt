package com.example.healtapp.features.nutrition.presentation

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class NutritionDiaryDateTest {
    @Test fun pastWriteStaysOnSelectedDateAndUsesExplicitSlotTime() {
        val now = LocalDateTime.parse("2026-12-22T11:24:35")
        val past = LocalDate.parse("2026-12-04")
        val expected = mapOf("breakfast" to 8, "lunch" to 13, "dinner" to 19, "snack" to 16)
        for ((slot, hour) in expected) {
            assertEquals(
                past.atTime(hour, 0),
                LocalDateTime.parse(nutritionWriteTime(past, now, nutritionMealSlotTime(slot))),
            )
        }
        assertEquals(past.atTime(now.toLocalTime()), LocalDateTime.parse(nutritionWriteTime(past, now)))
    }

    @Test fun todayUsesActualClockAndFutureDateCannotBuildAnyPayload() {
        val now = LocalDateTime.parse("2026-12-22T04:05:06")
        assertEquals(now, LocalDateTime.parse(nutritionWriteTime(now.toLocalDate(), now, LocalTime.NOON)))
        assertNull(nutritionWriteTime(now.toLocalDate().plusDays(1), now, LocalTime.MIDNIGHT))
    }

    @Test fun utcRecordGroupsInLocalDayButNaiveRecordsKeepStoredDay() {
        val zone = ZoneId.of("Europe/Moscow")
        assertEquals(LocalDate.parse("2026-12-22"), nutritionRecordDate("2026-12-21T22:30:00Z", zone))
        assertEquals(LocalTime.of(1, 30), nutritionRecordTime("2026-12-21T22:30:00Z", zone))
        assertEquals(LocalDate.parse("2026-12-21"), nutritionRecordDate("2026-12-21T22:30:00", zone))
        assertEquals(LocalTime.of(22, 30), nutritionRecordTime("2026-12-21T22:30:00", zone))
        assertNull(nutritionRecordDate("broken", zone))
    }

    @Test fun unknownAndIncompleteValuesNeverBecomeNutritionZero() {
        assertNull(nutritionMetricTotal(emptyList()))
        assertNull(nutritionMetricTotal(listOf(20f, null)))
        assertNull(nutritionMetricTotal(listOf(null)))
        assertEquals(0f, nutritionMetricTotal(listOf(0f, 0f)) ?: Float.NaN, 0f)
        assertEquals(22.5f, nutritionMetricTotal(listOf(2.5f, 20f)) ?: Float.NaN, 0f)
    }

    @Test fun sharedCardAcceptsConfirmedHistoricalValuesAndNeverFabricatesAnIncompleteTotal() {
        assertEquals(2145f, nutritionSummaryMetric(listOf(480f, 675f, 990f), true) ?: Float.NaN, 0f)
        assertNull(nutritionSummaryMetric(listOf(480f, 675f, 990f), false))
        assertNull(nutritionSummaryMetric(listOf(0f, null), true))
        assertEquals(0f, nutritionSummaryMetric(listOf(0f), true) ?: Float.NaN, 0f)
        assertEquals(350L, nutritionSummaryWaterMl(listOf(150, 200), true))
        assertEquals(0L, nutritionSummaryWaterMl(emptyList(), true))
        assertNull(nutritionSummaryWaterMl(listOf(150, 200), false))
        assertNull(nutritionSummaryWaterMl(null, true))
    }

    @Test fun saturatedHistoryPageCannotProveOldestDayComplete() {
        val rows = listOf("2026-12-20T12:00:00", "2026-12-19T13:00:00")
        assertFalse(nutritionHistoryMayBeIncomplete(LocalDate.parse("2026-12-19"), rows))
        assertFalse(nutritionHistoryMayBeIncomplete(LocalDate.parse("2026-12-20"), rows, limit = 2))
        assertTrue(nutritionHistoryMayBeIncomplete(LocalDate.parse("2026-12-19"), rows, limit = 2))
        assertTrue(nutritionHistoryMayBeIncomplete(LocalDate.parse("2026-12-18"), rows, limit = 2))
    }
}
