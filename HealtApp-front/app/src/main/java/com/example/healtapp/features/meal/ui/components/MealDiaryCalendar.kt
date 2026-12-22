package com.example.healtapp.features.meal.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.example.healtapp.features.nutrition.presentation.nutritionHistoryMayBeIncomplete
import com.example.healtapp.features.nutrition.presentation.nutritionMetricTotal
import com.example.healtapp.features.nutrition.presentation.nutritionRecordDate
import com.example.healtapp.features.nutrition.presentation.nutritionRecordTime
import com.example.healtapp.core.ui.theme.areaFoodColor
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.data.network.dto.meal.MealDto
import com.example.healtapp.data.preferences.MealSlotPhotoStore
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

private val dayTitleFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)

private val mealSlotLabels = listOf(
    "breakfast" to "Завтрак",
    "lunch" to "Обед",
    "snack" to "Перекус",
    "dinner" to "Ужин",
)

data class MealDayBucket(
    val date: LocalDate,
    val meals: List<MealDto>,
    val kcal: Int?,
    val protein: Float?,
    val fat: Float?,
    val carbs: Float?,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MealDiaryCalendar(
    meals: List<MealDto>,
    photoTick: Int,
    target: Int,
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    onEditDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var detailDate by remember { mutableStateOf<LocalDate?>(null) }

    val byDate = remember(meals) {
        meals.mapNotNull { meal -> nutritionRecordDate(meal.meal_time)?.let { it to meal } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (date, dayMeals) ->
                MealDayBucket(
                    date = date,
                    meals = dayMeals.sortedBy { nutritionRecordTime(it.meal_time) },
                    kcal = nutritionMetricTotal(dayMeals.map { it.calories })?.toInt(),
                    protein = nutritionMetricTotal(dayMeals.map { it.protein_g }),
                    fat = nutritionMetricTotal(dayMeals.map { it.fat_g }),
                    carbs = nutritionMetricTotal(dayMeals.map { it.carbs_g }),
                )
            }
    }

    val historyTimestamps = remember(meals) { meals.map { it.meal_time } }
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val firstMonday = LocalDate.of(2020, 1, 6)
    val weekCount = (ChronoUnit.WEEKS.between(firstMonday, weekStart).toInt() + 1).coerceAtLeast(1)
    val selectedWeek = ChronoUnit.WEEKS.between(firstMonday, selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
        .toInt().coerceIn(0, weekCount - 1)
    val pagerState = rememberPagerState(initialPage = selectedWeek, pageCount = { weekCount })
    LaunchedEffect(selectedWeek) {
        if (pagerState.currentPage != selectedWeek) pagerState.scrollToPage(selectedWeek)
    }
    val visibleWeek = firstMonday.plusWeeks(pagerState.settledPage.toLong())
    val visibleEnd = visibleWeek.plusDays(6)
    val dayMonth = DateTimeFormatter.ofPattern("d MMMM", LocaleRu)
    val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)
    val weekTitle = when {
        visibleWeek == weekStart -> "Эта неделя"
        visibleWeek.year != visibleEnd.year -> "${visibleWeek.format(fullDate)} – ${visibleEnd.format(fullDate)}"
        visibleWeek.month == visibleEnd.month -> "${visibleWeek.dayOfMonth}–${visibleEnd.format(dayMonth)}"
        else -> "${visibleWeek.format(dayMonth)} – ${visibleEnd.format(dayMonth)}"
    } + if (visibleWeek.year == visibleEnd.year && visibleWeek.year != today.year) " ${visibleWeek.year}" else ""
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {

        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = weekTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = {
                        detailDate = if (selectedDate in visibleWeek..visibleEnd) selectedDate else visibleWeek
                    }) {
                        Icon(Icons.Outlined.DateRange,
                            contentDescription = "Календарь питания",
                            tint = areaFoodColor(), modifier = Modifier.size(22.dp))
                    }
                }

                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
                        val pageStart = firstMonday.plusWeeks(page.toLong())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            (0L..6L).map { pageStart.plusDays(it) }.forEach { date ->
                                val bucket = byDate[date]
                                val hasPhoto = remember(date, photoTick) {
                                    MealSlotPhotoStore.photosForDate(context, date.toString()).isNotEmpty()
                                }
                                MealWeekDayCell(
                                    date = date,
                                    hasMeals = bucket != null,
                                    progress = if (target > 0 && !nutritionHistoryMayBeIncomplete(date, historyTimestamps))
                                        bucket?.kcal?.div(target.toFloat()) else null,
                                    hasPhoto = hasPhoto,
                                    isToday = date == today,
                                    selected = date == selectedDate,
                                    enabled = !date.isAfter(today),
                                    onClick = { onSelectDate(date) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

            }
        }
    }

    detailDate?.let { initial ->
        com.example.healtapp.core.ui.components.ModuleHistoryCalendar(
            title = "Календарь питания", accent = areaFoodColor(), initialDate = initial,
            earliest = minOf(initial, firstMonday),
            hasRecords = { date -> byDate.containsKey(date) || MealSlotPhotoStore.photosForDate(context, date.toString()).isNotEmpty() },
            goalReached = { date -> target > 0 && !nutritionHistoryMayBeIncomplete(date, historyTimestamps) && (byDate[date]?.kcal ?: 0) >= target },
            onDismiss = { detailDate = null },
        ) { date ->
            val photos = remember(date, photoTick) { MealSlotPhotoStore.photosForDate(context, date.toString()) }
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(16.dp),
                color = areaFoodColor().copy(alpha = .045f),
                border = androidx.compose.foundation.BorderStroke(1.dp, areaFoodColor().copy(alpha = .12f)),
            ) { MealDayDetailSheet(
                    date = date,
                    bucket = byDate[date],
                    photos = photos,
                    incomplete = nutritionHistoryMayBeIncomplete(date, historyTimestamps),
                    onEditDay = { detailDate = null; onEditDate(date) },
                    onClose = { detailDate = null },
                ) }
        }
    }
}

