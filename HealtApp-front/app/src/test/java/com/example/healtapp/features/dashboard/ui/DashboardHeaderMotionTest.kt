package com.example.healtapp.features.dashboard.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardHeaderMotionTest {
    @Test
    fun collapseFractionClampsScrollToTheHeaderRange() {
        assertEquals(0f, DashboardHeaderMotion.collapseFraction(0, 180), 0.001f)
        assertEquals(0.5f, DashboardHeaderMotion.collapseFraction(90, 180), 0.001f)
        assertEquals(1f, DashboardHeaderMotion.collapseFraction(180, 180), 0.001f)
        assertEquals(1f, DashboardHeaderMotion.collapseFraction(420, 180), 0.001f)
    }
}
