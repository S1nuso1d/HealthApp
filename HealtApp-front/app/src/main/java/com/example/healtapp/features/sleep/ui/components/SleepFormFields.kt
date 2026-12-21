package com.example.healtapp.features.sleep.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.toArgb
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.features.sleep.presentation.parseSleepTime
import com.example.healtapp.features.sleep.presentation.sleepInterval
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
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
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.DatePickerField
import com.example.healtapp.core.ui.theme.chipSelectedColor
import com.example.healtapp.core.ui.theme.themedCardLavender
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val qualityPresets = listOf(60, 70, 80, 90)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepFormFields(
    sleepDate: String,
    sleepStart: String,
    sleepEnd: String,
    quality: String,
    note: String,
    isSaving: Boolean,
    onSleepDateChange: (String) -> Unit,
    onSleepStartChange: (String) -> Unit,
    onSleepEndChange: (String) -> Unit,
    onQualityChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onSaveClick: () -> Unit,
) {
    DatePickerField(
        value = sleepDate,
        onValueChange = onSleepDateChange,
        label = "Дата засыпания",
    )
    SleepTimeDial(
        enabled = !isSaving,
        sleepStart = sleepStart,
        sleepEnd = sleepEnd,
        onSleepStartChange = onSleepStartChange,
        onSleepEndChange = onSleepEndChange,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppTextField(
            enabled = !isSaving,
            value = sleepStart,
            onValueChange = onSleepStartChange,
            label = "Засыпание",
            modifier = Modifier.weight(1f),
        )
        AppTextField(
            enabled = !isSaving,
            value = sleepEnd,
            onValueChange = onSleepEndChange,
            label = "Пробуждение",
            modifier = Modifier.weight(1f),
        )
    }

    Text(
        text = "Качество сна",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        qualityPresets.forEach { preset ->
            FilterChip(
                selected = quality == preset.toString(),
                onClick = { onQualityChange(preset.toString()) },
                label = { Text("$preset") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = chipSelectedColor(themedCardLavender()),
                ),
            )
        }
    }
    AppTextField(
        value = quality,
        onValueChange = onQualityChange,
        label = "Качество (0–100)",
    )
    AppTextField(
        value = note,
        onValueChange = onNoteChange,
        label = "Заметка (необязательно)",
    )
    val issue = sleepInputIssue(sleepDate, sleepStart, sleepEnd, quality)
    if (issue != null) Text(issue, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    AppButton(
        text = if (isSaving) "Сохранение…" else "Сохранить ночь",
        onClick = onSaveClick,
        enabled = !isSaving && issue == null,
    )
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
    val wake = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    val surface = MaterialTheme.colorScheme.surface
    Box(Modifier.fillMaxWidth().height(246.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown()
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = minOf(size.width, size.height) * 0.37f
                val bed = start ?: return@awaitEachGesture
                val rise = end ?: return@awaitEachGesture
                val d1 = down.position.distanceTo(pointForMinutes(center, bed, radius))
                val d2 = down.position.distanceTo(pointForMinutes(center, rise, radius))
                if (minOf(d1, d2) > 24.dp.toPx()) return@awaitEachGesture
                val movingStart = d1 < d2
                var last = if (movingStart) bed else rise
                down.consume()
                while (true) {
                    val move = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (!move.pressed || move.isConsumed) break
                    move.consume()
                    if (move.position.distanceTo(center) < radius / 2) continue
                    val next = minutesForPoint(center, move.position)
                    if (next != last) {
                        if (movingStart) changeStart(next.toClock()) else changeEnd(next.toClock())
                        if (next / 60 != last / 60) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        last = next
                    }
                }
            }
        }) {
            val radius = size.minDimension * 0.37f
            val stroke = Stroke(width = 13.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(track, radius, center, style = stroke)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = label.toArgb()
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = 12.dp.toPx()
            }
            for (hour in 0 until 24) {
                val tick = pointForMinutes(center, hour * 60, radius - 14.dp.toPx())
                drawCircle(label, if (hour % 6 == 0) 2.dp.toPx() else 1.dp.toPx(), tick)
                if (hour % 6 == 0) {
                    val pos = pointForMinutes(center, hour * 60, radius + 22.dp.toPx())
                    drawIntoCanvas { it.nativeCanvas.drawText(hour.toString(), pos.x, pos.y + 4.dp.toPx(), paint) }
                }
            }
            if (from != null && until != null) {
                if (duration > 0) drawArc(
                    sleep, from.toDialAngle(), duration / 4f, false,
                    Offset(center.x - radius, center.y - radius),
                    androidx.compose.ui.geometry.Size(radius * 2, radius * 2), style = stroke,
                )
                listOf(from to sleep, until to wake).forEach { (minute, color) ->
                    val pos = pointForMinutes(center, minute, radius)
                    drawCircle(surface, 14.dp.toPx(), pos)
                    drawCircle(color, 11.dp.toPx(), pos)
                    drawCircle(surface, 4.dp.toPx(), pos)
                }
            }
        }
        Text(
            text = if (duration == 0) "—" else "${duration / 60} ч\n${duration % 60} мин",
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
        )
    }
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
    return ((normalized / 360.0 * 96).roundToInt() * 15) % 1440
}

private fun Offset.distanceTo(other: Offset): Float = (this - other).getDistance()
