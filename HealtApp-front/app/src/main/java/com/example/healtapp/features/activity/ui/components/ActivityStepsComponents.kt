package com.example.healtapp.features.activity.ui.components

import com.example.healtapp.data.preferences.AccentMode
import com.example.healtapp.core.ui.theme.LocalAccentAppearance
import com.example.healtapp.core.ui.theme.accentOr
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import com.example.healtapp.features.activity.presentation.ActivityStepsHelper
import com.example.healtapp.data.network.dto.activity.ActivityDto
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.R
import com.example.healtapp.core.ui.theme.areaMoveColor
import com.example.healtapp.data.preferences.GentleMode
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.ProgressRing
import com.example.healtapp.core.ui.components.progressCelebrateEffect
import com.example.healtapp.core.ui.components.ShimmerBox
import com.example.healtapp.core.ui.theme.brandingGradient
import com.example.healtapp.core.ui.theme.cardHeaderGradient
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.core.ui.theme.iconTintColor
import com.example.healtapp.core.ui.theme.chartBarFillGradient
import com.example.healtapp.core.ui.theme.chartBarFillGradientSoft
import com.example.healtapp.core.ui.theme.chartBarGuideColor
import com.example.healtapp.core.ui.theme.chartSweepGradientWithSurface
import com.example.healtapp.core.ui.theme.themedCardBlue
import com.example.healtapp.features.activity.presentation.DaySteps
import com.example.healtapp.core.ui.components.WeeklyChart
import com.example.healtapp.core.ui.components.WeeklyPoint
import com.example.healtapp.data.preferences.ChartMetric
import kotlin.math.min

fun formatStepsCount(steps: Int): String =
    "%,d".format(steps).replace(',', '\u00A0')

