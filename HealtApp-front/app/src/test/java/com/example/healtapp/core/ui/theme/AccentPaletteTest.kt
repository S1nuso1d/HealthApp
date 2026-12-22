package com.example.healtapp.core.ui.theme

import com.example.healtapp.data.preferences.AccentAppearance
import com.example.healtapp.data.preferences.AccentMode
import org.junit.Assert.*
import org.junit.Test

class AccentPaletteTest {
    @Test fun storedHexIsCanonicalAndCorruptValueFallsBack() {
        assertEquals(AccentAppearance(), AccentAppearance.fromStorage(null, null))
        assertEquals(0xFF12ABCFL, AccentAppearance.parseHex("  #12abcf "))
        assertEquals("#12ABCF", AccentAppearance.fromStorage(true, "#12abcf").seedHex)
        assertTrue(AccentAppearance.fromStorage(true, "corrupt").enabled)
        assertEquals(AccentAppearance.DEFAULT_SEED_ARGB, AccentAppearance.fromStorage(true, "bad").seedArgb)
        for (invalid in listOf("", "#123", "#80112233", "#ABCDEG", "xyz")) assertNull(AccentAppearance.parseHex(invalid))
        assertEquals(0xFF112233L, AccentAppearance.parseHex("112233"))
    }

    @Test fun challengingSeedsMeetTextAndMarkContrastInBothModes() {
        val fixed = listOf(0xFFFFFFFFL, 0xFF000000L, 0xFF777777L, 0xFFFFFF00L, 0xFF00FF00L,
            0xFF0000FFL, 0xFFFF0000L, 0xFF167D76L)
        val grid = listOf(0L, 32L, 127L, 192L, 255L).flatMap { r ->
            listOf(0L, 64L, 128L, 255L).flatMap { g ->
                listOf(0L, 90L, 180L, 255L).map { b -> 0xFF000000L or (r shl 16) or (g shl 8) or b }
            }
        }
        for (dark in listOf(false, true)) for (seed in fixed + grid) {
            val p = deriveAccentPalette(seed, dark)
            for (background in listOf(p.surface, p.background, p.surfaceVariant, p.container)) {
                assertTrue("accent text on background: $seed/$dark", accentContrast(p.foreground, background) >= 4.5)
            }
            assertTrue(accentContrast(p.onAccent, p.foreground) >= 4.5)
            assertTrue(accentContrast(p.onSurface, p.background) >= 4.5)
            assertTrue(accentContrast(p.onSurface, p.surface) >= 4.5)
            assertTrue(accentContrast(p.onSurfaceVariant, p.surfaceVariant) >= 4.5)
            assertTrue(accentContrast(p.onContainer, p.container) >= 4.5)
            assertTrue(accentContrast(p.onHero, p.heroStart) >= 4.5)
            assertTrue(accentContrast(p.onHero, p.heroEnd) >= 4.5)
            assertTrue(accentContrast(p.heroMark, p.heroStart) >= 3.0)
            assertTrue(accentContrast(p.heroMark, p.heroEnd) >= 3.0)
        }
    }

    @Test fun grayscaleSeedsStayGrayscaleAndVariantsDiffer() {
        for (seed in listOf(0xFF000000L, 0xFF777777L, 0xFFFFFFFFL)) {
            for (dark in listOf(false, true)) {
                val p = deriveAccentPalette(seed, dark)
                listOf(p.foreground, p.container, p.heroStart, p.heroEnd).forEach {
                    assertEquals((it shr 16) and 255, (it shr 8) and 255)
                    assertEquals((it shr 8) and 255, it and 255)
                }
                assertNotEquals(p.heroStart, p.heroEnd)
            }
        }
        assertNotEquals(deriveAccentPalette(0xFF167D76, false).foreground, deriveAccentPalette(0xFF167D76, true).foreground)
    }
    @Test fun legacyAccentStorageAndInvalidFlagsPreserveMeaning() {
        assertEquals(AccentMode.CLASSIC, AccentAppearance.fromStorage(null, null).mode)
        assertEquals(AccentMode.CLASSIC, AccentAppearance.fromStorage(false, "#ABCDEF", true).mode)
        assertEquals(AccentMode.UNIFIED, AccentAppearance.fromStorage(true, "#ABCDEF").mode)
        assertEquals(AccentMode.UNIFIED, AccentAppearance.fromStorage(true, "BAD", false).mode)
        val mono = AccentAppearance.fromStorage(true, "#ABCDEF", true)
        assertEquals(AccentMode.MONOCHROME, mono.mode)
        assertEquals("#ABCDEF", mono.seedHex)
        assertEquals(AccentAppearance.DEFAULT_SEED_ARGB, AccentAppearance.fromStorage(true, "BAD", true).seedArgb)
    }

    @Test fun monoIgnoresSeedAndUsesOpaqueDistinctGraysWithContrast() {
        for (dark in listOf(false, true)) {
            val p = deriveAccentPalette(0xFFFF1200L, dark, monochrome = true)
            assertEquals(p, deriveAccentPalette(0xFF18CCEFL, dark, monochrome = true))
            val area = listOf(p.areaSleep, p.areaWater, p.areaMove, p.areaFood)
            assertEquals(4, area.toSet().size)
            val colors = area + listOf(p.foreground, p.onAccent, p.container, p.onContainer, p.background, p.surface,
                p.surfaceVariant, p.onSurface, p.onSurfaceVariant, p.heroStart, p.heroEnd, p.onHero, p.heroMark)
            colors.forEach { color ->
                assertEquals(255L, color ushr 24)
                assertEquals((color ushr 16) and 255L, (color ushr 8) and 255L)
                assertEquals((color ushr 8) and 255L, color and 255L)
            }
            for (shade in area) {
                for (background in listOf(p.background, p.surface, p.surfaceVariant, p.container)) {
                    assertTrue("area contrast $shade $background", accentContrast(shade, background) >= 4.5)
                }
                assertTrue(accentContrast(p.onAccent, shade) >= 4.5)
            }
            assertTrue(accentContrast(p.onContainer, p.container) >= 4.5)
            assertTrue(accentContrast(p.onHero, p.heroStart) >= 4.5)
            assertTrue(accentContrast(p.onHero, p.heroEnd) >= 4.5)
            assertTrue(accentContrast(p.heroMark, p.heroStart) >= 3)
            assertTrue(accentContrast(p.heroMark, p.heroEnd) >= 3)
            val unified = deriveAccentPalette(0xFF174EB0L, dark)
            assertEquals(unified.foreground, unified.areaSleep)
            assertEquals(unified.foreground, unified.areaFood)
        }
    }
    @Test fun customHexIsIndependentOfTheActivePreset() {
        val appearance = AccentAppearance.fromStorage(true, "#167D76", false, customHex = " #aB1234 ")
        assertEquals(AccentMode.UNIFIED, appearance.mode)
        assertEquals(0xFF167D76L, appearance.seedArgb)
        assertEquals(0xFFAB1234L, appearance.customSeedArgb)
        assertNull(AccentAppearance.fromStorage(true, "#167D76").customSeedArgb)
        assertNull(AccentAppearance.fromStorage(true, "#167D76", customHex = "bad").customSeedArgb)
        assertEquals(0xFFAB1234L, AccentAppearance.fromStorage(false, null, customHex = "#AB1234").customSeedArgb)
    }
}
