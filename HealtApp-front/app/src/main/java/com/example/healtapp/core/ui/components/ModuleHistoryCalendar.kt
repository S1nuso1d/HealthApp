package com.example.healtapp.core.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.common.LocaleRu
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleHistoryCalendar(
    title: String, accent: Color, initialDate: LocalDate, earliest: LocalDate,
    hasRecords: (LocalDate) -> Boolean, goalReached: (LocalDate) -> Boolean,
    onDismiss: () -> Unit, onSelect: (LocalDate) -> Unit = {},
    dayContent: @Composable (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    var selected by remember { mutableStateOf(initialDate.coerceAtMost(today)) }
    var month by remember { mutableStateOf(YearMonth.from(selected)) }
    val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", LocaleRu)
    val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", LocaleRu)
    val maxContentHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.78f).dp
    ModalBottomSheet(
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        containerColor = MaterialTheme.colorScheme.surface,
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().heightIn(max = maxContentHeight).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().imePadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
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
                                val recorded = hasRecords(day)
                                val shape = RoundedCornerShape(10.dp)
                                val active = day == selected
                                val fill = when {
                                    active -> accent.copy(alpha = .16f)
                                    recorded -> accent.copy(alpha = .06f)
                                    else -> Color.Transparent
                                }
                                val ring = when {
                                    active || day == today -> accent.copy(alpha = .65f)
                                    recorded -> accent.copy(alpha = .25f)
                                    else -> Color.Transparent
                                }
                                Box(Modifier.padding(2.dp).fillMaxSize().clip(shape).background(fill)
                                    .border(1.dp, ring, shape).clickable(enabled = !day.isAfter(today)) {
                                        selected = day; onSelect(day)
                                    }, contentAlignment = Alignment.Center) {
                                    Text(number.toString(), style = MaterialTheme.typography.labelMedium,
                                        color = if (day.isAfter(today)) MaterialTheme.colorScheme.onSurface.copy(alpha = .3f)
                                        else if (day == today || active) accent else MaterialTheme.colorScheme.onSurface)
                                    if (recorded) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(5.dp)
                                        .background(accent.copy(alpha = if (goalReached(day)) 1f else .4f), CircleShape))
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Text(selected.format(dayFormat), style = MaterialTheme.typography.titleMedium)
            dayContent(selected)
        }
    }
}
