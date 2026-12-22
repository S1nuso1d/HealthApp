package com.example.healtapp.features.activity.presentation

import com.example.healtapp.data.network.dto.dashboard.GoalsCalendarDayDto
import org.junit.Assert.*
import org.junit.Test

class StepDisplayPrecedenceTest {
    @Test
    fun trueZeroAndDeletionDoNotBringBackLegacyOrCachedSteps() {
        val zero = GoalsCalendarDayDto("2026-01-03", steps = 0, steps_observed = true, steps_recorded = true)
        val deleted = GoalsCalendarDayDto("2026-01-03", steps = 0, steps_observed = false, steps_recorded = false)
        assertEquals(DisplayedSteps(0, true), displaySteps(null, zero, 2000, true))
        assertEquals(DisplayedSteps(0, false), displaySteps(null, deleted, 2000, true))
        assertEquals(DisplayedSteps(0, true), displaySteps(0, deleted, 2000, true))
    }

    @Test
    fun serversWithoutExplicitSemanticsFallBackAndLiveObservationsWin() {
        val old = GoalsCalendarDayDto("2026-01-03", steps = 0)
        val remote = GoalsCalendarDayDto("2026-01-03", steps = 500, steps_recorded = true)
        assertEquals(DisplayedSteps(8, true), displaySteps(null, old, 8, true))
        assertEquals(DisplayedSteps(500, true), displaySteps(null, remote, 800, true))
        assertEquals(DisplayedSteps(50, true), displaySteps(50, remote, 800, true))
    }

    @Test
    fun activityChartDoesNotResurrectLegacyForAnUnrecordedResolvedDay() {
        val missing = DaySteps("2026-03-23", "", 0, recorded = false)
        val measuredZero = DaySteps("2026-03-24", "", 0, recorded = true)
        val older = DaySteps("2026-03-12", "", 890, recorded = true)
        val legacy = listOf(missing.copy(steps = 5000, recorded = true), older).associateBy { it.dateKey }

        val chart = ActivityStepsHelper.chartDays(legacy, listOf(missing, measuredZero))

        assertEquals(mapOf(older.dateKey to older, measuredZero.dateKey to measuredZero), chart)
    }

    @Test
    fun dashboardWeekCountsMeasuredZeroButNotDeletedLegacySteps() {
        val today = java.time.LocalDate.parse("2026-03-24")
        val zero = GoalsCalendarDayDto("2026-03-24", steps = 0, steps_observed = true, steps_recorded = true)
        val deleted = GoalsCalendarDayDto("2026-03-23", steps = 0, steps_observed = false, steps_recorded = false)
        val stale = com.example.healtapp.data.network.dto.activity.ActivityDto(
            id = 1, user_id = 1, activity_type = "walk", source = "health_connect",
            start_time = "2026-03-23T00:01:00", end_time = "2026-03-23T23:59:00",
            duration_minutes = 60, steps = 5000,
        )
        val metric = com.example.healtapp.core.common.WeeklySummaryCalculator.compute(
            today = today, sleeps = emptyList(), hydrationHistory = emptyList(), activityHistory = listOf(stale),
            mealHistory = emptyList(), serverSteps = mapOf(zero.date to zero, deleted.date to deleted),
        ).metrics.single { it.key == "steps" }
        assertEquals(1, metric.daysLogged)
        assertTrue(metric.averageDisplay.startsWith("0"))
    }
}
