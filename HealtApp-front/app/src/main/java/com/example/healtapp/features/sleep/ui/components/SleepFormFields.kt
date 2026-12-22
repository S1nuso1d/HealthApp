package com.example.healtapp.features.sleep.ui.components

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.healtapp.features.sleep.presentation.sleepIntervalLabels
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
    var editingStart by remember { mutableStateOf<Boolean?>(null) }
    val haptic = LocalHapticFeedback.current
    val start by rememberUpdatedState(parseSleepTime(sleepStart)?.toSecondOfDay()?.div(60))
    val end by rememberUpdatedState(parseSleepTime(sleepEnd)?.toSecondOfDay()?.div(60))
    val changeStart by rememberUpdatedState(onSleepStartChange)
    val changeEnd by rememberUpdatedState(onSleepEndChange)
    val from = start
    val until = end
    val duration = if (from != null && until != null) (until - from + 1440) % 1440 else 0
    val interval = sleepIntervalLabels(sleepStart, sleepEnd, sleepDate, sleepWakeDate(sleepDate, sleepStart, sleepEnd))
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
                        if (next / 5 != last / 5) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
            Row(modifier = Modifier.clickable(enabled = enabled, onClickLabel = "Ввести время вручную") { editingStart = true }.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Bedtime, contentDescription = "Засыпание", modifier = Modifier.size(18.dp), tint = label)
                Text(interval.start, style = if (interval.start == sleepStart) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
            }
            Row(modifier = Modifier.clickable(enabled = enabled, onClickLabel = "Ввести время вручную") { editingStart = false }.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Schedule, contentDescription = "Пробуждение", modifier = Modifier.size(18.dp), tint = label)
                Text(interval.wake, style = if (interval.wake == sleepEnd) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium)
            }
        }
        }
    }
    editingStart?.let { isStart ->
        if (enabled) {
            val initial = parseSleepTime(if (isStart) sleepStart else sleepEnd)
            SleepTimeWheelSheet(
                title = if (isStart) "Время засыпания" else "Время пробуждения",
                initial = initial ?: LocalTime.MIDNIGHT,
                validate = { candidate -> sleepInputIssue(
                    sleepDate, if (isStart) candidate else sleepStart,
                    if (isStart) sleepEnd else candidate, "",
                ) },
                onDismiss = { editingStart = null },
                onConfirm = { candidate ->
                    if (isStart) onSleepStartChange(candidate) else onSleepEndChange(candidate)
                    editingStart = null
                },
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepTimeWheelSheet(
    title: String,
    initial: LocalTime,
    validate: (String) -> String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var hour by remember { mutableStateOf(initial.hour) }
    var minute by remember { mutableStateOf(initial.minute) }
    var hourMoving by remember { mutableStateOf(false) }
    var minuteMoving by remember { mutableStateOf(false) }
    val candidate = LocalTime.of(hour, minute).format(sleepTimeFormatter)
    val issue = validate(candidate)
    val accent = areaSleepColor()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SleepTimeWheel("Часы", 24, initial.hour, Modifier.weight(1f)) { value, moving ->
                    hour = value; hourMoving = moving
                }
                Text(":", style = MaterialTheme.typography.headlineMedium, color = accent)
                SleepTimeWheel("Минуты", 60, initial.minute, Modifier.weight(1f)) { value, moving ->
                    minute = value; minuteMoving = moving
                }
            }
            if (issue != null) Text(issue, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Отмена") }
                TextButton(onClick = { onConfirm(candidate) }, modifier = Modifier.weight(1f),
                    enabled = issue == null && !hourMoving && !minuteMoving) {
                    Text("Готово", color = if (issue == null && !hourMoving && !minuteMoving) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SleepTimeWheel(
    label: String,
    count: Int,
    initial: Int,
    modifier: Modifier,
    onSelection: (Int, Boolean) -> Unit,
) {
    val middle = (Int.MAX_VALUE / 2 / count) * count
    val initialIndex = middle + initial
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val centered by remember(state) {
        derivedStateOf {
            val layout = state.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
                ?: state.firstVisibleItemIndex
        }
    }
    val moving = state.isScrollInProgress
    val callback by rememberUpdatedState(onSelection)
    var previous by remember { mutableStateOf(initialIndex) }
    LaunchedEffect(centered, moving) {
        callback(centered % count, moving)
        if (centered != previous && moving) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        previous = centered
    }
    val rowHeight = 48.dp
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(
            state = state,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
            modifier = Modifier.fillMaxWidth().height(rowHeight * 5),
            contentPadding = PaddingValues(vertical = rowHeight * 2),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(Int.MAX_VALUE) { index ->
                val proximity by remember(state, index) {
                    derivedStateOf {
                        val layout = state.layoutInfo
                        val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                        val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                        if (item == null) 0f else (1f - abs(item.offset + item.size / 2f - center) /
                            (item.size.coerceAtLeast(1) * 2f)).coerceIn(0f, 1f)
                    }
                }
                TextButton(onClick = { scope.launch { state.animateScrollToItem(index) } },
                    modifier = Modifier.fillMaxWidth().height(rowHeight), contentPadding = PaddingValues(0.dp)) {
                    Text((index % count).toString().padStart(2, '0'),
                        modifier = Modifier.graphicsLayer {
                            scaleX = 0.72f + 0.28f * proximity
                            scaleY = scaleX
                            alpha = 0.35f + 0.65f * proximity
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = lerp(MaterialTheme.colorScheme.onSurfaceVariant, areaSleepColor(), proximity))
                }
            }
        }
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
