package com.example.healtapp.data.preferences

import org.junit.Assert.*
import org.junit.Test

class SeasonalAppearanceTest {
    @Test
    fun newInstallAndUnknownEnumValuesFallBackWithDecorationsOff() {
        val defaults = SeasonalAppearance.fromStorage()
        assertFalse(defaults.enabled)
        assertEquals(SeasonalPalette.MULTICOLOR, defaults.palette)
        assertEquals(SeasonalMode.STEADY, defaults.mode)
        assertEquals(defaults, SeasonalAppearance.fromStorage(palette = "old_name", mode = "new_name"))
        assertTrue(SeasonalPalette.entries.all { it.argbColors.size >= 3 })
    }

    @Test
    fun masterSwitchDoesNotEraseIndividualPreferences() {
        val selected = SeasonalAppearance.fromStorage(
            enabled = false,
            palette = SeasonalPalette.COOL.name,
            mode = SeasonalMode.WAVE.name,
            hat = false,
            garland = true,
        )
        assertFalse(selected.enabled)
        assertEquals(SeasonalPalette.COOL, selected.palette)
        assertEquals(SeasonalMode.WAVE, selected.mode)
        assertFalse(selected.hat)
        assertTrue(selected.garland)
        assertEquals(selected.copy(enabled = true), SeasonalAppearance.fromStorage(
            enabled = true, palette = "COOL", mode = "WAVE", hat = false, garland = true,
        ))
    }
}
