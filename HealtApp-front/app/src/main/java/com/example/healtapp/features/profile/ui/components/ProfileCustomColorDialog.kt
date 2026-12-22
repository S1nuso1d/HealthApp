package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.healtapp.core.ui.theme.AccentHsv
import com.example.healtapp.core.ui.theme.accentArgbFromHsv
import com.example.healtapp.core.ui.theme.accentHsvFromArgb
import com.example.healtapp.data.preferences.AccentAppearance

@Composable
internal fun ProfileCustomColorDialog(
    appearance: AccentAppearance,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit,
) {
    val initial = remember(appearance.seedArgb) { accentHsvFromArgb(appearance.seedArgb) }
    var hue by rememberSaveable { mutableFloatStateOf(initial.hue) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial.saturation) }
    var brightness by rememberSaveable { mutableFloatStateOf(initial.value) }
    var applied by remember { mutableStateOf(false) }
    val draft = accentArgbFromHsv(AccentHsv(hue, saturation, brightness))
    val hueColor = Color(accentArgbFromHsv(AccentHsv(hue, 1f, 1f)))

    fun change(picked: AccentHsv) {
        hue = picked.hue
        saturation = picked.saturation
        brightness = picked.value
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().safeDrawingPadding().imePadding(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Свой цвет", style = MaterialTheme.typography.titleLarge)
                AccentPreview(appearance = appearance, draft = draft)
                SaturationSquare(hueColor, saturation, brightness) { nextS, nextV ->
                    change(AccentHsv(hue, nextS, nextV))
                }
                HueRail(hue) { change(AccentHsv(it, saturation, brightness)) }
                Button(
                    onClick = {
                        if (!applied) {
                            applied = true
                            onApply(draft)
                        }
                    },
                    enabled = !applied,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Применить")
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text("Отмена")
                }
            }
        }
    }
}

@Composable
private fun HueRail(hue: Float, onChange: (Float) -> Unit) {
    val hues = remember {
        (0..6).map { Color(accentArgbFromHsv(AccentHsv(it * 60f, 1f, 1f))) }
    }
    val latest = rememberUpdatedState(onChange)
    Canvas(
        Modifier.fillMaxWidth().height(48.dp).clip(MaterialTheme.shapes.medium)
            .semantics {
                contentDescription = "Оттенок"
                progressBarRangeInfo = ProgressBarRangeInfo(hue, 0f..360f)
                stateDescription = "${hue.roundToInt()}°"
                setProgress { value ->
                    latest.value(value.coerceIn(0f, 360f))
                    true
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val delta = when (event.key) {
                    Key.DirectionLeft, Key.DirectionDown -> -10f
                    Key.DirectionRight, Key.DirectionUp -> 10f
                    else -> return@onPreviewKeyEvent false
                }
                latest.value((hue + delta).coerceIn(0f, 360f))
                true
            }
            .focusable()
            .paletteGesture { x, _ -> latest.value(x * 360f) },
    ) {
        drawRect(Brush.horizontalGradient(hues))
        val r = 8.dp.toPx().coerceAtMost(size.minDimension / 2f)
        if (r > 0f) {
            val center = Offset(r + (size.width - 2f * r) * hue / 360f, size.height / 2f)
            drawCircle(Color.Black, r, center, style = Stroke(width = 3.dp.toPx()))
            drawCircle(Color.White, (r - 1.dp.toPx()).coerceAtLeast(0f), center, style = Stroke(width = 1.5.dp.toPx()))
        }
    }
}

@Composable
private fun SaturationSquare(color: Color, s: Float, v: Float, onChange: (Float, Float) -> Unit) {
    val latest = rememberUpdatedState(onChange)
    Canvas(
        Modifier.fillMaxWidth().height(116.dp).clip(MaterialTheme.shapes.medium)
            .semantics {
                contentDescription = "Поле цвета"
                stateDescription = "Насыщенность ${(s * 100).roundToInt()}%, яркость ${(v * 100).roundToInt()}%"
                customActions = listOf(
                    CustomAccessibilityAction("Увеличить насыщенность") { adjustPalette(s, v, 0.1f, 0f, latest.value) },
                    CustomAccessibilityAction("Уменьшить насыщенность") { adjustPalette(s, v, -0.1f, 0f, latest.value) },
                    CustomAccessibilityAction("Увеличить яркость") { adjustPalette(s, v, 0f, 0.1f, latest.value) },
                    CustomAccessibilityAction("Уменьшить яркость") { adjustPalette(s, v, 0f, -0.1f, latest.value) },
                )
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> adjustPalette(s, v, -0.1f, 0f, latest.value)
                    Key.DirectionRight -> adjustPalette(s, v, 0.1f, 0f, latest.value)
                    Key.DirectionDown -> adjustPalette(s, v, 0f, -0.1f, latest.value)
                    Key.DirectionUp -> adjustPalette(s, v, 0f, 0.1f, latest.value)
                    else -> false
                }
            }
            .focusable()
            .paletteGesture { x, y -> latest.value(x, 1f - y) },
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, color)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val radius = 7.dp.toPx().coerceAtMost(size.minDimension / 2f)
        if (radius > 0f) {
            val center = Offset(
                radius + (size.width - 2 * radius) * s,
                radius + (size.height - 2 * radius) * (1f - v),
            )
            drawCircle(Color.Black, radius, center, style = Stroke(width = 3.dp.toPx()))
            drawCircle(Color.White, (radius - 1.dp.toPx()).coerceAtLeast(0f), center, style = Stroke(width = 1.5.dp.toPx()))
        }
    }
}

/** Pointer input complements the accessible and keyboard controls on both surfaces. */
private fun Modifier.paletteGesture(onPick: (Float, Float) -> Unit): Modifier {
    fun pick(point: Offset, width: Int, height: Int) {
        if (width > 0 && height > 0) {
            onPick((point.x / width).coerceIn(0f, 1f), (point.y / height).coerceIn(0f, 1f))
        }
    }
    return pointerInput(Unit) {
        detectTapGestures { point -> pick(point, size.width, size.height) }
    }.pointerInput(Unit) {
        detectDragGestures(
            onDragStart = { point -> pick(point, size.width, size.height) },
            onDrag = { change, _ ->
                change.consume()
                pick(change.position, size.width, size.height)
            },
        )
    }
}

private fun adjustPalette(s: Float, v: Float, ds: Float, dv: Float, onChange: (Float, Float) -> Unit): Boolean {
    onChange((s + ds).coerceIn(0f, 1f), (v + dv).coerceIn(0f, 1f))
    return true
}
