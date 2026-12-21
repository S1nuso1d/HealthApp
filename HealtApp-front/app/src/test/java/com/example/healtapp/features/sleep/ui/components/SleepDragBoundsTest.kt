package com.example.healtapp.features.sleep.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepDragBoundsTest {
    @Test fun overnightWakeStopsAtCurrentMinute() {
        assertEquals(1381..1861, sleepDragBounds(1380, 1858, false, 1861))
    }
    @Test fun pastNightCanEndLaterThanCurrentClockTime() {
        assertEquals(1381..2819, sleepDragBounds(1380, 1858, false, 2879))
    }
    @Test fun futureBedHasNoValidWake() {
        assertNull(sleepDragBounds(1380, 1858, false, 421))
    }
    @Test fun bedtimeCannotMoveWakeToAnotherDate() {
        assertEquals(419..1439, sleepDragBounds(1380, 1858, true, 1861))
    }
    @Test fun zeroDurationIsNotAllowed() {
        assertEquals(601..601, sleepDragBounds(600, 601, false, 601))
    }
}