@Composable
private fun MealDayRing(progress: Float?, modifier: Modifier) {
    if (progress == null) return
    val color = com.example.healtapp.core.ui.theme.areaFoodColor()
    androidx.compose.foundation.Canvas(modifier.padding(2.dp)) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawCircle(color.copy(alpha = 0.15f), style = stroke)
        drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, style = stroke)
    }
}

@Composable
private fun MealWeekDayCell(
    date: LocalDate,
    hasMeals: Boolean,
    progress: Float?,
    hasPhoto: Boolean,
    isToday: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, LocaleRu)
        .take(2)
        .replaceFirstChar { it.uppercase() }
    val fill = when {
        selected -> areaFoodColor().copy(alpha = 0.25f)
        hasMeals -> areaFoodColor().copy(alpha = 0.13f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    Column(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick).semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(fill)
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (isToday || selected) areaFoodColor() else Color.Transparent,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            MealDayRing(progress, Modifier.matchParentSize())
            Text(
                text = date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        if (hasPhoto) {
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
private fun MealMonthDayCell(
    day: Int,
    hasMeals: Boolean,
    progress: Float?,
    hasPhoto: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    hasMeals -> com.example.healtapp.core.ui.theme.areaFoodColor().copy(alpha = 0.13f)
                    else -> Color.Transparent
                },
            )
            .border(
                width = if (isToday) 1.5.dp else 0.dp,
                color = if (isToday) com.example.healtapp.core.ui.theme.areaFoodColor() else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MealDayRing(progress, Modifier.matchParentSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = day.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (hasMeals) FontWeight.Bold else FontWeight.Medium,
            )
            if (hasPhoto) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary),
                )
            }
        }
    }
}

@Composable
private fun MealDayDetailSheet(
    date: LocalDate,
    bucket: MealDayBucket?,
    photos: Map<String, String>,
    incomplete: Boolean,
    onEditDay: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onEditDay, modifier = Modifier.align(Alignment.End)) {
            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Text("Редактировать день", modifier = Modifier.padding(start = 6.dp))
        }
        if (incomplete) {
            Text("За эту дату загружена не вся история.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (bucket == null && photos.isEmpty() && !incomplete) {
            Text(
                text = "За этот день пока нет записей и фото.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (bucket != null) {
                if (!incomplete) Text(
                    text = "${bucket.kcal ?: "—"} ккал · Б ${bucket.protein?.toInt() ?: "—"} / Ж ${bucket.fat?.toInt() ?: "—"} / У ${bucket.carbs?.toInt() ?: "—"} г",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                mealSlotLabels.forEach { (api, title) ->
                    val slotMeals = bucket.meals.filter { it.meal_type.equals(api, ignoreCase = true) }
                    val photo = photos[api]
                    if (slotMeals.isEmpty() && photo == null) return@forEach
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (photo != null) {
                            AsyncImage(
                                model = photo,
                                contentDescription = "Фото $title",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop,
                            )
                        }
                        slotMeals.forEach { meal ->
                            MealDayPreviewRow(meal)
                        }
                    }
                }
                val other = bucket.meals.filter { m ->
                    mealSlotLabels.none { it.first.equals(m.meal_type, ignoreCase = true) }
                }
                if (other.isNotEmpty()) {
                    Text("Прочее", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    other.forEach { meal ->
                        MealDayPreviewRow(meal)
                    }
                }
            } else {
                photos.forEach { (api, path) ->
                    val title = mealSlotLabels.firstOrNull { it.first == api }?.second ?: api
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    AsyncImage(
                        model = path,
                        contentDescription = "Фото $title",
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }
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
private fun MealDayPreviewRow(meal: MealDto) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(meal.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(meal.calories?.let { "${it.toInt()} ккал" } ?: "— ккал", style = MaterialTheme.typography.labelMedium)
    }
}