@Composable
fun ActivityStepsHeroCard(
    stepsToday: Int,
    stepsGoal: Int,
    caloriesBurnedToday: Int,
    caloriesBurnGoal: Int,
    trainingMinutesToday: Int,
    trainingCaloriesToday: Int,
    healthConnectSteps: Int?,
    celebrateToken: Int = 0,
) {
    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()
    val remaining = (stepsGoal - stepsToday).coerceAtLeast(0)
    val goalReached = stepsToday >= stepsGoal && stepsGoal > 0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppCard(modifier = Modifier.progressCelebrateEffect(celebrateToken)) {
            val accent = areaMoveColor()
            val energyAccent = accentOr(lerp(accent, Color(0xFF009688), 0.45f))
            val steps by animateIntAsState(stepsToday, tween(450), label = "steps")
            val minutes by animateIntAsState(trainingMinutesToday, tween(450), label = "minutes")
            val calories by animateIntAsState(caloriesBurnedToday, tween(450), label = "calories")
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Активность сегодня", style = MaterialTheme.typography.titleMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ActivityDailyMetric("${formatStepsCount(steps)} шаг.", Icons.AutoMirrored.Filled.DirectionsWalk, accent)
                        ActivityDailyMetric("$minutes мин. тренировок", Icons.Filled.Timer, accent)
                        if (!gentle) ActivityDailyMetric("≈ $calories ккал", Icons.Filled.LocalFireDepartment, energyAccent)
                    }
                    ActivitySummaryRings(
                        stepsProgress = if (stepsGoal > 0) stepsToday / stepsGoal.toFloat() else null,
                        energyProgress = if (!gentle && caloriesBurnGoal > 0) caloriesBurnedToday / caloriesBurnGoal.toFloat() else null,
                        accent = accent,
                        energyAccent = energyAccent,
                    )
                }
                if (LocalAccentAppearance.current.mode == AccentMode.MONOCHROME &&
                    stepsGoal > 0 && !gentle && caloriesBurnGoal > 0
                ) {
                    Text(
                        text = "Кольца: снаружи — шаги, внутри — калории активности.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = when {
                        goalReached -> stringResource(R.string.steps_goal_done)
                        stepsGoal > 0 -> stringResource(R.string.steps_caption_left, formatStepsCount(remaining), formatStepsCount(stepsGoal))
                        else -> stringResource(R.string.steps_caption_nogoal)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        healthConnectSteps?.let { hc ->
            Text(
                text = "Health Connect: ${formatStepsCount(hc)} шагов",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ActivityDailyMetric(value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ActivitySummaryRings(stepsProgress: Float?, energyProgress: Float?, accent: Color, energyAccent: Color) {
    val steps by animateFloatAsState(stepsProgress?.coerceIn(0f, 1f) ?: 0f, tween(450), label = "stepsRing")
    val energy by animateFloatAsState(energyProgress?.coerceIn(0f, 1f) ?: 0f, tween(450), label = "energyRing")
    Canvas(Modifier.size(108.dp)) {
        val stroke = 8.dp.toPx()
        fun ring(inset: Float, color: Color, progress: Float) {
            val diameter = size.minDimension - 2 * inset - stroke
            val origin = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            val bounds = Size(diameter, diameter)
            val style = Stroke(stroke, cap = StrokeCap.Round)
            drawArc(color.copy(alpha = 0.18f), -90f, 360f, false, origin, bounds, style = style)
            if (progress > 0f) drawArc(color, -90f, progress * 360f, false, origin, bounds, style = style)
        }
        if (stepsProgress != null) ring(0f, accent, steps)
        if (energyProgress != null) ring(if (stepsProgress != null) 12.dp.toPx() else 0f, energyAccent, energy)
    }
}

@Composable
private fun ActivityMiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun StepsProgressRing(progress: Float, percent: Int) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val brush = Brush.sweepGradient(chartSweepGradientWithSurface(themedCardBlue()))
    Box(modifier = Modifier.size(116.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val arcSize = min(size.width, size.height) - stroke
            val topLeft = Offset((size.width - arcSize) / 2, (size.height - arcSize) / 2)
            val arc = Size(arcSize, arcSize)
            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                brush = brush,
                startAngle = 135f,
                sweepAngle = 270f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arc,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WeeklyStepsBarChart(
    days: List<DaySteps>,
    history: List<ActivityDto>,
    goal: Int,
    onEditGoal: () -> Unit,
    onSyncSteps: () -> Unit,
    syncEnabled: Boolean,
    onEditActivity: (ActivityDto) -> Unit,
    onDeleteActivity: (ActivityDto) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val stored = remember(history, days) {
        val grouped = history.filter { it.steps != null }.groupBy { ActivityStepsHelper.activityDateKey(it.start_time) }
        ActivityStepsHelper.chartDays(
            legacy = grouped.mapValues { (date, rows) -> DaySteps(date, "", ActivityStepsHelper.sumStepsForDate(rows, date), true) },
            resolvedDays = days,
        )
    }
    val earliest = (stored.keys + history.filter { !ActivityStepsHelper.isDailySteps(it) && it.duration_minutes > 0 }.map { ActivityStepsHelper.activityDateKey(it.start_time) }).mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.minOrNull() ?: today
    val firstMonday = earliest.minusDays((earliest.dayOfWeek.value - 1).toLong())
    val pageCount = (ChronoUnit.WEEKS.between(firstMonday, monday).coerceAtLeast(0) + 1).toInt()
    val pager = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    var calendarOpen by remember { mutableStateOf(false) }
    fun pointsForPage(page: Int): List<WeeklyPoint> = (0..6).map { offset ->
        val date = monday.minusWeeks(page.toLong()).plusDays(offset.toLong())
        val day = stored[date.toString()]
        val count = if (date.isAfter(today)) null else day?.steps
        WeeklyPoint(date.toString(), count?.toFloat(), count?.let(::formatShortSteps) ?: "—",
            count?.let { "Шаги · ${formatStepsCount(it)}" } ?: "Нет записи")
    }
    WeeklyChart(ChartMetric.STEPS, pointsForPage(pager.currentPage), goal.toFloat(), modifier,
        sleepPagerState = pager, sleepPagePoints = ::pointsForPage,
        headerAction = {
            IconButton(onClick = onSyncSteps, enabled = syncEnabled) {
                Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = "Синхронизировать шаги",
                    modifier = Modifier.size(18.dp),
                    tint = if (syncEnabled) areaMoveColor() else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                )
            }
            IconButton(onClick = { calendarOpen = true }) {
                Icon(Icons.Outlined.DateRange, "Выбрать неделю", modifier = Modifier.size(18.dp), tint = areaMoveColor())
            }
            IconButton(onClick = onEditGoal) {
                Icon(Icons.Outlined.Flag, "Изменить цель шагов", modifier = Modifier.size(18.dp), tint = areaMoveColor())
            }
        },
    ) { formatStepsCount(it.toInt()) }
    if (calendarOpen) {
        val grouped = history.filter { !ActivityStepsHelper.isDailySteps(it) && it.duration_minutes > 0 }.groupBy { ActivityStepsHelper.activityDateKey(it.start_time) }
        val initial = if (pager.currentPage == 0) today else monday.minusWeeks(pager.currentPage.toLong())
        com.example.healtapp.core.ui.components.ModuleHistoryCalendar(
            title = "Календарь активности", accent = areaMoveColor(), initialDate = initial,
            earliest = minOf(firstMonday, grouped.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.minOrNull() ?: today),
            hasRecords = { date -> stored.containsKey(date.toString()) || grouped.containsKey(date.toString()) },
            goalReached = { date -> goal > 0 && (stored[date.toString()]?.steps ?: 0) >= goal },
            onDismiss = { calendarOpen = false },
            onSelect = { date ->
                val selectedMonday = date.minusDays((date.dayOfWeek.value - 1).toLong())
                val page = ChronoUnit.WEEKS.between(selectedMonday, monday).toInt().coerceIn(0, pageCount - 1)
                scope.launch { pager.scrollToPage(page) }
            },
        ) { date ->
            val rows = grouped[date.toString()].orEmpty()
            val steps = stored[date.toString()]?.steps
            var expanded by remember(date) { mutableStateOf(false) }
            AppCard {
                Text("Шаги · ${steps?.let(::formatStepsCount) ?: "—"}", style = MaterialTheme.typography.titleMedium)
            }
            if (rows.isNotEmpty()) {
                AppCard {
                    Column {
                        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("Тренировки · ${rows.size}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Icon(if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                if (expanded) "Свернуть" else "Развернуть", tint = areaMoveColor())
                        }
                        androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { activity ->
                                    ActivityTrainingHistoryRow(activity = activity,
                                        onEdit = { calendarOpen = false; onEditActivity(activity) },
                                        onDelete = { calendarOpen = false; onDeleteActivity(activity) })
                                }
                            }
                        }
                    }
                }
            } else {
                Text("Нет тренировок", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun formatShortSteps(steps: Int): String = when {
    steps >= 1000 -> "%.1fк".format(steps / 1000f).replace('.', ',')
    else -> steps.toString()
}

@Composable
fun ActivityStepsSkeleton() {
    AppCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.45f).height(32.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.65f).height(14.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.5f).height(14.dp))
            }
            ShimmerBox(modifier = Modifier.size(108.dp), shape = RoundedCornerShape(54.dp))
        }
    }
}
