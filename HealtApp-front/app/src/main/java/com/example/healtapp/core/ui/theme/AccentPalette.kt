package com.example.healtapp.core.ui.theme

import kotlin.math.pow
import kotlin.math.roundToLong

/** Opaque sRGB colors encoded as Android ARGB longs. */
data class AccentPalette(
    val foreground: Long,
    val container: Long,
    val onContainer: Long,
    val onAccent: Long,
    val heroStart: Long,
    val heroEnd: Long,
    val onHero: Long,
    val heroMark: Long,
    val background: Long,
    val surface: Long,
    val surfaceVariant: Long,
    val onSurface: Long,
    val onSurfaceVariant: Long,
    val areaSleep: Long = foreground,
    val areaWater: Long = foreground,
    val areaMove: Long = foreground,
    val areaFood: Long = foreground,
)

private const val BLACK = 0xFF000000L
private const val WHITE = 0xFFFFFFFFL

fun deriveAccentPalette(seedArgb: Long, dark: Boolean, monochrome: Boolean = false): AccentPalette {
    val seed = if (monochrome) {
        if (dark) 0xFFCCCCCCL else 0xFF494949L
    } else BLACK or (seedArgb and 0xFFFFFFL)
    val background = if (dark) 0xFF141414L else if (monochrome) 0xFFF4F4F4L else 0xFFF6F4EFL
    val surface = if (dark) 0xFF1F1F1FL else WHITE
    val surfaceVariant = if (dark) 0xFF292929L else if (monochrome) 0xFFFAFAFAL else 0xFFFBFAF7L
    val onSurface = if (dark) 0xFFF1F1F1L else 0xFF202020L
    val onSurfaceVariant = if (dark) 0xFFB7B7B7L else 0xFF525252L
    val container = mixAccent(surface, seed, if (dark) 0.18 else 0.13)
    val foreground = fitContrast(seed, if (dark) WHITE else BLACK, 4.65, background, surface, surfaceVariant, container)
    val onAccent = if (accentContrast(foreground, WHITE) >= accentContrast(foreground, BLACK)) WHITE else BLACK
    val onContainer = fitContrast(if (dark) 0xFFEDEDEDL else 0xFF202020L, if (dark) WHITE else BLACK, 4.65, container)

    // Keep the decorative hero dark in both modes; white labels and the mark
    // retain contrast across both stops and never depend on the input luminance.
    val heroStart = fitContrast(mixAccent(0xFF454545L, seed, 0.70), BLACK, 6.4, WHITE)
    var heroEnd = fitContrast(mixAccent(0xFF1C1C1CL, seed, 0.48), BLACK, 6.4, WHITE)
    if (heroEnd == heroStart) heroEnd = mixAccent(heroStart, BLACK, 0.18)
    val heroMark = fitContrast(mixAccent(seed, WHITE, 0.68), WHITE, 3.2, heroStart, heroEnd)
    val palette = AccentPalette(foreground, container, onContainer, onAccent, heroStart, heroEnd, WHITE, heroMark,
        background, surface, surfaceVariant, onSurface, onSurfaceVariant)
    if (!monochrome) return palette
    // Keep distinct luminance for the four areas; icons and labels remain their primary identifier.
    return if (dark) {
        palette.copy(areaSleep = 0xFFE2E2E2L, areaWater = 0xFFCFCFCFL, areaMove = 0xFFBBBBBBL, areaFood = 0xFFADADADL)
    } else {
        palette.copy(areaSleep = 0xFF333333L, areaWater = 0xFF444444L, areaMove = 0xFF555555L, areaFood = 0xFF666666L)
    }
}

private fun fitContrast(color: Long, anchor: Long, threshold: Double, vararg backgrounds: Long): Long {
    for (adjustment in 0..100) {
        val candidate = mixAccent(color, anchor, adjustment / 100.0)
        if (backgrounds.all { accentContrast(candidate, it) >= threshold }) return candidate
    }
    return anchor
}

internal fun mixAccent(base: Long, tint: Long, fraction: Double): Long {
    var result = BLACK
    for (shift in intArrayOf(16, 8, 0)) {
        val a = (base shr shift) and 255L
        val b = (tint shr shift) and 255L
        result = result or ((a + (b - a) * fraction).roundToLong() shl shift)
    }
    return result
}

private fun accentLuminance(color: Long): Double {
    fun linear(shift: Int): Double {
        val value = ((color shr shift) and 255L) / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
}

internal fun accentContrast(a: Long, b: Long): Double {
    val first = accentLuminance(a)
    val second = accentLuminance(b)
    return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
}
