package com.example.healtapp.features.sleep.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
            value = sleepStart,
            onValueChange = onSleepStartChange,
            label = "Засыпание",
            modifier = Modifier.weight(1f),
        )
        AppTextField(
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
    AppButton(
        text = if (isSaving) "Сохранение…" else "Сохранить ночь",
        onClick = onSaveClick,
        enabled = !isSaving,
    )
}

private val sleepTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun SleepTimeDial(
    sleepStart: String,
    sleepEnd: String,
    onSleepStartChange: (String) -> Unit,
    onSleepEndChange: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var activeHandle by remember { mutableStateOf<SleepHandle?>(null) }
    val startMinutes = sleepStart.toMinutes()
    val endMinutes = sleepEnd.toMinutes()
    val durationMinutes = ((endMinutes - startMinutes + 1440) % 1440).let { if (it == 0) 1440 else it }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .pointerInput(sleepStart, sleepEnd) {
                detectDragGestures(
                    onDragStart = { position ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val startPoint = pointForMinutes(center, startMinutes, 82f)
                        val endPoint = pointForMinutes(center, endMinutes, 82f)
                        activeHandle = if (position.distanceTo(startPoint) <= position.distanceTo(endPoint)) SleepHandle.Start else SleepHandle.End
                    },
                    onDrag = { change, _ ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val minutes = minutesForPoint(center, change.position)
                        when (activeHandle) {
                            SleepHandle.Start -> onSleepStartChange(minutes.toClock())
                            SleepHandle.End -> onSleepEndChange(minutes.toClock())
                            null -> Unit
                        }
                    },
                    onDragEnd = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeHandle = null
                    },
                    onDragCancel = { activeHandle = null },
                )
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.37f
        val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(color = Color(0xFFE7EAF2), radius = radius, center = center, style = stroke)
        drawArc(
            color = Color(0xFF8A96E8),
            startAngle = startMinutes.toDialAngle(),
            sweepAngle = durationMinutes / 1440f * 360f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
            style = stroke,
        )
        listOf(startMinutes to Color(0xFF5C6BC0), endMinutes to Color(0xFF26A69A)).forEach { (minutes, color) ->
            val point = pointForMinutes(center, minutes, radius)
            drawCircle(color = color, radius = 11.dp.toPx(), center = point)
            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = point)
        }
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.apply {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.DKGRAY
                textAlign = android.graphics.Paint.Align.CENTER
                textSize = 17.dp.toPx()
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            drawText("${durationMinutes / 60} ч ${durationMinutes % 60} мин", center.x, center.y + 6.dp.toPx(), paint)
            }
        }
    }
}

private enum class SleepHandle { Start, End }

private fun String.toMinutes(): Int = runCatching {
    LocalTime.parse(this, sleepTimeFormatter).let { it.hour * 60 + it.minute }
}.getOrDefault(0)

private fun Int.toClock(): String = LocalTime.of((this / 60) % 24, this % 60).format(sleepTimeFormatter)

private fun Int.toDialAngle(): Float = this / 1440f * 360f - 90f

private fun pointForMinutes(center: Offset, minutes: Int, radius: Float): Offset {
    val angle = Math.toRadians(minutes.toDialAngle().toDouble())
    return Offset(center.x + cos(angle).toFloat() * radius, center.y + sin(angle).toFloat() * radius)
}

private fun minutesForPoint(center: Offset, point: Offset): Int {
    val degrees = Math.toDegrees(atan2((point.y - center.y).toDouble(), (point.x - center.x).toDouble())) + 90.0
    val normalized = (degrees + 360.0) % 360.0
    return ((normalized / 360.0 * 1440.0).roundToInt() / 15 * 15) % 1440
}

private fun Offset.distanceTo(other: Offset): Float = (this - other).getDistance()
