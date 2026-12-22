package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.theme.ThemeMode
import com.example.healtapp.data.preferences.ChartStyle
import com.example.healtapp.data.preferences.ProfileLayoutStyle

@Composable
internal fun ProfileThemePreview(mode: ThemeMode) {
    val light = Color(0xFFF4F3EA)
    val dark = Color(0xFF202928)
    Canvas(Modifier.size(40.dp, 28.dp)) {
        fun sample(x: Float, width: Float, bg: Color, fg: Color) {
            block(bg, x, .03f, width, .94f)
            block(fg, x + width * .12f, .22f, width * .52f, .12f)
            block(fg.copy(alpha = .26f), x + width * .12f, .48f, width * .76f, .26f)
        }
        when (mode) {
            ThemeMode.LIGHT -> sample(0f, 1f, light, dark)
            ThemeMode.DARK -> sample(0f, 1f, dark, light)
            ThemeMode.SYSTEM -> {
                sample(0f, .48f, light, dark)
                sample(.52f, .48f, dark, light)
            }
        }
    }
}

@Composable
internal fun ProfileNavPreview(white: Boolean) {
    val background = if (white) Color(0xFFF8F8F5) else Color(0xFF111312)
    val foreground = if (white) Color(0xFF344544) else Color(0xFFE0EEEC)
    val border = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(44.dp, 26.dp)) {
        block(border, .0f, .24f, 1f, .60f)
        block(background, .03f, .28f, .94f, .52f)
        for (index in 0..3) {
            drawCircle(foreground, radius = size.height * .075f, center = Offset(size.width * (.14f + index * .15f), size.height * .54f))
        }
        block(foreground.copy(alpha = .25f), .68f, .36f, .23f, .34f)
        block(foreground, .72f, .49f, .13f, .10f)
    }
}

@Composable
internal fun ProfileChartPreview(style: ChartStyle) {
    val line = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(36.dp, 26.dp)) {
        val heights = listOf(.34f, .65f, .49f, .82f)
        if (style == ChartStyle.BARS) {
            heights.forEachIndexed { index, height ->
                block(line, .08f + index * .24f, .96f - height, .14f, height)
            }
        } else {
            val points = heights.mapIndexed { index, height ->
                Offset(size.width * (.06f + .29f * index), size.height * (.96f - height))
            }
            if (style == ChartStyle.AREA) {
                val area = Path().apply {
                    moveTo(points.first().x, size.height)
                    points.forEach { lineTo(it.x, it.y) }
                    lineTo(points.last().x, size.height)
                    close()
                }
                drawPath(area, line.copy(alpha = .25f))
            }
            points.zipWithNext().forEach { (from, to) ->
                drawLine(line, from, to, strokeWidth = 1.5.dp.toPx())
            }
        }
    }
}

@Composable
internal fun ProfileLayoutPreview(style: ProfileLayoutStyle) {
    val surface = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary.copy(alpha = .62f)
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f)
    Canvas(Modifier.size(54.dp, 62.dp)) {
        block(surface, 0f, 0f, 1f, 1f)
        val centered = style == ProfileLayoutStyle.HEALTH_CENTER
        drawCircle(accent, radius = size.width * .10f, center = Offset(size.width * (if (centered) .50f else .22f), size.height * .17f))
        if (centered) {
            block(muted, .30f, .30f, .40f, .06f)
            block(accent, .10f, .45f, .37f, .21f)
            block(muted, .53f, .45f, .37f, .21f)
            block(muted, .10f, .73f, .80f, .15f)
        } else {
            block(muted, .38f, .13f, .44f, .06f)
            block(muted, .38f, .22f, .30f, .05f)
            if (style == ProfileLayoutStyle.HYBRID) {
                repeat(3) { block(accent, .10f + it * .27f, .36f, .24f, .18f) }
                block(muted, .10f, .64f, .78f, .09f)
                block(muted, .10f, .81f, .67f, .08f)
            } else {
                repeat(4) { block(if (it == 0) accent else muted, .10f, .37f + it * .14f, .78f, .075f) }
            }
        }
    }
}

private fun DrawScope.block(color: Color, x: Float, y: Float, w: Float, h: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(size.width * x, size.height * y),
        size = Size(size.width * w, size.height * h),
        cornerRadius = CornerRadius(minOf(size.width * w, size.height * h) * .28f),
    )
}
