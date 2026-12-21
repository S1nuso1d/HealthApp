package com.example.healtapp.features.sleep.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.toArgb
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.features.sleep.presentation.parseSleepTime
import com.example.healtapp.features.sleep.presentation.sleepInterval
import com.example.healtapp.features.sleep.presentation.sleepWakeDate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun SleepFormFields(
    sleepDate: String,
    sleepStart: String,
    sleepEnd: String,
    quality: String,
    isSaving: Boolean,
    onSleepDateChange: (String) -> Unit,
    onSleepStartChange: (String) -> Unit,
    onSleepEndChange: (String) -> Unit,
    onQualityChange: (String) -> Unit,
    onSaveClick: () -> Unit,
    onCancelClick: (() -> Unit)? = null,
    saveError: String? = null,
) {
    SleepDateSheetPicker(
        value = sleepWakeDate(sleepDate, sleepStart, sleepEnd),
        onValueChange = onSleepDateChange,
        enabled = !isSaving,
    )
    SleepTimeDial(
        enabled = !isSaving,
        sleepDate = sleepDate,
        sleepStart = sleepStart,
        sleepEnd = sleepEnd,
        onSleepStartChange = onSleepStartChange,
        onSleepEndChange = onSleepEndChange,
    )
    val qualityPercent = (quality.toIntOrNull() ?: 50).coerceIn(0, 100)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Качество сна",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$qualityPercent%",
            style = MaterialTheme.typography.titleMedium,
            color = areaSleepColor(),
        )
    }
    Slider(
        value = qualityPercent.toFloat(),
        onValueChange = { onQualityChange(it.roundToInt().coerceIn(0, 100).toString()) },
        valueRange = 0f..100f,
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth(),
        colors = SliderDefaults.colors(
            thumbColor = areaSleepColor(),
            activeTrackColor = areaSleepColor(),
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        ),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("0%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("100%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val issue = sleepInputIssue(sleepDate, sleepStart, sleepEnd, quality)
    if (issue != null) Text(issue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    if (saveError != null && saveError != issue) {
        Text(saveError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    if (onCancelClick == null) {
        AppButton(
            text = if (isSaving) "Сохранение…" else "Сохранить ночь",
            onClick = onSaveClick,
            enabled = !isSaving && issue == null,
        )
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 6.dp,
            border = androidx.compose.foundation.BorderStroke(
                1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onCancelClick,
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f).height(56.dp),
                ) {
                    Text("Отмена", color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isSaving) 0.38f else 1f))
                }
                Surface(
                    modifier = Modifier.size(width = 1.dp, height = 24.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                ) {}
                TextButton(
                    onClick = onSaveClick,
                    enabled = !isSaving && issue == null,
                    modifier = Modifier.weight(1f).height(56.dp),
                ) {
                    Text(
                        if (isSaving) "Сохранение…" else "Сохранить",
                        color = areaSleepColor().copy(alpha = if (isSaving || issue != null) 0.38f else 1f),
                    )
                }
            }
        }
    }
}

private val sleepTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

internal fun sleepInputIssue(day: String, start: String, end: String, quality: String): String? = when {
    parseSleepTime(start) == null || parseSleepTime(end) == null -> "Введите время в формате ЧЧ:ММ"
    start.trim() == end.trim() -> "Время засыпания и пробуждения должно отличаться"
    sleepInterval(day, start, end) == null -> "Проверьте дату. Пробуждение не может быть в будущем"
    quality.isNotBlank() && (quality.toIntOrNull() ?: -1) !in 0..100 -> "Укажите качество от 0 до 100"
    else -> null
}

