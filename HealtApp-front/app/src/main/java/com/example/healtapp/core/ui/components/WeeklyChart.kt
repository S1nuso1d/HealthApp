package com.example.healtapp.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.clickable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.material3.Surface
import kotlinx.coroutines.delay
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
import com.example.healtapp.core.ui.animation.appMotionEnabled
import com.example.healtapp.core.ui.theme.*
import com.example.healtapp.data.preferences.ChartMetric
import com.example.healtapp.data.preferences.ChartStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val LocalSleepChartDismiss = compositionLocalOf { 0 }

internal data class WeeklyPoint(val date: String, val value: Float?, val short: String, val detail: String)
private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", LocaleRu)
private val weekday = DateTimeFormatter.ofPattern("EE", LocaleRu)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WeeklyChart(
    metric: ChartMetric,
    points: List<WeeklyPoint>,
    goal: Float,
    modifier: Modifier,
    headerAction: (@Composable () -> Unit)? = null,
    chartGesture: Modifier = Modifier,
    scaleFloor: Float = 1f,
    controls: (@Composable () -> Unit)? = null,
    sleepPagerState: PagerState? = null,
    sleepPagePoints: ((Int) -> List<WeeklyPoint>)? = null,
    format: (Float) -> String,
) {
    if (points.isEmpty()) return
    val motionEnabled = appMotionEnabled()
    val values = points.mapNotNull { it.value }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            if (headerAction == null) {
                Text("Динамика за неделю", style = MaterialTheme.typography.titleMedium)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Динамика за неделю", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    headerAction()
                }
            }
            controls?.invoke()
            if (metric != ChartMetric.SLEEP) {
                val summary = listOfNotNull(
                    if (values.isNotEmpty()) "Среднее · ${format(values.average().toFloat())}" else null,
                    if (goal > 0) "Цель · ${format(goal)}" else null,
                )
                if (summary.isNotEmpty()) Text(summary.joinToString("   "), style = MaterialTheme.typography.bodySmall, color = muted)
            }
            if (sleepPagerState != null && sleepPagePoints != null) {
                HorizontalPager(state = sleepPagerState, reverseLayout = true, modifier = Modifier.fillMaxWidth()) { page ->
                    WeeklyChartBody(metric, sleepPagePoints(page), goal, Modifier, scaleFloor)
                }
            } else if (metric == ChartMetric.SLEEP && motionEnabled) {
                AnimatedContent(targetState = points, contentKey = { it.last().date },
                    transitionSpec = {
                        val direction = if (targetState.last().date < initialState.last().date) -1 else 1
                        slideInHorizontally(tween(280)) { it * direction } togetherWith
                            slideOutHorizontally(tween(280)) { -it * direction }
                    }, label = "sleep-week") { displayed ->
                    WeeklyChartBody(metric, displayed, goal, chartGesture, scaleFloor)
                }
            } else {
                WeeklyChartBody(metric, points, goal, chartGesture, scaleFloor)
            }
        }
    }
}

@Composable
private fun WeeklyChartBody(metric: ChartMetric, points: List<WeeklyPoint>, goal: Float, chartGesture: Modifier, scaleFloor: Float) {
    val motionEnabled = appMotionEnabled()
    val style = LocalChartStyles.current[metric] ?: ChartStyle.BARS
    val accent = if (metric == ChartMetric.SLEEP) areaSleepColor() else areaMoveColor()
    val guide = chartBarGuideColor()
    val values = points.mapNotNull { it.value }
    val max = maxOf(goal, values.maxOrNull() ?: 0f, scaleFloor, 1f) * 1.08f
    val fractions = points.map { point ->
        key(point.date) {
            val fraction = ((point.value ?: 0f) / max).coerceIn(0f, 1f)
            if (motionEnabled && (metric == ChartMetric.SLEEP || metric == ChartMetric.STEPS)) {
                animateFloatAsState(fraction, tween(380), label = "sleep-bar").value
            } else fraction
        }
    }
    var choice by rememberSaveable(metric, points.last().date) { mutableStateOf<String?>(null) }
    val compactBars = (metric == ChartMetric.SLEEP || metric == ChartMetric.STEPS) && style == ChartStyle.BARS
    val selected = points.firstOrNull { it.date == choice } ?: if (compactBars) null else points.lastOrNull { it.value != null } ?: points.last()
    val dismissSignal = LocalSleepChartDismiss.current
    LaunchedEffect(dismissSignal) { if (compactBars) choice = null }
    LaunchedEffect(choice, compactBars) {
        if (compactBars && choice != null) {
            delay(3500)
            choice = null
        }
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
            if (metric == ChartMetric.SLEEP || (metric == ChartMetric.STEPS && compactBars)) {
                val formatter = DateTimeFormatter.ofPattern("d MMM", LocaleRu)
                Text("${LocalDate.parse(points.first().date).format(formatter)} – ${LocalDate.parse(points.last().date).format(formatter)}",
                    Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Box(Modifier.fillMaxWidth().then(chartGesture)) {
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
                        val pos = Offset(cell * (index + 0.5f), size.height * (1f - fractions[index]))
                        if (style == ChartStyle.BARS) {
                            val barColor = accent.copy(alpha = if (point == selected) 1f else 0.58f)
                            val topLeft = Offset(pos.x - cell * 0.28f, pos.y)
                            val barSize = Size(cell * 0.56f, size.height - pos.y)
                            if (compactBars) {
                                val radius = minOf(3.dp.toPx(), barSize.width / 2f, barSize.height / 2f)
                                drawRoundRect(barColor, topLeft, barSize, CornerRadius(radius))
                            } else drawRect(barColor, topLeft, barSize)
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
                                .then(if (compactBars) Modifier else Modifier.selectable(selected = active, onClick = { choice = point.date }))
                                .padding(vertical = Dimens.SpaceXs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(point.short, style = MaterialTheme.typography.labelSmall, maxLines = 1, textAlign = TextAlign.Center)
                            Text(date.format(weekday), style = MaterialTheme.typography.labelMedium, color = if (active) accent else muted)
                        }
                    }
                }
                if (compactBars) {
                    Row(Modifier.matchParentSize().padding(top = 28.dp, bottom = 32.dp)) {
                        points.forEachIndexed { index, point ->
                            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                                val value = point.value
                                if (value != null && value > 0f) {
                                    Box(Modifier.width(maxWidth * 0.56f).height(maxHeight * fractions[index])
                                        .semantics { contentDescription = "${LocalDate.parse(point.date).format(dayFormat)} · ${point.detail}" }
                                        .clickable { choice = if (choice == point.date) null else point.date })
                                }
                            }
                        }
                    }
                    if (selected != null) {
                        Surface(
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 28.dp, start = 8.dp, end = 8.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 4.dp,
                        ) {
                            Text("${LocalDate.parse(selected.date).format(dayFormat)} · ${selected.detail}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (!compactBars && selected != null) {
                Text("${LocalDate.parse(selected.date).format(dayFormat)} · ${selected.detail}", style = MaterialTheme.typography.bodyMedium)
            }
    }
}
