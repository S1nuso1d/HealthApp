package com.example.healtapp.core.ui.seasonal

import kotlin.math.PI
import kotlin.math.cos

internal fun festiveShouldAnimate(
    enabled: Boolean,
    visible: Boolean,
    foreground: Boolean,
    motionEnabled: Boolean,
    animatedStyle: Boolean,
): Boolean = enabled && visible && foreground && motionEnabled && animatedStyle

internal fun festiveCycleMillis(wave: Boolean): Long = if (wave) 5200L else 3900L

internal fun festiveBrightness(elapsedMs: Long, index: Int, wave: Boolean): Float {
    val cycle = festiveCycleMillis(wave)
    val time = Math.floorMod(elapsedMs, cycle).toDouble() / cycle
    val phase = if (wave) -index * 0.13 else (Math.floorMod(index, 9) * 7 % 9) / 9.0
    return (0.81 + 0.18 * cos(2 * PI * (time + phase))).toFloat()
}

internal fun festiveBulbCount(widthDp: Float): Int =
    if (!widthDp.isFinite() || widthDp <= 0f) 0 else (widthDp / 31f).toInt().coerceIn(1, 20)

internal fun festiveLampColor(palette: List<Long>, index: Int): Long =
    if (palette.isEmpty()) 0xFFF9BD70 else palette[Math.floorMod(index, palette.size)]
