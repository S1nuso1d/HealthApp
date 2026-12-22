package com.example.healtapp.core.ui.theme

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class AccentColorPickerTest {
    @Test fun primariesAndColorWheelSectorsAreExact() {
        val wheel = listOf(
            0f to 0xFFFF0000L, 60f to 0xFFFFFF00L, 120f to 0xFF00FF00L,
            180f to 0xFF00FFFFL, 240f to 0xFF0000FFL, 300f to 0xFFFF00FFL,
        )
        for ((hue, argb) in wheel) {
            val hsv = AccentHsv(hue, 1f, 1f)
            assertEquals(hsv, accentHsvFromArgb(argb))
            assertEquals(argb, accentArgbFromHsv(hsv))
        }
        assertEquals(0xFFFF0000L, accentArgbFromHsv(AccentHsv(360f, 1f, 1f)))
    }

    @Test fun grayBlackWhiteAndInputAlphaAreStable() {
        for (byte in 0L..255L) {
            val rgb = (byte shl 16) or (byte shl 8) or byte
            val hsv = accentHsvFromArgb(0x12000000L or rgb)
            assertEquals(0f, hsv.hue, 0f)
            assertEquals(0f, hsv.saturation, 0f)
            assertEquals(byte / 255f, hsv.value, 0f)
            assertEquals(0xFF000000L or rgb, accentArgbFromHsv(hsv))
        }
    }

    @Test fun clampsComponentsWrapsHueAndSanitizesNonFiniteInputs() {
        assertEquals(0xFF0000FFL, accentArgbFromHsv(AccentHsv(-120f, 5f, 2f)))
        assertEquals(0xFFFFFF00L, accentArgbFromHsv(AccentHsv(420f, 1f, 1f)))
        assertEquals(0xFF808080L, accentArgbFromHsv(AccentHsv(120f, -0.5f, 0.5f)))
        assertEquals(0xFF000000L, accentArgbFromHsv(AccentHsv(0f, 1f, -2f)))
        assertEquals(0xFFFF0000L, accentArgbFromHsv(AccentHsv(Float.NaN, 1f, 1f)))
        assertEquals(0xFFFFFFFFL, accentArgbFromHsv(AccentHsv(Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, 1f)))
        assertEquals(0xFF000000L, accentArgbFromHsv(AccentHsv(45f, 1f, Float.POSITIVE_INFINITY)))
    }

    @Test fun representativeAndSeededRandomRgbRoundTripsExactly() {
        val random = Random(489)
        val samples = listOf(0x167D76L, 0xABC123L, 0x010000L, 0xFFFDFEL, 0x0080A0L)
            .plus(List(2_000) { random.nextLong(0x1000000L) })
        for (rgb in samples) {
            assertEquals(0xFF000000L or rgb, accentArgbFromHsv(accentHsvFromArgb(rgb)))
        }
    }
}
