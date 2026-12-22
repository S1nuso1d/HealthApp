package com.example.healtapp.core.ui.theme

import com.example.healtapp.data.preferences.AccentAppearance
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
}
