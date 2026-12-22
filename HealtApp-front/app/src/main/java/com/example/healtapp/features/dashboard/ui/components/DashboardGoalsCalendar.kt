package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import com.example.healtapp.data.preferences.AccentMode
import com.example.healtapp.core.ui.theme.LocalAccentAppearance
import com.example.healtapp.core.ui.theme.areaFoodColor
import com.example.healtapp.core.ui.theme.areaMoveColor
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.core.ui.theme.areaWaterColor
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect
import java.time.temporal.ChronoUnit
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.healtapp.features.dashboard.presentation.CalendarRecord
import com.example.healtapp.features.dashboard.presentation.CalendarRecords
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.data.network.dto.dashboard.GoalsCalendarDayDto
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private fun weekIntervalTitle(start: LocalDate, today: LocalDate): String {
    val end = start.plusDays(6)
    val monthDay = DateTimeFormatter.ofPattern("d MMMM", LocaleRu)
    val full = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)
    return when {
        start.year != end.year -> "${start.format(full)} – ${end.format(full)}"
        start.month == end.month -> "${start.dayOfMonth}–${end.format(monthDay)}" +
            if (end.year != today.year) " ${end.year}" else ""
        else -> "${start.format(monthDay)} – ${end.format(monthDay)}" +
            if (end.year != today.year) " ${end.year}" else ""
    }
}

private val dayDetailTitleFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)


