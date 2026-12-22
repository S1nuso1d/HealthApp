package com.example.healtapp.features.activity.ui.components

import org.junit.Assert.*
import org.junit.Test

class WorkoutMapModeTest {
    @Test fun noConsentNeverStartsOnlineMap() {
        val p = validWorkoutPosition(55.75, 37.61)
        assertEquals(WorkoutMapMode.Local, workoutMapMode(false, false, p))
        assertEquals(WorkoutMapMode.Local, workoutMapMode(false, true, p))
        assertEquals(WorkoutMapMode.Local, workoutMapMode(false, false, null))
    }
    @Test fun onlyValidPositionAndOptInPermitOnline() {
        assertEquals(WorkoutMapMode.WaitingForGps, workoutMapMode(true, false, null))
        assertNull(validWorkoutPosition(Double.NaN, 0.0))
        assertNull(validWorkoutPosition(0.0, 181.0))
        val p = validWorkoutPosition(55.75, 37.61)
        assertEquals(WorkoutMapMode.Online, workoutMapMode(true, false, p))
        assertEquals(WorkoutMapMode.Unavailable, workoutMapMode(true, true, p))
        assertEquals(WorkoutMapMode.Unavailable, workoutMapMode(true, false, validWorkoutPosition(90.0, 0.0)))
    }
}