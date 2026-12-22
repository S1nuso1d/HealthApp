package com.example.healtapp.core.ui.seasonal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.healtapp.core.ui.animation.appMotionEnabled
import com.example.healtapp.data.preferences.SeasonalAppearance
import com.example.healtapp.data.preferences.SeasonalMode

/** Decorative only. A scrolling host can pass visible=false when outside its viewport. */
@Composable
fun FestiveGarland(
    appearance: SeasonalAppearance,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    if (!appearance.enabled || !appearance.garland || !visible) return

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var foreground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            foreground = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val motion = appMotionEnabled()
    val animate = festiveShouldAnimate(true, visible, foreground, motion, appearance.mode != SeasonalMode.STEADY)
    val wave = appearance.mode == SeasonalMode.WAVE
    val elapsed = remember(animate, wave) { mutableLongStateOf(0L) }
    if (animate) {
        LaunchedEffect(lifecycle, wave) {
            val start = withFrameNanos { it }
            while (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                withFrameNanos { now ->
                    elapsed.longValue = (now - start).coerceAtLeast(0L) / 1_000_000L
                }
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val darkSurface = colors.surface.luminance() < 0.35f
    val wireColor = colors.onSurface.copy(alpha = if (darkSurface) 0.34f else 0.43f)
    val socketColor = colors.onSurface.copy(alpha = if (darkSurface) 0.58f else 0.64f)
    val outline = Color(0xFF17242C).copy(alpha = if (darkSurface) 0.58f else 0.50f)
    val palette = appearance.palette.argbColors

    Spacer(modifier.fillMaxWidth().height(30.dp).drawWithCache {
        val count = festiveBulbCount(size.width.toDp().value)
        val inset = minOf(8.dp.toPx(), size.width * 0.14f)
        val left = inset
        val available = (size.width - 2f * inset).coerceAtLeast(0f)
        val endpointY = size.height * 0.19f
        val bendY = size.height * 0.60f
        val bulbHeight = minOf(5.5.dp.toPx(), size.height * 0.22f, size.width * 0.42f)
        val bulbWidth = bulbHeight * 0.72f
        val wire = Path().apply {
            moveTo(left, endpointY)
            quadraticTo(size.width / 2f, bendY, left + available, endpointY)
        }
        val lamps = List(count) { index ->
            val t = (index + 0.5f) / count
            val y = endpointY + 2f * (bendY - endpointY) * t * (1f - t)
            Offset(left + t * available, y + bulbHeight * 0.76f)
        }
        val lampColors = List(count) { Color(festiveLampColor(palette, it)) }
        val stroke = Stroke(width = 1.15.dp.toPx(), cap = StrokeCap.Round)
        onDrawBehind {
            if (size.width <= 0f || bulbHeight <= 0f) return@onDrawBehind
            // Phase is read from the draw phase; frames never recompose or relayout the header.
            val time = if (animate) elapsed.longValue else 0L
            drawPath(wire, wireColor, style = stroke)
            lamps.forEachIndexed { index, center ->
                val color = lampColors[index]
                val light = if (animate) festiveBrightness(time, index, wave) else 0.88f
                drawCircle(color.copy(alpha = light * if (darkSurface) 0.15f else 0.10f),
                    radius = bulbHeight * 1.48f, center = center)
                drawCircle(color.copy(alpha = light * 0.19f), radius = bulbHeight * 0.99f, center = center)
                drawLine(socketColor, center.copy(y = center.y - bulbHeight * 0.74f),
                    center.copy(y = center.y - bulbHeight * 0.25f), strokeWidth = bulbWidth * 0.43f, cap = StrokeCap.Round)
                val topLeft = Offset(center.x - bulbWidth / 2f, center.y - bulbHeight / 2f)
                val bulbSize = Size(bulbWidth, bulbHeight)
                drawOval(outline, topLeft, bulbSize)
                val edge = minOf(0.55.dp.toPx(), bulbWidth * 0.18f)
                drawOval(color.copy(alpha = light), topLeft + Offset(edge, edge),
                    Size(bulbWidth - 2f * edge, bulbHeight - 2f * edge))
                drawCircle(Color.White.copy(alpha = light * 0.64f), radius = bulbWidth * 0.12f,
                    center = Offset(center.x - bulbWidth * 0.10f, center.y - bulbHeight * 0.18f))
            }
        }
    })
}

/** Place in an existing avatar/logo Box; this graphic has no interactions or semantic content. */
@Composable
fun SeasonalHat(appearance: SeasonalAppearance, modifier: Modifier = Modifier) {
    if (!appearance.enabled || !appearance.hat) return
    Canvas(modifier.size(width = 29.dp, height = 19.dp)) {
        val scale = minOf(size.width / 29f, size.height / 19f)
        if (scale <= 0f) return@Canvas
        val start = Offset((size.width - 29f * scale) / 2f, (size.height - 19f * scale) / 2f)
        // Center the brim (x = 9.7), leaving room for the pom-pom on the right.
        fun p(x: Float, y: Float) = Offset(start.x + (x + 4.8f) * scale, start.y + y * scale)
        val fabric = Path().apply {
            moveTo(p(3f, 14f).x, p(3f, 14f).y)
            cubicTo(p(3f, 9f).x, p(3f, 9f).y, p(6f, 4f).x, p(6f, 4f).y, p(11f, 3f).x, p(11f, 3f).y)
            cubicTo(p(16f, 1f).x, p(16f, 1f).y, p(19f, 3f).x, p(19f, 3f).y, p(21f, 7f).x, p(21f, 7f).y)
            cubicTo(p(18f, 5f).x, p(18f, 5f).y, p(15f, 6f).x, p(15f, 6f).y, p(16f, 13f).x, p(16f, 13f).y)
            lineTo(p(3f, 14f).x, p(3f, 14f).y)
            close()
        }
        val trim = Color(0xFFFFF8F3)
        val border = Color(0xFF622024)
        drawPath(fabric, Color(0xFFD52F41))
        drawPath(fabric, border, style = Stroke(width = 0.9f * scale, cap = StrokeCap.Round))
        val brim = Size(16f * scale, 4.5f * scale)
        val rounding = CornerRadius(2f * scale)
        drawRoundRect(border, p(1.7f, 12.8f), brim, rounding)
        drawRoundRect(trim, p(2.3f, 13.35f), Size(14.8f * scale, 3.4f * scale), rounding)
        drawCircle(border, radius = 2.85f * scale, center = p(21f, 7.45f))
        drawCircle(trim, radius = 2.25f * scale, center = p(21f, 7.45f))
    }
}
