package com.example.healtapp.features.profile.ui.components

import com.example.healtapp.data.preferences.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeightTrendDeltaTest {
    private fun entries(vararg weights: Float) = weights.mapIndexed { index, weight ->
        WeightEntry("2026-12-0${index + 1}", weight)
    }

    @Test
    fun tooFewEqualOrSubDisplayMeasurementsHideDelta() {
        assertNull(meaningfulWeightTrendDelta(emptyList()))
        assertNull(meaningfulWeightTrendDelta(entries(70f)))
        assertNull(meaningfulWeightTrendDelta(entries(70f, 70f)))
        assertNull(meaningfulWeightTrendDelta(entries(70f, 70.04f)))
        assertNull(meaningfulWeightTrendDelta(entries(70f, Float.NaN)))
    }

    @Test
    fun meaningfulChangePreservesDirectionAndThreshold() {
        assertEquals(0.5f, meaningfulWeightTrendDelta(entries(70f, 70.5f))!!, 0.0001f)
        assertEquals(-0.5f, meaningfulWeightTrendDelta(entries(70.5f, 70f))!!, 0.0001f)
        assertEquals(0.05f, meaningfulWeightTrendDelta(entries(63f, 63.05f))!!, 0.0001f)
    }
}
