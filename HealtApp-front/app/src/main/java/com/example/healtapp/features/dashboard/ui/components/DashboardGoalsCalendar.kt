package com.example.healtapp.features.dashboard.ui.components

import com.example.healtapp.core.ui.theme.areaFoodColor
import com.example.healtapp.core.ui.theme.areaMoveColor
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.core.ui.theme.areaWaterColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.data.network.dto.dashboard.GoalsCalendarDayDto
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val dayDetailTitleFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardGoalsCalendarBlock(
    yearMonth: YearMonth,
    days: List<GoalsCalendarDayDto>,
    isLoading: Boolean,
    selectedDate: LocalDate?,
    detailDate: LocalDate?,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    onDismissDetail: () -> Unit,
    cyclePhaseTitle: String? = null,
    modifier: Modifier = Modifier,
) {
    val currentMonth = YearMonth.now()
    val canGoNextMonth = yearMonth.isBefore(currentMonth)
    val monthTitle = yearMonth.month.getDisplayName(TextStyle.FULL_STANDALONE, LocaleRu)
        .replaceFirstChar { it.uppercase() }
    val byDate = days.associateBy { it.date }
    val dayNumberColor = MaterialTheme.colorScheme.onSurface
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f)
    var showMonth by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekDates = (0L..6L).map { weekStart.plusDays(it) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = "Эта неделя")
        if (!cyclePhaseTitle.isNullOrBlank()) {
            Text(
                text = cyclePhaseTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (showMonth) "$monthTitle ${yearMonth.year}" else "Пн–вс",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = dayNumberColor,
                    )
                    Text(
                        text = if (showMonth) "Неделя" else "Месяц",
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showMonth = !showMonth }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                if (!showMonth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        weekDates.forEach { date ->
                            val dto = byDate[date.toString()]
                            WeekDayDot(
                                date = date,
                                dto = dto,
                                selected = selectedDate == date,
                                isToday = date == today,
                                cycleMark = date == today && !cyclePhaseTitle.isNullOrBlank(),
                                onClick = { onDayClick(date) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    if (isLoading && days.isEmpty()) {
                        Text("Загрузка…", color = mutedText)
                    } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = onPrevMonth) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Предыдущий месяц")
                        }
                        Text(
                            text = "$monthTitle ${yearMonth.year}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = dayNumberColor,
                        )
                        IconButton(onClick = onNextMonth, enabled = canGoNextMonth) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Следующий месяц")
                        }
                    }
                    val firstOfMonth = yearMonth.atDay(1)
                    val startOffset = (firstOfMonth.dayOfWeek.value + 6) % 7
                    val daysInMonth = yearMonth.lengthOfMonth()
                    val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { label ->
                            Text(
                                text = label,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall,
                                color = mutedText,
                            )
                        }
                    }

                    for (week in 0 until totalCells / 7) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (dow in 0 until 7) {
                                val cell = week * 7 + dow
                                val dayNum = cell - startOffset + 1
                                if (dayNum in 1..daysInMonth) {
                                    val date = yearMonth.atDay(dayNum)
                                    val dto = byDate[date.toString()]
                                    GoalDayCell(
                                        day = dayNum,
                                        dto = dto,
                                        selected = selectedDate == date,
                                        dayNumberColor = dayNumberColor,
                                        onClick = { onDayClick(date) },
                                        onDoubleClick = { onDayClick(date) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Box(Modifier.weight(1f).aspectRatio(1f))
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    detailDate?.let { date ->
        val dto = byDate[date.toString()]
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissDetail,
            sheetState = sheetState,
        ) {
            if (dto != null) {
                GoalsDayDetailContent(date = date, dto = dto, onClose = onDismissDetail)
            } else {
                GoalsDayDetailEmpty(date = date, onClose = onDismissDetail)
            }
        }
    }
}

@Composable
private fun WeekDayDot(
    date: LocalDate,
    dto: GoalsCalendarDayDto?,
    selected: Boolean,
    isToday: Boolean,
    cycleMark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allMet = dto?.all_goals_met == true
    val hasData = dto?.has_any_data == true
    val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, LocaleRu).take(2).replaceFirstChar { it.uppercase() }
    val fill = when {
        allMet -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        hasData -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val ring = when {
        isToday -> MaterialTheme.colorScheme.primary
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        else -> Color.Transparent
    }
    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(fill)
                .border(1.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (allMet) Color.White else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (cycleMark) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GoalDayCell(
    day: Int,
    dto: GoalsCalendarDayDto?,
    selected: Boolean,
    dayNumberColor: Color,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasData = dto?.has_any_data == true
    val allMet = dto?.all_goals_met == true
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        allMet -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        hasData -> MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val bgColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        allMet -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        hasData -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
        else -> Color.Transparent
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(
                width = if (selected || hasData || allMet) 1.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(10.dp),
            )
            .combinedClickable(
                onClick = onClick,
                onDoubleClick = onDoubleClick,
            )
            .padding(horizontal = 2.dp, vertical = 4.dp),
    ) {
        GoalProgressRings(
            sleep = dto?.sleep_progress,
            water = dto?.hydration_progress,
            steps = dto?.activity_progress,
            nutrition = dto?.nutrition_progress,
            hasData = hasData,
            modifier = Modifier.matchParentSize(),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .matchParentSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = day.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = dayNumberColor,
            )
            GoalMetricsStrip(
                sleep = dto?.sleep_progress ?: 0f,
                water = dto?.hydration_progress ?: 0f,
                steps = dto?.activity_progress ?: 0f,
                burned = dto?.nutrition_progress ?: 0f,
                hasSleep = (dto?.sleep_hours ?: 0f) > 0f,
                hasWater = (dto?.water_ml ?: 0) > 0,
                hasSteps = (dto?.steps ?: 0) > 0,
                hasBurned = (dto?.calories_burned ?: 0f) > 0f,
            )
        }
        if (allMet) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun GoalProgressRings(
    sleep: Float?,
    water: Float?,
    steps: Float?,
    nutrition: Float?,
    hasData: Boolean,
    modifier: Modifier = Modifier,
) {
    val tracks = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasData) 0.32f else 0.18f)
    val metrics = listOf(
        sleep to areaSleepColor(),
        water to areaWaterColor(),
        steps to areaMoveColor(),
        nutrition to areaFoodColor(),
    )
    Canvas(modifier = modifier.padding(3.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeWidth = 2.2.dp.toPx()
        metrics.forEachIndexed { index, (rawProgress, color) ->
            val radius = size.minDimension / 2f - (index * 3.2.dp.toPx()) - strokeWidth
            if (radius <= 0f) return@forEachIndexed
            drawCircle(color = tracks, radius = radius, center = center, style = Stroke(strokeWidth, cap = StrokeCap.Round))
            rawProgress?.takeIf { it > 0f }?.let { progress ->
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = progress.coerceIn(0f, 1f) * 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
                    style = Stroke(strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
    }
}

private data class GoalMetricSegment(
    val progress: Float,
    val color: Color,
    val hasData: Boolean,
)

/** Четыре отдельные полоски под числом — не сливаются, как на дашборде. */
@Composable
private fun GoalMetricsStrip(
    sleep: Float,
    water: Float,
    steps: Float,
    burned: Float,
    hasSleep: Boolean,
    hasWater: Boolean,
    hasSteps: Boolean,
    hasBurned: Boolean,
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)
    val segments = listOf(
        GoalMetricSegment(sleep, areaSleepColor(), hasSleep),
        GoalMetricSegment(water, areaWaterColor(), hasWater),
        GoalMetricSegment(steps, areaMoveColor(), hasSteps),
        GoalMetricSegment(burned, areaFoodColor(), hasBurned),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 1.dp)
            .height(5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        segments.forEach { segment ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(trackColor),
            ) {
                if (segment.hasData) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(segment.progress.coerceIn(0.08f, 1f))
                            .clip(RoundedCornerShape(2.dp))
                            .background(segment.color),
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalsDayDetailEmpty(
    date: LocalDate,
    onClose: () -> Unit,
) {
    val title = date.format(dayDetailTitleFormatter)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "За этот день нет записей в сводке.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Закрыть",
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClose)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(vertical = 12.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GoalsDayDetailContent(
    date: LocalDate,
    dto: GoalsCalendarDayDto,
    onClose: () -> Unit,
) {
    val title = date.format(dayDetailTitleFormatter)
    val valueColor = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val burned = dto.calories_burned.takeIf { it > 0f } ?: 0f
    val consumed = dto.calories_consumed.takeIf { it > 0f }
        ?: dto.calories.takeIf { it > 0f }
        ?: 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )

        if (!dto.has_any_data) {
            Text(
                text = "За этот день нет записей в сводке.",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        } else {
            DetailMetricRow(
                label = "Сон",
                value = "${"%.1f".format(dto.sleep_hours)} ч",
                progress = dto.sleep_progress,
                color = areaSleepColor(),
                valueColor = valueColor,
                mutedColor = muted,
            )
            DetailMetricRow(
                label = "Вода",
                value = "${dto.water_ml} мл",
                progress = dto.hydration_progress,
                color = areaWaterColor(),
                valueColor = valueColor,
                mutedColor = muted,
            )
            DetailMetricRow(
                label = "Шаги",
                value = "%,d".format(dto.steps).replace(',', ' '),
                progress = dto.activity_progress,
                color = areaMoveColor(),
                valueColor = valueColor,
                mutedColor = muted,
            )
            DetailMetricRow(
                label = "Сожжено",
                value = "${burned.toInt()} ккал",
                progress = dto.nutrition_progress,
                color = areaFoodColor(),
                valueColor = valueColor,
                mutedColor = muted,
            )
            if (consumed > 0f) {
                Text(
                    text = "Съедено: ${consumed.toInt()} ккал",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
            if (dto.protein_g > 0f || dto.fat_g > 0f || dto.carbs_g > 0f) {
                Text(
                    text = "БЖУ: ${dto.protein_g.toInt()} / ${dto.fat_g.toInt()} / ${dto.carbs_g.toInt()} г",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
            if (dto.meals.isNotEmpty()) {
                Text(
                    text = "Приёмы пищи",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = valueColor,
                )
                dto.meals.forEach { meal ->
                    val typeRu = when (meal.meal_type.lowercase()) {
                        "breakfast" -> "Завтрак"
                        "lunch" -> "Обед"
                        "dinner" -> "Ужин"
                        "snack" -> "Перекус"
                        "drink" -> "Напиток"
                        else -> meal.meal_type
                    }
                    Text(
                        text = "$typeRu · ${meal.name} — ${meal.calories.toInt()} ккал",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
            }
            if (dto.all_goals_met) {
                Text(
                    text = "Все цели дня выполнены",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = "Закрыть",
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClose)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(vertical = 12.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DetailMetricRow(
    label: String,
    value: String,
    progress: Float,
    color: Color,
    valueColor: Color,
    mutedColor: Color,
) {
    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Column {
                    Text(
                        label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = valueColor,
                    )
                    Text(
                        value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedColor,
                    )
                }
            }
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = valueColor,
            )
        }
    }
}
