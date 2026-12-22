package com.example.healtapp.core.ui.animation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMotionPreferenceTest {
    @Test
    fun onlyPositiveFiniteScalesEnableMotion() {
        assertFalse(isAnimationScaleEnabled(0f))
        assertFalse(isAnimationScaleEnabled(-1f))
        assertFalse(isAnimationScaleEnabled(Float.NaN))
        assertFalse(isAnimationScaleEnabled(Float.POSITIVE_INFINITY))
        assertTrue(isAnimationScaleEnabled(0.5f))
        assertTrue(isAnimationScaleEnabled(1f))
    }

    @Test
    fun reducedMotionDoesNotDelayContent() {
        assertEquals(0L, appearanceDelayMillis(180, motionEnabled = false))
        assertEquals(180L, appearanceDelayMillis(180, motionEnabled = true))
        assertEquals(180L, appearanceDelayMillis(10_000, motionEnabled = true))
        assertEquals(0L, appearanceDelayMillis(-20, motionEnabled = true))
    }
}
