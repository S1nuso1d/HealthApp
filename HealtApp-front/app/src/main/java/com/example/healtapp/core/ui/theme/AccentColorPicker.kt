package com.example.healtapp.core.ui.theme

import kotlin.math.abs
import kotlin.math.roundToInt

/** Hue in degrees; saturation and value are fractions of one. */
data class AccentHsv(val hue: Float, val saturation: Float, val value: Float)

/** Treats the lower 24 bits as sRGB; achromatic colors use zero hue. */
fun accentHsvFromArgb(argb: Long): AccentHsv {
    val r = (argb shr 16 and 255L).toInt()
    val g = (argb shr 8 and 255L).toInt()
    val b = (argb and 255L).toInt()
    val brightest = maxOf(r, g, b)
    val delta = brightest - minOf(r, g, b)
    val value = brightest / 255f
    if (delta == 0) return AccentHsv(0f, 0f, value)
    val sector = when (brightest) {
        r -> (g - b).toDouble() / delta
        g -> 2.0 + (b - r).toDouble() / delta
        else -> 4.0 + (r - g).toDouble() / delta
    }
    return AccentHsv(wrappedHue(sector * 60.0).toFloat(), delta.toFloat() / brightest, value)
}

/** Wraps hue and clamps fractions. Nonfinite coordinates fall back to zero. */
fun accentArgbFromHsv(hsv: AccentHsv): Long {
    val sector = wrappedHue(hsv.hue.toDouble()) / 60.0
    val value = unit(hsv.value)
    val chroma = value * unit(hsv.saturation)
    val second = chroma * (1.0 - abs(sector % 2.0 - 1.0))
    val floor = value - chroma
    val (r, g, b) = when (sector.toInt()) {
        0 -> Triple(chroma, second, 0.0)
        1 -> Triple(second, chroma, 0.0)
        2 -> Triple(0.0, chroma, second)
        3 -> Triple(0.0, second, chroma)
        4 -> Triple(second, 0.0, chroma)
        else -> Triple(chroma, 0.0, second)
    }
    fun channel(component: Double) = ((component + floor) * 255).roundToInt().coerceIn(0, 255).toLong()
    return 0xFF000000L or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
}

private fun wrappedHue(degrees: Double): Double =
    if (degrees.isFinite()) ((degrees % 360.0) + 360.0) % 360.0 else 0.0

private fun unit(value: Float): Double =
    if (value.isFinite()) value.coerceIn(0f, 1f).toDouble() else 0.0
