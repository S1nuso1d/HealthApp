package com.example.healtapp.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*

/** A bounded numeric editor. Opening or cancelling never changes the form value. */
@Composable
fun NumericRingField(
    label: String,
    value: String,
    unit: String,
    min: Int,
    max: Int,
    scale: Int = 1,
    initial: Int,
    enabled: Boolean = true,
    step: Int = 1,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onValueChange: (String) -> Unit,
) {
    fun parse(text: String): Int? = text.replace(',', '.').toDoubleOrNull()
        ?.takeIf { it.isFinite() && it >= min.toDouble() / scale && it <= max.toDouble() / scale }
        ?.let { (it * scale).roundToInt() }
    fun format(ticks: Int): String = if (scale == 1) ticks.toString()
        else java.math.BigDecimal.valueOf(ticks.toLong()).divide(java.math.BigDecimal.valueOf(scale.toLong())).stripTrailingZeros().toPlainString()
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(if (value.isBlank()) "Указать" else "${value.replace('.', ',')} $unit", style = MaterialTheme.typography.titleMedium, color = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (!open) return
    var ticks by rememberSaveable { mutableIntStateOf(parse(value) ?: initial.coerceIn(min, max)) }
    var manual by rememberSaveable { mutableStateOf(value.isNotBlank() && parse(value) == null) }
    var input by rememberSaveable { mutableStateOf(value.ifBlank { format(ticks) }) }
    val candidate = if (manual) parse(input) else ticks
    val accent = accentColor
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = .10f)
    val surface = MaterialTheme.colorScheme.surface
    val haptic = LocalHapticFeedback.current
    Dialog(
        onDismissRequest = { open = false },
        properties = DialogProperties(decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.safeDrawingPadding().imePadding().padding(vertical = 8.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = surface,
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label, style = MaterialTheme.typography.titleLarge)
                if (manual) {
                    AppTextField(input, { input = it }, "$label ($unit)", keyboardType = if (scale == 1) KeyboardType.Number else KeyboardType.Decimal)
                    if (candidate == null) Text("${format(min)}–${format(max)} $unit", color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { candidate?.let { ticks = it }; manual = false }) { Text("Выбрать на кольце") }
                } else {
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(minOf(maxWidth, 264.dp)), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize().pointerInput(min, max, step) {
                                awaitEachGesture {
                                    val down = awaitFirstDown()
                                    val c = Offset(size.width / 2f, size.height / 2f)
                                    val r = minOf(size.width, size.height) * .39f
                                    if (abs((down.position - c).getDistance() - r) > 24.dp.toPx()) return@awaitEachGesture
                                    fun angle(p: Offset): Double = Math.toDegrees(atan2((p.y-c.y).toDouble(), (p.x-c.x).toDouble()))
                                    var previous = angle(down.position)
                                    var desired = ticks.toDouble()
                                    down.consume()
                                    while (true) {
                                        val move = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                        if (!move.pressed || move.isConsumed) break
                                        move.consume()
                                        if ((move.position-c).getDistance() < r/2) continue
                                        val nextAngle = angle(move.position)
                                        val delta = (nextAngle - previous + 540.0) % 360.0 - 180.0
                                        previous = nextAngle
                                        // Relative movement avoids jumps at the ends and permits precise adjustment.
                                        desired = (desired + delta * (max-min) / 270.0).coerceIn(min.toDouble(), max.toDouble())
                                        val next = (min + ((desired - min) / step).roundToInt() * step).coerceIn(min, max)
                                        if (next != ticks) {
                                            if (abs(next-ticks) >= 1) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            ticks = next
                                        }
                                    }
                                }
                            }) {
                                val r = size.minDimension * .39f
                                val stroke = Stroke(20.dp.toPx(), cap = StrokeCap.Round)
                                val top = Offset(center.x-r, center.y-r)
                                val bounds = Size(r*2, r*2)
                                val sweep = 270f * (ticks-min)/(max-min)
                                drawArc(track, 135f, 270f, false, top, bounds, style = stroke)
                                if (sweep > 0) drawArc(accent, 135f, sweep, false, top, bounds, style = stroke)
                                fun point(degrees: Float, radius: Float): Offset {
                                    val a = Math.toRadians(degrees.toDouble())
                                    return center + Offset(cos(a).toFloat()*radius, sin(a).toFloat()*radius)
                                }
                                for (i in 0..30) {
                                    val a = 135f + i*9f
                                    drawLine(track, point(a,r-15.dp.toPx()), point(a,r-21.dp.toPx()), 1.dp.toPx())
                                }
                                val thumb = point(135f+sweep,r)
                                drawCircle(surface, 8.dp.toPx(), thumb)
                                drawCircle(accent, 5.dp.toPx(), thumb)
                            }
                            TextButton(onClick = { input = format(ticks); manual = true }) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(format(ticks).replace('.', ','), style = MaterialTheme.typography.headlineLarge)
                                    Text(unit, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { ticks = (ticks-step).coerceAtLeast(min) }, enabled = ticks > min) { Text("−") }
                        TextButton(onClick = { input = format(ticks); manual = true }) { Text("Ввести") }
                        OutlinedButton(onClick = { ticks = (ticks+step).coerceAtMost(max) }, enabled = ticks < max) { Text("+") }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { open = false }, modifier = Modifier.weight(1f)) { Text("Отмена") }
                    Button(onClick = { candidate?.let { onValueChange(format(it)); open = false } }, enabled = candidate != null, modifier = Modifier.weight(1f)) { Text("Готово") }
                }
            }
        }
    }
}
