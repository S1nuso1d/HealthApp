package com.example.healtapp.features.activity.ui.components

import org.junit.Assert.*
import org.junit.Test

class WorkoutMapConsentTest {
    private val current = WorkoutMapConsentScope("https://qa.example/", 1, "login-a")

    @Test
    fun onlyExistingChoiceForTheExactLoginOwnerAndOriginCanAutoEnable() {
        val saved = WorkoutMapDecision(current, true)
        assertEquals(true, workoutMapDecision(current, saved))
        assertNull(workoutMapDecision(null, saved))
        assertNull(workoutMapDecision(current.copy(ownerId = 2), saved))
        assertNull(workoutMapDecision(current.copy(origin = "https://prod.example/"), saved))
        assertNull(workoutMapDecision(current.copy(generation = "login-b"), saved))
        assertNull(workoutMapDecision(current, null))
    }

    @Test
    fun savedDenialAndImmediateRevocationNeverAutoEnable() {
        assertEquals(false, workoutMapDecision(current, WorkoutMapDecision(current, false)))
        assertEquals(false, workoutMapDecision(current, WorkoutMapDecision(current, true), revoked = current))
    }

    @Test
    fun noTilesWithoutBothOptInAndLocationAndFailureFallsBack() {
        val qa = WorkoutMapPosition(48.8584, 2.2945)
        assertEquals(WorkoutMapMode.Local, workoutMapMode(onlineEnabled = false, failed = false, position = qa))
        assertEquals(WorkoutMapMode.WaitingForGps, workoutMapMode(onlineEnabled = true, failed = false, position = null))
        assertEquals(WorkoutMapMode.Unavailable, workoutMapMode(onlineEnabled = true, failed = true, position = qa))
        assertEquals(WorkoutMapMode.Online, workoutMapMode(onlineEnabled = true, failed = false, position = qa))
    }
}
