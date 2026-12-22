package com.example.healtapp.features.sleep.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.PagerState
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
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.example.healtapp.core.common.LocaleRu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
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
import com.example.healtapp.R
import com.example.healtapp.core.ui.design.AreaSummaryCard
import com.example.healtapp.core.ui.theme.areaSleepColor
import androidx.compose.ui.unit.sp
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.ShimmerBox
import com.example.healtapp.core.ui.theme.brandingGradient
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.contentSecondaryColor
import com.example.healtapp.core.ui.theme.iconTintColor
import com.example.healtapp.core.ui.theme.cardHeaderGradient
import com.example.healtapp.core.ui.theme.chartBarFillGradientSoft
import com.example.healtapp.core.ui.theme.chartBarGuideColor
import com.example.healtapp.core.ui.theme.chartSweepGradient
import com.example.healtapp.core.ui.theme.themedCardLavender
import com.example.healtapp.features.sleep.presentation.DaySleep
import com.example.healtapp.features.sleep.presentation.SleepRecordUi
import com.example.healtapp.features.sleep.presentation.intervalLabels
import com.example.healtapp.features.sleep.presentation.sleepDurationLabel
import com.example.healtapp.core.ui.components.WeeklyChart
import com.example.healtapp.core.ui.components.WeeklyPoint
import com.example.healtapp.data.preferences.ChartMetric
import com.example.healtapp.features.sleep.presentation.SleepHelper
import kotlin.math.roundToInt

@Composable
fun SleepHeroCard(
    todaySleepHours: Float,
    averageSleepHours: Float,
    targetSleepHours: Float,
    sleepQualityAverage: Int,
    consistencyPercent: Int,
) {
    val hasToday = todaySleepHours > 0f
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AreaSummaryCard(
            title = stringResource(R.string.sleep_today),
            value = if (hasToday) SleepHelper.formatHours(todaySleepHours) + " ч" else "—",
            caption = if (hasToday) {
                stringResource(
                    R.string.sleep_caption_avg,
                    SleepHelper.formatHours(averageSleepHours),
                    SleepHelper.formatHours(targetSleepHours),
                )
            } else {
                stringResource(R.string.sleep_caption_none)
            },
            accent = areaSleepColor(),
            progress = if (targetSleepHours > 0f) (todaySleepHours / targetSleepHours).coerceIn(0f, 1f) else null,
        )
    }
}

@Composable
private fun SleepProgressRing(
    progress: Float,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val brush = Brush.sweepGradient(chartSweepGradient())
    val trackColor = themedCardLavender().copy(alpha = 0.9f)
    Box(
        modifier = modifier.size(88.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val pad = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(pad, pad)
            drawArc(
                color = trackColor,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeeklySleepBarChart(
    today: LocalDate,
    pagerState: PagerState,
    goalHours: Float,
    modifier: Modifier = Modifier,
    records: List<SleepRecordUi> = emptyList(),
    onEditGoalInProfile: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
) {
    val recordsByDay = remember(records) { records.groupBy { SleepHelper.wakeDateKey(it.sleepEndIso) } }
    fun pointsForPage(page: Int): List<WeeklyPoint> {
        val end = today.minusWeeks(page.toLong())
        return (6 downTo 0).map { offset ->
            val date = end.minusDays(offset.toLong()).toString()
            val nightly = recordsByDay[date].orEmpty()
            val hours = SleepHelper.hoursForNight(nightly, date).takeIf { it > 0f }
            val detail = if (hours == null) "Нет записи" else buildString {
                append(sleepDurationLabel((hours * 60).roundToInt()))
                if (goalHours > 0f) append(" · ${(hours / goalHours * 100).toInt()}% цели")
                nightly.forEach {
                    val interval = it.intervalLabels()
                    append("\n${interval.start} – ${interval.wake}")
                    if (it.hasQuality) append(" · Качество ${it.qualityScore}/100")
                }
            }
            WeeklyPoint(date, hours, hours?.let(SleepHelper::formatHours) ?: "—", detail)
        }
    }
    WeeklyChart(ChartMetric.SLEEP, pointsForPage(pagerState.currentPage), goalHours, modifier,
        sleepPagerState = pagerState, sleepPagePoints = ::pointsForPage, headerAction = {
        IconButton(onClick = onOpenCalendar) {
            Icon(Icons.Outlined.DateRange, contentDescription = "Календарь сна", modifier = Modifier.size(18.dp), tint = areaSleepColor())
        }
        IconButton(onClick = onEditGoalInProfile) {
            Icon(Icons.Outlined.Flag, contentDescription = "Изменить цель сна в профиле", modifier = Modifier.size(18.dp), tint = areaSleepColor())
        }
    }) { "${SleepHelper.formatHours(it)} ч" }
}

@Composable
fun SleepScreenSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(168.dp))
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(156.dp))
    }
}
