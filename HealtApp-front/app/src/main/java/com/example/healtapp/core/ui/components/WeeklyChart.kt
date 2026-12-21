package com.example.healtapp.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.core.ui.theme.*
import com.example.healtapp.data.preferences.ChartMetric
import com.example.healtapp.data.preferences.ChartStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal data class WeeklyPoint(val date: String, val value: Float?, val short: String, val detail: String)
private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", LocaleRu)
private val weekday = DateTimeFormatter.ofPattern("EE", LocaleRu)

@Composable
internal fun WeeklyChart(
    metric: ChartMetric,
    points: List<WeeklyPoint>,
    goal: Float,
    modifier: Modifier,
    format: (Float) -> String,
) {
    if (points.isEmpty()) return
    val style = LocalChartStyles.current[metric] ?: ChartStyle.BARS
    val accent = if (metric == ChartMetric.SLEEP) areaSleepColor() else areaMoveColor()
    val guide = chartBarGuideColor()
    val values = points.mapNotNull { it.value }
    val max = maxOf(goal, values.maxOrNull() ?: 0f, 1f) * 1.08f
    var choice by rememberSaveable(metric, points.last().date) { mutableStateOf<String?>(null) }
    val selected = points.firstOrNull { it.date == choice } ?: points.lastOrNull { it.value != null } ?: points.last()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            Text("Динамика за неделю", style = MaterialTheme.typography.titleMedium)
            val summary = listOfNotNull(
                if (values.isNotEmpty()) "Среднее · ${format(values.average().toFloat())}" else null,
                if (goal > 0) "Цель · ${format(goal)}" else null,
            )
            if (summary.isNotEmpty()) Text(summary.joinToString("   "), style = MaterialTheme.typography.bodySmall, color = muted)
            Box(Modifier.fillMaxWidth()) {
                Canvas(Modifier.matchParentSize().padding(top = 28.dp, bottom = 32.dp)) {
                    val cell = size.width / points.size
                    fun y(value: Float) = size.height * (1f - value / max)
                    if (goal > 0) drawLine(
                        guide, Offset(0f, y(goal)), Offset(size.width, y(goal)), 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
                    )
                    var previous: Offset? = null
                    points.forEachIndexed { index, point ->
                        val value = point.value
                        if (value == null) {
                            previous = null
                            return@forEachIndexed
                        }
                        val pos = Offset(cell * (index + 0.5f), y(value))
                        if (style == ChartStyle.BARS) {
                            drawRect(
                                accent.copy(alpha = if (point == selected) 1f else 0.58f),
                                Offset(pos.x - cell * 0.28f, pos.y), Size(cell * 0.56f, size.height - pos.y),
                            )
                        } else {
                            previous?.let { last ->
                                if (style == ChartStyle.AREA) {
                                    drawPath(Path().apply {
                                        moveTo(last.x, size.height)
                                        lineTo(last.x, last.y)
                                        lineTo(pos.x, pos.y)
                                        lineTo(pos.x, size.height)
                                        close()
                                    }, accent.copy(alpha = 0.17f))
                                }
                                drawLine(accent, last, pos, 2.dp.toPx(), StrokeCap.Round)
                            }
                            previous = pos
                            drawCircle(accent, if (point == selected) 5.dp.toPx() else 3.dp.toPx(), pos)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    points.forEach { point ->
                        val date = LocalDate.parse(point.date)
                        val active = point == selected
                        Column(
                            modifier = Modifier.weight(1f).height(184.dp)
                                .background(accent.copy(alpha = if (active) 0.09f else 0f), MaterialTheme.shapes.small)
                                .semantics { contentDescription = "${date.format(dayFormat)} · ${point.detail}" }
                                .selectable(selected = active, onClick = { choice = point.date })
                                .padding(vertical = Dimens.SpaceXs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(point.short, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
                            Text(date.format(weekday), style = MaterialTheme.typography.labelMedium, color = if (active) accent else muted)
                        }
                    }
                }
            }
            Text("${LocalDate.parse(selected.date).format(dayFormat)} · ${selected.detail}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
