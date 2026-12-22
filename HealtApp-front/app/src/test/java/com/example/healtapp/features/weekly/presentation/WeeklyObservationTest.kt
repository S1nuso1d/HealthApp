package com.example.healtapp.features.weekly.presentation

import com.example.healtapp.data.network.dto.wellness.AnalyticsResponseDto
import com.example.healtapp.data.network.dto.wellness.AnalyticsTrendsDto
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class WeeklyObservationTest {
    private val gson = Gson()

    @Test
    fun absentCoverageKeepsLegacyAveragesButNeverInventsRecordedDaysOrDelta() {
        val legacy = gson.fromJson(
            """{"meta":{"start_date":"2026-03-16","end_date":"2026-03-22"},"trends":{"avg_sleep_hours":7.5,"avg_steps":0,"days_with_data":7}}""",
            AnalyticsResponseDto::class.java,
        ).toWeeklyObservation()
        assertFalse(legacy.hasCoverage)
        assertEquals("Число дней с записями неизвестно", coverageLabel(null, null))
        assertNull(legacy.previousWindow)
        assertTrue(legacy.currentWindow!!.contains("16"))
        assertEquals(7.5, legacy.metrics.single { it.metric == DiaryMetric.Sleep }.currentAverage!!, 0.0)
        assertEquals(0.0, legacy.metrics.single { it.metric == DiaryMetric.Steps }.currentAverage!!, 0.0)
        assertTrue(legacy.metrics.all { it.currentDays == null && it.delta == null })
    }

    @Test
    fun distinguishesEmptyPartialAndGenuineZeroAcrossEqualWindows() {
        val trends = gson.fromJson(
            """{"coverage":{"current_start_date":"2026-03-16","current_end_date":"2026-03-22","previous_start_date":"2026-03-09","previous_end_date":"2026-03-15","period_days":7,"min_recorded_days":4,"metrics":[
                {"metric":"steps","current_recorded_days":4,"previous_recorded_days":4,"current_average":0,"previous_average":0,"delta":0},
                {"metric":"sleep_hours","current_recorded_days":1,"previous_recorded_days":6,"current_average":7.5,"previous_average":6.5,"delta":1},
                {"metric":"water_ml","current_recorded_days":0,"previous_recorded_days":7,"current_average":0,"previous_average":1500,"delta":-1500}
            ]}}""",
            AnalyticsTrendsDto::class.java,
        )
        val observation = checkNotNull(trends.coverage?.toWeeklyObservation())
        assertTrue(observation.hasCoverage)
        val steps = observation.metrics.single { it.metric == DiaryMetric.Steps }
        assertEquals("0 шаг.", metricValueLabel(steps.currentAverage, steps.metric))
        assertEquals("Без изменения (0 шаг.)", metricDeltaLabel(steps.delta, steps.metric))
        val sleep = observation.metrics.single { it.metric == DiaryMetric.Sleep }
        assertEquals("7,5 ч", metricValueLabel(sleep.currentAverage, sleep.metric))
        assertEquals("1 из 7 дн. с записями", coverageLabel(sleep.currentDays, observation.periodDays))
        assertNull(sleep.delta)
        val water = observation.metrics.single { it.metric == DiaryMetric.Water }
        assertEquals(0, water.currentDays)
        assertEquals("—", metricValueLabel(water.currentAverage, water.metric))
        assertNull(water.delta)
        assertNull(observation.metrics.single { it.metric == DiaryMetric.Activity }.currentDays)
    }

    @Test
    fun incompleteOrOverlappingWindowsAreNotPresentedAsComparisons() {
        val trends = gson.fromJson(
            """{"coverage":{"current_start_date":"2026-03-16","current_end_date":"2026-03-22","previous_start_date":"2026-03-15","previous_end_date":"2026-03-21","period_days":7,"min_recorded_days":4}}""",
            AnalyticsTrendsDto::class.java,
        )
        assertNull(trends.coverage?.toWeeklyObservation())
        assertNull(gson.fromJson("""{"coverage":{}}""", AnalyticsTrendsDto::class.java).coverage?.toWeeklyObservation())
        val invalidMinimum = gson.fromJson(
            """{"coverage":{"current_start_date":"2026-03-16","current_end_date":"2026-03-22","previous_start_date":"2026-03-09","previous_end_date":"2026-03-15","period_days":7,"min_recorded_days":8}}""",
            AnalyticsTrendsDto::class.java,
        )
        assertNull(invalidMinimum.coverage?.toWeeklyObservation())
        assertEquals("—", metricValueLabel(Double.NaN, DiaryMetric.Sleep))
        assertEquals("Недостаточно данных для сравнения", metricDeltaLabel(null, DiaryMetric.Sleep))
        assertEquals("−1,5 ч", metricDeltaLabel(-1.5, DiaryMetric.Sleep))
        assertEquals("<0,1 ч", metricValueLabel(0.03, DiaryMetric.Sleep))
        assertEquals("<1 шаг.", metricValueLabel(0.2, DiaryMetric.Steps))
        assertEquals("0 шаг.", metricValueLabel(0.0, DiaryMetric.Steps))
    }
}
