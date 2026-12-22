package com.example.healtapp.core.ui.seasonal

import org.junit.Assert.*
import org.junit.Test

class FestiveAnimationTest {
    @Test fun motionOnlyRunsForVisibleResumedAnimatedDecoration() {
        assertTrue(festiveShouldAnimate(true, true, true, true, true))
        for (missing in 0..4) {
            val gates = (0..4).map { it != missing }
            assertFalse(festiveShouldAnimate(gates[0], gates[1], gates[2], gates[3], gates[4]))
        }
    }

    @Test fun brightnessIsSlowContinuousAndNeverTurnsOff() {
        for (wave in listOf(false, true)) for (index in 0..12) {
            val cycle = festiveCycleMillis(wave)
            assertTrue(cycle >= 3000)
            assertEquals(festiveBrightness(0, index, wave), festiveBrightness(cycle, index, wave), 0.0001f)
            for (ms in 0L..cycle step 16) {
                val value = festiveBrightness(ms, index, wave)
                assertTrue(value in 0.62f..1f)
                assertTrue(kotlin.math.abs(value - festiveBrightness(ms + 16, index, wave)) < 0.015f)
            }
        }
        assertNotEquals(festiveBrightness(200, 0, true), festiveBrightness(200, 1, true))
    }

    @Test fun layoutAndPaletteStayValidAtNarrowAndWideSizes() {
        assertEquals(0, festiveBulbCount(0f))
        assertEquals(1, festiveBulbCount(22f))
        assertTrue(festiveBulbCount(320f) > festiveBulbCount(160f))
        assertEquals(20, festiveBulbCount(100_000f))
        val colors = listOf(0xFFAABBCC, 0xFF112233)
        assertEquals(colors[1], festiveLampColor(colors, 3))
        assertEquals(colors[1], festiveLampColor(colors, -1))
        assertEquals(0xFFF9BD70, festiveLampColor(emptyList(), 0))
    }
}
