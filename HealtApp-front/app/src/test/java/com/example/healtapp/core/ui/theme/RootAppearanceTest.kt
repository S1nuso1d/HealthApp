package com.example.healtapp.core.ui.theme

import com.example.healtapp.data.preferences.RootAppearance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootAppearanceTest {
    @Test
    fun savedThemeOverridesOppositeSystemBeforeFirstFrame() {
        assertTrue(RootAppearance(themeMode = ThemeMode.DARK).isDark(systemIsDark = false))
        assertFalse(RootAppearance(themeMode = ThemeMode.LIGHT).isDark(systemIsDark = true))
    }

    @Test
    fun systemModeStillTracksSystemAppearance() {
        assertTrue(RootAppearance().isDark(systemIsDark = true))
        assertFalse(RootAppearance().isDark(systemIsDark = false))
    }
}
