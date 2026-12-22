package com.example.healtapp.data.network.offline

import com.example.healtapp.data.preferences.PendingHydrationOp
import com.example.healtapp.data.preferences.PendingMealOp
import com.example.healtapp.data.preferences.holdForAgeReview
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class OfflineReplayAgeTest {
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val gson = Gson()

    @Test
    fun automaticReplayUsesConservativeTwelveDayCutoff() {
        assertFalse(requiresOfflineAgeReview(now, false, now))
        assertFalse(requiresOfflineAgeReview(now - 12 * day + 1, false, now))
        assertTrue(requiresOfflineAgeReview(now - 12 * day, false, now))
        assertTrue(requiresOfflineAgeReview(now - 14 * day, false, now))
        assertTrue(requiresOfflineAgeReview(now + 1, false, now))
        assertTrue(requiresOfflineAgeReview(null, false, now))
        assertTrue(requiresOfflineAgeReview(0L, false, now))
    }

    @Test
    fun persistedQuarantineCannotBeClearedByClockRollbackOrNewRetry() {
        val held = OfflineAction(path = "activity/", method = "POST", body = "{}", timestamp = now - 14 * day)
            .holdForAgeReview(now)
        val restored = gson.fromJson(gson.toJson(held), OfflineAction::class.java)
        assertTrue(restored.ageReviewRequired)
        assertTrue(requiresOfflineAgeReview(restored.timestamp, restored.ageReviewRequired, now - 10 * day))
        assertEquals(held.id, restored.id)
        assertEquals(held.body, restored.body)
        assertEquals(held.timestamp, restored.timestamp)
    }

    @Test
    fun genericLegacyTimestampIsUsedButTypedRecordTimeIsNotAnEnqueueTime() {
        val action = gson.fromJson("""{"id":"legacy-generic","path":"activity/","method":"POST","body":"{}","timestamp":$now}""", OfflineAction::class.java)
        val noTimestamp = gson.fromJson("""{"id":"legacy-unknown","path":"activity/","method":"POST","body":"{}"}""", OfflineAction::class.java)
        val water = gson.fromJson("""{"amountMl":250,"recordTime":"2026-03-01T10:00:00","id":"water"}""", PendingHydrationOp::class.java)
        val meal = gson.fromJson("""{"mealType":"lunch","name":"Fixture","mealTime":"2026-03-01T10:00:00","id":"meal"}""", PendingMealOp::class.java)
        assertFalse(action.holdForAgeReview(now).ageReviewRequired)
        assertTrue(noTimestamp.holdForAgeReview(now).ageReviewRequired)
        assertTrue(water.holdForAgeReview(now).ageReviewRequired)
        assertTrue(meal.holdForAgeReview(now).ageReviewRequired)
        assertEquals(water.recordTime, water.holdForAgeReview(now).recordTime)
        assertEquals(meal.mealTime, meal.holdForAgeReview(now).mealTime)
        assertFalse(water.copy(enqueuedAtMillis = now).holdForAgeReview(now).ageReviewRequired)
        assertFalse(meal.copy(enqueuedAtMillis = now).holdForAgeReview(now).ageReviewRequired)
    }
}
