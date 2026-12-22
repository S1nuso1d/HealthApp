package com.example.healtapp.features.sleep.ui.components

import com.example.healtapp.core.ui.theme.onAccentOr
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.theme.areaSleepColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepDateSheetPicker(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(1000)
        }
    }
    val selected = runCatching { LocalDate.parse(value) }.getOrElse { today }
    val locale = Locale.forLanguageTag("ru-RU")
    val label = when (selected) {
        today -> "Сегодня"
        today.minusDays(1) -> "Вчера"
        else -> selected.format(DateTimeFormatter.ofPattern(
            if (selected.year == today.year) "d MMMM" else "d MMMM yyyy", locale
        ))
    }
    var open by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Дата пробуждения", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        FilledTonalButton(onClick = { open = true }, enabled = enabled, shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = areaSleepColor().copy(alpha = 0.13f),
                contentColor = areaSleepColor(),
            )) {
            Text(label)
        }
    }
    if (open) {
        val maxMonth = YearMonth.from(today)
        var month by remember { mutableStateOf(YearMonth.from(selected.coerceAtMost(today))) }
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheetState) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month = month.minusMonths(1) }, enabled = month.year > 1900 || month.monthValue > 1) {
                        Icon(Icons.Default.KeyboardArrowLeft, "Предыдущий месяц")
                    }
                    Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy 'г.'", locale)),
                        modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { month = month.plusMonths(1) }, enabled = month < maxMonth) {
                        Icon(Icons.Default.KeyboardArrowRight, "Следующий месяц")
                    }
                }
                Row(Modifier.fillMaxWidth()) {
                    listOf("ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС").forEachIndexed { index, text ->
                        Box(Modifier.weight(1f).height(32.dp), contentAlignment = Alignment.Center) {
                            Text(text, style = MaterialTheme.typography.labelSmall,
                                color = if (index == 6) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                val first = month.atDay(1)
                val offset = first.dayOfWeek.value - 1
                val rows = (offset + month.lengthOfMonth() + 6) / 7
                repeat(rows) { week ->
                    Row(Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val day = week * 7 + column - offset + 1
                            Box(Modifier.weight(1f).height(46.dp), contentAlignment = Alignment.Center) {
                                if (day in 1..month.lengthOfMonth()) {
                                    val date = month.atDay(day)
                                    val active = date <= today && enabled
                                    val chosen = date == selected
                                    val accent = areaSleepColor()
                                    TextButton(
                                        onClick = { if (date <= LocalDate.now()) { onValueChange(date.toString()); open = false } },
                                        enabled = active,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(0.dp),
                                        colors = ButtonDefaults.textButtonColors(
                                            containerColor = when {
                                                chosen -> accent
                                                date == today -> MaterialTheme.colorScheme.surfaceVariant
                                                else -> androidx.compose.ui.graphics.Color.Transparent
                                            },
                                            contentColor = when {
                                                chosen -> onAccentOr(androidx.compose.ui.graphics.Color.White)
                                                column == 6 -> MaterialTheme.colorScheme.error
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                        ),
                                    ) { Text(day.toString()) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
