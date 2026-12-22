package com.example.healtapp.core.ui.haptics

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Test

class AppHapticsSelectionTest {
    @Test fun onlyActualUserChangesEmitOneTick() {
        val events = mutableListOf<HapticFeedbackType>()
        val haptics = AppHaptics { events += it }
        haptics.tickOnSelectionChange(null, 3)
        haptics.tickOnSelectionChange(3, 3)
        haptics.tickOnSelectionChange(3, 4, fromInteraction = false)
        assertEquals(0, events.size)
        haptics.tickOnSelectionChange(3, 4)
        haptics.tickOnSelectionChange(4, 4)
        haptics.tickOnSelectionChange(4, 3)
        assertEquals(listOf(HapticFeedbackType.TextHandleMove, HapticFeedbackType.TextHandleMove), events)
    }
}