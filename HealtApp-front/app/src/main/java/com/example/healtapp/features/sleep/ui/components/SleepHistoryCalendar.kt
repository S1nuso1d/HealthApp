package com.example.healtapp.features.sleep.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.features.sleep.presentation.SleepHelper
import com.example.healtapp.features.sleep.presentation.SleepRecordUi
import com.example.healtapp.features.sleep.presentation.intervalLabels
import com.example.healtapp.features.sleep.presentation.durationLabel
import com.example.healtapp.features.sleep.presentation.qualityLabel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepHistoryCalendar(records: List<SleepRecordUi>, goal: Float, initialDate: LocalDate, earliestDate: LocalDate,
    onDismiss: () -> Unit, onSelect: (LocalDate) -> Unit, onEdit: (SleepRecordUi) -> Unit, onDelete: (SleepRecordUi) -> Unit) {
    val today = LocalDate.now()
    var selected by remember { mutableStateOf(initialDate) }
    var month by remember { mutableStateOf(YearMonth.from(initialDate)) }
    var pendingDelete by remember(selected) { mutableStateOf<SleepRecordUi?>(null) }
    val accent = areaSleepColor()
    val grouped = remember(records) { records.groupBy { SleepHelper.wakeDateKey(it.sleepEndIso) } }
    val earliest = minOf(earliestDate, initialDate)
    val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", LocaleRu)
    val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)
    val maxContentHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.78f).dp
    ModalBottomSheet(containerColor = MaterialTheme.colorScheme.surface, onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxContentHeight).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Календарь сна", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { month = month.minusMonths(1) }, enabled = month.isAfter(YearMonth.from(earliest))) { Icon(Icons.Filled.ChevronLeft, "Предыдущий месяц") }
                Text(month.format(monthFormat), Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { month = month.plusMonths(1) }, enabled = month.isBefore(YearMonth.from(today))) { Icon(Icons.Filled.ChevronRight, "Следующий месяц") }
            }
            Row(Modifier.fillMaxWidth()) { listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) } }
            val offset = month.atDay(1).dayOfWeek.value - 1
            repeat((offset + month.lengthOfMonth() + 6) / 7) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { col ->
                        val number = row * 7 + col - offset + 1
                        Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                            if (number in 1..month.lengthOfMonth()) {
                                val day = month.atDay(number)
                                val hours = grouped[day.toString()]?.maxOfOrNull { SleepHelper.effectiveDurationHours(it) } ?: 0f
                                val shape = RoundedCornerShape(10.dp)
                                val active = day == selected
                                val fill = when {
                                    active -> accent.copy(alpha = .16f)
                                    hours > 0f -> accent.copy(alpha = .06f)
                                    else -> Color.Transparent
                                }
                                val ring = when {
                                    active || day == today -> accent.copy(alpha = .65f)
                                    hours > 0f -> accent.copy(alpha = .25f)
                                    else -> Color.Transparent
                                }
                                Box(Modifier.padding(2.dp).fillMaxSize().clip(shape).background(fill)
                                    .border(1.dp, ring, shape).clickable(enabled = !day.isAfter(today)) {
                                        selected = day; onSelect(day)
                                    }, contentAlignment = Alignment.Center) {
                                    Text(number.toString(), style = MaterialTheme.typography.labelMedium,
                                        color = if (day.isAfter(today)) MaterialTheme.colorScheme.onSurface.copy(alpha = .3f)
                                        else if (day == today || active) accent else MaterialTheme.colorScheme.onSurface)
                                    if (hours > 0f) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(5.dp)
                                        .background(accent.copy(alpha = if (goal > 0f && hours >= goal) 1f else .4f), CircleShape))
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Text(selected.format(dayFormat), style = MaterialTheme.typography.titleMedium)
            val nights = grouped[selected.toString()].orEmpty()
            if (nights.isEmpty()) Text("Нет записей сна", color = MaterialTheme.colorScheme.onSurfaceVariant)
            nights.forEach { record ->
                Surface(shape = RoundedCornerShape(16.dp), color = accent.copy(alpha = .045f), border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = .12f))) {
                    Crossfade(targetState = pendingDelete?.id == record.id, animationSpec = tween(220), label = "sleepDelete") { confirming ->
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (confirming) {
                            Text("Удалить запись о сне?", style = MaterialTheme.typography.titleMedium)
                            Text("Запись нельзя восстановить.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { pendingDelete = null }) { Text("Отмена", color = MaterialTheme.colorScheme.onSurface) }
                                TextButton(onClick = { pendingDelete = null; onDelete(record) }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
                            }
                        } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(record.durationLabel(),
                                Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                            IconButton(onClick = { onEdit(record) }) { Icon(Icons.Filled.Edit, "Редактировать ночь", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            IconButton(onClick = { pendingDelete = record }) { Icon(Icons.Filled.DeleteOutline, "Удалить ночь", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Text("Продолжительность сна", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(color = accent.copy(alpha = .12f))
                        val interval = record.intervalLabels()
                        SleepCalendarDetail("Засыпание", interval.start)
                        SleepCalendarDetail("Пробуждение", interval.wake)
                        SleepCalendarDetail("Качество", record.qualityLabel() ?: "—")
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepCalendarDetail(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
