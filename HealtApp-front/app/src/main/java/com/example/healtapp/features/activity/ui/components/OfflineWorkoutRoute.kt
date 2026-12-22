package com.example.healtapp.features.activity.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.healtapp.features.activity.live.GpsPoint
import kotlin.math.cos

/** Local preview, not a road map or a navigation coordinate. */
@Composable
internal fun OfflineWorkoutRoute(
    points: List<GpsPoint>,
    hasPosition: Boolean,
    headingDegrees: Float?,
    statusOverride: String? = null,
    modifier: Modifier = Modifier,
) {
    val localTrack = remember(points) {
        val origin = points.firstOrNull() ?: return@remember emptyList()
        val longitudeScale = cos(Math.toRadians(origin.lat)).coerceAtLeast(0.001)
        points.map {
            // Keep a short track continuous when crossing the 180° meridian.
            val relativeLongitude = (it.lon - origin.lon + 540.0) % 360.0 - 180.0
            Offset((relativeLongitude * longitudeScale).toFloat(), (origin.lat - it.lat).toFloat())
        }
    }
    val scheme = MaterialTheme.colorScheme
    val text = statusOverride ?: when {
        localTrack.size >= 2 -> "Схема маршрута · без карты"
        hasPosition -> "Онлайн-карта выключена · GPS доступен"
        else -> "Онлайн-карта выключена · ждём GPS"
    }
    Box(modifier.fillMaxSize().background(scheme.surfaceVariant)) {
        if (hasPosition) {
            Canvas(
                Modifier.fillMaxSize().semantics {
                    contentDescription = if (localTrack.size >= 2) "Схема записанного GPS-маршрута" else "GPS определён"
                },
            ) {
                // Place the route between the workout toolbar and bottom controls.
                val center = Offset(size.width / 2f, size.height * 0.39f)
                val displayPoints = if (localTrack.isEmpty()) {
                    listOf(center)
                } else {
                    val minX = localTrack.minOf { it.x }
                    val maxX = localTrack.maxOf { it.x }
                    val minY = localTrack.minOf { it.y }
                    val maxY = localTrack.maxOf { it.y }
                    val scale = minOf(
                        size.width * 0.76f / (maxX - minX).coerceAtLeast(0.00005f),
                        size.height * 0.31f / (maxY - minY).coerceAtLeast(0.00005f),
                    )
                    localTrack.map { point ->
                        Offset(
                            center.x + (point.x - (minX + maxX) / 2f) * scale,
                            center.y + (point.y - (minY + maxY) / 2f) * scale,
                        )
                    }
                }
                if (displayPoints.size >= 2) {
                    val route = Path().apply {
                        moveTo(displayPoints.first().x, displayPoints.first().y)
                        displayPoints.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(route, scheme.primary, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                val last = displayPoints.last()
                val radius = 8.dp.toPx()
                if (headingDegrees != null && headingDegrees.isFinite()) {
                    val arrow = Path().apply {
                        moveTo(last.x, last.y - radius)
                        lineTo(last.x + radius * 0.75f, last.y + radius)
                        lineTo(last.x, last.y + radius * 0.55f)
                        lineTo(last.x - radius * 0.75f, last.y + radius)
                        close()
                    }
                    rotate(headingDegrees, last) {
                        drawPath(arrow, scheme.primary)
                        drawPath(arrow, scheme.surface, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round))
                    }
                } else {
                    drawCircle(scheme.surface, radius, last)
                    drawCircle(scheme.primary, radius - 2.dp.toPx(), last)
                }
            }
        }
        WorkoutMapCaption(text, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
internal fun WorkoutMapCaption(text: String, modifier: Modifier = Modifier, attributionUrl: String? = null) {
    val uriHandler = LocalUriHandler.current
    Surface(
        modifier = modifier.statusBarsPadding().padding(top = 68.dp, start = 16.dp, end = 16.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            text = text,
            modifier = Modifier.then(
                if (attributionUrl != null) Modifier.clickable(onClickLabel = "Условия и авторство карты") {
                    runCatching { uriHandler.openUri(attributionUrl) }
                } else Modifier,
            ).padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
        )
    }
}
