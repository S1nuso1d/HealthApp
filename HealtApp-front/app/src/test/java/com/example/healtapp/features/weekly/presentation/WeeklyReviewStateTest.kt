package com.example.healtapp.features.weekly.presentation

import com.example.healtapp.data.network.dto.wellness.AIBriefDto
import com.example.healtapp.features.dashboard.presentation.WeeklySummaryUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class WeeklyReviewStateTest {
    @Test
    fun aiFailurePreservesDeterministicSummaryAndItsSuccessfulState() {
        val summary = WeeklySummaryUi(periodLabel = "2026-03-16 – 2026-03-22", metrics = emptyList())
        val original = WeeklyReviewUiState(isLoading = false, weeklySummary = summary)

        val state = original.withBriefResult(Result.failure(IOException()))

        assertEquals(summary, state.weeklySummary)
        assertFalse(state.isLoading)
        assertFalse(state.isBriefLoading)
        assertNull(state.brief)
        assertNotNull(state.briefUnavailable)
        assertNull(state.overviewUnavailable)
    }

    @Test
    fun aiSuccessRemainsSeparateFromMissingOverview() {
        val original = WeeklyReviewUiState(overviewUnavailable = "overview unavailable")
        val brief = AIBriefDto("Title", "Summary", emptyList(), "")

        val state = original.withBriefResult(Result.success(brief))

        assertEquals(brief, state.brief)
        assertNull(state.briefUnavailable)
        assertEquals(original.overviewUnavailable, state.overviewUnavailable)
    }
}