@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun DashboardGoalsCalendarBlock(
    calorieTarget: Int,
    records: CalendarRecords,
    onSave: (CalendarRecord, List<String>) -> Unit,
    onShowWeek: (YearMonth) -> Unit,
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
    val byDate = remember(days) { days.associateBy { it.date } }
    // The server's nutrition_progress is energy burned, not food intake.
    fun intake(day: GoalsCalendarDayDto?): Float? {
        val kcal = day?.let { it.calories_consumed.takeIf { value -> value > 0 } ?: it.calories }
        return if (kcal != null && kcal > 0 && calorieTarget > 0) kcal / calorieTarget else null
    }
    val dayNumberColor = MaterialTheme.colorScheme.onSurface
    val mutedText = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.92f)
    var showMonth by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    var monday by rememberSaveable { mutableStateOf(thisMonday.toEpochDay()) }
    val weekStart = LocalDate.ofEpochDay(monday)
    fun showWeek(start: LocalDate) {
        monday = start.toEpochDay()
        onShowWeek(YearMonth.from(minOf(today, start.plusDays(6))))
    }
    val firstMonday = LocalDate.of(2020, 1, 1).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
    val weekCount = ChronoUnit.WEEKS.between(firstMonday, thisMonday).toInt() + 1

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            val title = when {
                showMonth -> "Календарь"
                weekStart == thisMonday -> "Эта неделя"
                else -> weekIntervalTitle(weekStart, today)
            }
            Crossfade(targetState = title, modifier = Modifier.weight(1f),
                animationSpec = tween(180), label = "weekTitle") { text ->
                Text(text, style = MaterialTheme.typography.titleLarge)
            }
            IconButton(onClick = {
                if (showMonth) {
                    val anchor = selectedDate ?: minOf(yearMonth.atEndOfMonth(), today)
                    showWeek(anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
                }
                showMonth = !showMonth
            }) {
                Icon(
                    Icons.Outlined.DateRange,
                    contentDescription = if (showMonth) "Показать неделю" else "Показать месяц",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        if (!cyclePhaseTitle.isNullOrBlank()) {
            Text(
                text = cyclePhaseTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        AppCard(quiet = true, contentPadding = if (showMonth) PaddingValues(Dimens.SpaceL) else PaddingValues(horizontal = 6.dp, vertical = Dimens.SpaceL)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (LocalAccentAppearance.current.mode == AccentMode.MONOCHROME) {
                    Text(
                        text = "Кольца снаружи внутрь: шаги, питание, вода, сон.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                if (!showMonth) {
                    val pagerState = rememberPagerState(
                        initialPage = ChronoUnit.WEEKS.between(firstMonday, weekStart)
                            .toInt().coerceIn(0, weekCount - 1),
                        pageCount = { weekCount },
                    )
                    LaunchedEffect(pagerState, firstMonday) {
                        snapshotFlow { pagerState.settledPage }.collect { page ->
                            val start = firstMonday.plusWeeks(page.toLong())
                            if (start.toEpochDay() != monday) showWeek(start)
                        }
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Dimens.RadiusS)),
                    ) { page ->
                        val pageStart = firstMonday.plusWeeks(page.toLong())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            (0L..6L).map { pageStart.plusDays(it) }.forEach { date ->
                                val dto = byDate[date.toString()]
                                WeekDayDot(
                                    date = date,
                                    dto = dto,
                                    foodProgress = intake(dto),
                                    selected = selectedDate == date,
                                    isToday = date == today,
                                    cycleMark = date == today && !cyclePhaseTitle.isNullOrBlank(),
                                    onClick = { onDayClick(date) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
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
                        IconButton(onClick = onPrevMonth, enabled = yearMonth > YearMonth.of(2020, 1)) {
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
                                        foodProgress = intake(dto),
                                        selected = selectedDate == date,
                                        dayNumberColor = if (date > today) mutedText.copy(alpha = 0.45f) else dayNumberColor,
                                        onClick = { onDayClick(date) },
                                        enabled = date <= today,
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
            if (isLoading && dto == null && records.rows.isEmpty()) {
                Text("Загружаем данные…", Modifier.padding(Dimens.SpaceL))
            } else if (dto != null || records.rows.isNotEmpty()) {
                GoalsDayDetailContent(date, dto ?: GoalsCalendarDayDto(date.toString()), records, onSave, onDismissDetail, intake(dto))
            } else {
                GoalsDayDetailEmpty(date = date, onClose = onDismissDetail)
            }
        }
    }
}

private fun calendarProgressDescription(day: GoalsCalendarDayDto?, foodProgress: Float?): String {
    if (day?.has_any_data != true) return "Нет данных о целях"
    val stepsRecorded = day.steps_recorded == true || day.steps_observed == true || day.steps > 0
    val progress = listOf(
        "Шаги" to day.activity_progress.takeIf { stepsRecorded },
        "Питание" to foodProgress?.takeIf { it > 0f },
        "Вода" to day.hydration_progress.takeIf { day.water_ml > 0 },
        "Сон" to day.sleep_progress.takeIf { day.sleep_hours > 0f },
    ).mapNotNull { (label, fraction) ->
        fraction?.takeIf { it.isFinite() }?.let {
            "$label: ${(it.coerceIn(0f, 1f) * 100).roundToInt()}% цели"
        }
    }
    return progress.joinToString(", ").ifEmpty { "Нет данных о целях" }
}

@Composable
private fun WeekDayDot(
    date: LocalDate,
    dto: GoalsCalendarDayDto?,
    foodProgress: Float?,
    selected: Boolean,
    isToday: Boolean,
    cycleMark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val future = date > LocalDate.now()
    val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, LocaleRu).take(2).replaceFirstChar { it.uppercase() }
    val fill by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
        animationSpec = tween(220), label = "dayFill",
    )
    val ring by animateColorAsState(
        if (selected || isToday) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else Color.Transparent,
        animationSpec = tween(220), label = "dayOutline",
    )
    val description = if (future) "Будущий день" else calendarProgressDescription(dto, foodProgress)
    Column(
        modifier = modifier.heightIn(min = Dimens.MinTouchTarget)
            .clickable(enabled = !future, onClick = onClick)
            .semantics { stateDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                future -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                date.dayOfWeek == DayOfWeek.SUNDAY -> MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(maxWidth.coerceAtMost(54.dp))
                    .clip(CircleShape)
                    .background(fill)
                    .border(1.5.dp, ring, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                WeekProgressRings(
                    sleep = dto?.sleep_progress,
                    water = dto?.hydration_progress,
                    steps = dto?.activity_progress,
                    food = foodProgress,
                    future = future,
                    modifier = Modifier.matchParentSize().padding(1.dp),
                )
                Text(
                    text = date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        date > LocalDate.now() -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                        selected -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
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

@Composable
private fun WeekProgressRings(
    sleep: Float?, water: Float?, steps: Float?, food: Float?, future: Boolean,
    modifier: Modifier = Modifier,
) {
    val sleepValue by animateFloatAsState(sleep?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f, tween(420), label = "sleepRing")
    val moveValue by animateFloatAsState(steps?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f, tween(420), label = "moveRing")
    val waterValue by animateFloatAsState(water?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f, tween(420), label = "waterRing")
    val foodValue by animateFloatAsState(food?.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f, tween(420), label = "foodRing")
    val metrics = listOf(moveValue to areaMoveColor(), foodValue to areaFoodColor(), waterValue to areaWaterColor(), sleepValue to areaSleepColor())
    Canvas(modifier) {
        val stroke = size.minDimension * 0.061f
        val gap = size.minDimension * 0.075f
        metrics.forEachIndexed { index, (progress, color) ->
            val radius = size.minDimension / 2f - stroke / 2f - index * gap
            if (radius > 0f) {
                drawCircle(color.copy(alpha = if (future) 0.07f else 0.17f), radius, center, style = Stroke(stroke))
                if (!future && progress > 0f) drawArc(
                    color, -90f, progress * 360f, false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GoalDayCell(
    day: Int,
    dto: GoalsCalendarDayDto?,
    foodProgress: Float?,
    selected: Boolean,
    dayNumberColor: Color,
    onClick: () -> Unit,
    enabled: Boolean,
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

    val description = if (enabled) calendarProgressDescription(dto, foodProgress) else "Будущий день"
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
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { stateDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (hasData) GoalProgressRings(
            dto?.sleep_progress, dto?.hydration_progress, dto?.activity_progress, foodProgress,
            hasData = true, compact = true, modifier = Modifier.matchParentSize(),
        )
        Text(
            text = day.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = dayNumberColor,
        )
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
    compact: Boolean = false,
) {
    val tracks = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (hasData) 0.32f else 0.18f)
    val metrics = listOf(
        steps to areaMoveColor(),
        nutrition to areaFoodColor(),
        water to areaWaterColor(),
        sleep to areaSleepColor(),
    )
    Canvas(modifier = modifier.padding(1.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeWidth = if (compact) size.minDimension * 0.033f else 2.2.dp.toPx()
        val ringGap = if (compact) size.minDimension * 0.048f else 3.2.dp.toPx()
        metrics.forEachIndexed { index, (rawProgress, color) ->
            val radius = size.minDimension / 2f - index * ringGap - strokeWidth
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
            text = if (date == LocalDate.now()) "Сегодня" else title,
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
    records: CalendarRecords,
    onSave: (CalendarRecord, List<String>) -> Unit,
    onClose: () -> Unit,
    foodProgress: Float?,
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (date == LocalDate.now()) "Сегодня" else title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )

        if (date == LocalDate.now()) Text(title, style = MaterialTheme.typography.bodyMedium, color = muted)
        if (!dto.has_any_data && records.rows.isEmpty()) {
            Text(
                text = "За этот день нет записей в сводке.",
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        } else {
            AppCard(quiet = true) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DaySummaryMetric("Сон", "${"%.1f".format(dto.sleep_hours)} ч", dto.sleep_progress, areaSleepColor(), Modifier.weight(1f))
                    DaySummaryMetric("Вода", "${dto.water_ml} мл", dto.hydration_progress, areaWaterColor(), Modifier.weight(1f))
                    DaySummaryMetric("Шаги", dto.steps.toString(), dto.activity_progress, areaMoveColor(), Modifier.weight(1f))
                }
            }
            if (burned > 0f) DetailMetricRow(
                label = "Сожжено",
                value = "${burned.toInt()} ккал",
                progress = dto.nutrition_progress,
                color = areaMoveColor(),
                valueColor = valueColor,
                mutedColor = muted,
            )
            if (consumed > 0f) DetailMetricRow(
                label = "Съедено",
                value = "${consumed.toInt()} ккал",
                progress = foodProgress ?: 0f,
                color = areaFoodColor(),
                valueColor = valueColor,
                mutedColor = muted,
            )
            if (dto.protein_g > 0f || dto.fat_g > 0f || dto.carbs_g > 0f) {
                Text(
                    text = "БЖУ: ${dto.protein_g.toInt()} / ${dto.fat_g.toInt()} / ${dto.carbs_g.toInt()} г",
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted,
                )
            }
            if (dto.meals.isNotEmpty() && records.rows.none { it.kind == com.example.healtapp.features.dashboard.presentation.Diary.MEAL }) {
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

        if (records.date == date) CalendarRecordEditor(records, onSave)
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
                modifier = Modifier.weight(1f),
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

@Composable
private fun DaySummaryMetric(label: String, value: String, progress: Float, color: Color, modifier: Modifier = Modifier) {
    val animated by androidx.compose.animation.core.animateFloatAsState(progress.coerceIn(0f, 1f), label = "dayProgress")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(50.dp)) {
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color.copy(alpha = 0.14f), radius = size.minDimension / 2 - stroke.width / 2, style = stroke)
                val inset = stroke.width / 2
                drawArc(color, -90f, animated * 360f, false, topLeft = Offset(inset, inset), size = androidx.compose.ui.geometry.Size(size.width - stroke.width, size.height - stroke.width), style = stroke)
            }
            Text("${(progress.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
