package com.example.healtapp.features.activity.presentation

import com.example.healtapp.data.network.dto.activity.ActivityDto
import org.junit.Assert.assertEquals
import org.junit.Test

class ActivityRetentionTest {
    @Test
    fun nearbySessionsRemainDistinctAndDailySnapshotsDoNotAddUp() {
        fun record(id: Int, type: String, hour: Int, steps: Int? = null) = ActivityDto(
            id = id, user_id = 1, activity_type = type,
            start_time = "2026-12-01T$hour:00:00", end_time = "2026-12-01T$hour:30:00",
            duration_minutes = 30, steps = steps, source = "health_connect",
        )
        val history = listOf(
            record(1, "walk", 10, 800), record(2, "walk", 11, 1200),
            record(3, "run", 12), record(4, "run", 13),
        )
        assertEquals(1200, ActivityStepsHelper.sumStepsForDate(history, "2026-12-01"))
        assertEquals(listOf(3, 4), ActivityStepsHelper.trainingHistory(history).map { it.id })
        assertEquals(listOf(4, 3, 2, 1), ActivityStepsHelper.syncedFromHealthConnect(history).map { it.id })
    }
}