@Composable
internal fun SleepTimeDial(
    sleepStart: String,
    sleepEnd: String,
    onSleepStartChange: (String) -> Unit,
    onSleepEndChange: (String) -> Unit,
    enabled: Boolean,
    sleepDate: String,
) {
    val haptic = LocalHapticFeedback.current
    val start by rememberUpdatedState(parseSleepTime(sleepStart)?.toSecondOfDay()?.div(60))
    val end by rememberUpdatedState(parseSleepTime(sleepEnd)?.toSecondOfDay()?.div(60))
    val changeStart by rememberUpdatedState(onSleepStartChange)
    val changeEnd by rememberUpdatedState(onSleepEndChange)
    val from = start
    val until = end
    val duration = if (from != null && until != null) (until - from + 1440) % 1440 else 0
    val sleep = areaSleepColor()
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val dialSize = minOf(maxWidth, 312.dp)
        Box(Modifier.size(dialSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().pointerInput(enabled, sleepDate) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = minOf(size.width, size.height) * 0.39f
                val bed = start ?: return@awaitEachGesture
                val rise = end ?: return@awaitEachGesture
                val d1 = down.position.distanceTo(pointForMinutes(center, bed, radius))
                val d2 = down.position.distanceTo(pointForMinutes(center, rise, radius))
                if (minOf(d1, d2) > 28.dp.toPx()) return@awaitEachGesture
                val movingStart = d1 < d2
                val date = runCatching { LocalDate.parse(sleepDate) }.getOrNull() ?: return@awaitEachGesture
                val absoluteRise = if (rise < bed) rise + 1440 else rise
                var last = if (movingStart) bed else absoluteRise
                var previousAngle = last % 1440
                var desired = last
                down.consume()
                while (true) {
                    val move = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!move.pressed || move.isConsumed) break
                    move.consume()
                    if (move.position.distanceTo(center) < radius / 2) continue
                    val angle = minutesForPoint(center, move.position)
                    val delta = (angle - previousAngle + 2160) % 1440 - 720
                    previousAngle = angle
                    val limit = ChronoUnit.MINUTES.between(date.atStartOfDay(), LocalDateTime.now()).coerceIn(-1L, 2879L).toInt()
                    val bounds = sleepDragBounds(bed, absoluteRise, movingStart, limit) ?: continue
                    desired = (desired + delta).coerceIn(bounds.first, bounds.last)
                    val next = desired
                    if (next != last) {
                        if (movingStart) changeStart((next % 1440).toClock()) else changeEnd((next % 1440).toClock())
                        if (next / 60 != last / 60) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        last = next
                    }
                }
            }
        }) {
            val radius = size.minDimension * 0.39f
            val scale = (size.minDimension / 312.dp.toPx()).coerceAtMost(1f)
            val stroke = Stroke(width = 28.dp.toPx() * scale, cap = StrokeCap.Round)
            drawCircle(track, radius, center, style = stroke)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = label.toArgb()
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = 12.dp.toPx()
            }
            for (tick in 0 until 144) {
                val minute = tick * 10
                val major = tick % 6 == 0
                val outer = pointForMinutes(center, minute, radius - 18.dp.toPx() * scale)
                val inner = pointForMinutes(center, minute, radius - (if (major) 24.dp else 21.dp).toPx() * scale)
                drawLine(label.copy(alpha = if (major) 0.65f else 0.25f), inner, outer, 1.dp.toPx())
                if (tick % 36 == 0) {
                    val pos = pointForMinutes(center, minute, radius - 34.dp.toPx() * scale)
                    drawIntoCanvas { it.nativeCanvas.drawText((minute / 60).toString(), pos.x, pos.y + 4.dp.toPx(), paint) }
                }
            }
            if (from != null && until != null) {
                if (duration > 0) drawArc(
                    sleep, from.toDialAngle(), duration / 4f, false,
                    Offset(center.x - radius, center.y - radius),
                    androidx.compose.ui.geometry.Size(radius * 2, radius * 2), style = stroke,
                )
                for (offset in 12 until duration - 11 step 12) {
                    val dot = pointForMinutes(center, (from + offset) % 1440, radius)
                    drawCircle(surface.copy(alpha = 0.8f), 1.4.dp.toPx() * scale, dot)
                }
                listOf(from, until).forEach { minute ->
                    val pos = pointForMinutes(center, minute, radius)
                    drawCircle(surface, 10.dp.toPx(), pos)
                    drawCircle(sleep, 7.dp.toPx(), pos)
                    drawCircle(surface, 3.dp.toPx(), pos)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Bedtime, contentDescription = "Засыпание", modifier = Modifier.size(18.dp), tint = label)
                Text(sleepStart, style = MaterialTheme.typography.headlineSmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = "Пробуждение", modifier = Modifier.size(18.dp), tint = label)
                Text(sleepEnd, style = MaterialTheme.typography.headlineSmall)
            }
        }
        }
    }
    Text(
        text = if (duration == 0) "Продолжительность сна: —" else "Продолжительность сна: ${duration / 60} ч. ${duration % 60} мин.",
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
        color = sleep,
    )
}

private fun Int.toClock(): String = LocalTime.of((this / 60) % 24, this % 60).format(sleepTimeFormatter)

private fun Int.toDialAngle(): Float = this / 1440f * 360f - 90f

private fun pointForMinutes(center: Offset, minutes: Int, radius: Float): Offset {
    val angle = Math.toRadians(minutes.toDialAngle().toDouble())
    return Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
}

private fun minutesForPoint(center: Offset, point: Offset): Int {
    val degrees = Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())) + 90.0
    val normalized = (degrees + 360.0) % 360.0
    return (normalized / 360.0 * 1440).roundToInt() % 1440
}

private fun Offset.distanceTo(other: Offset): Float = (this - other).getDistance()

// Absolute minutes from the selected bedtime date. Keep the opposite endpoint fixed.
internal fun sleepDragBounds(bed: Int, wake: Int, movingStart: Boolean, now: Int): IntRange? {
    val lower = if (movingStart) maxOf(0, wake - 1439) else bed + 1
    val upper = if (movingStart) minOf(1439, wake - 1, now) else minOf(bed + 1439, now)
    if (movingStart && wake > now) return null
    return if (lower <= upper) lower..upper else null
}
