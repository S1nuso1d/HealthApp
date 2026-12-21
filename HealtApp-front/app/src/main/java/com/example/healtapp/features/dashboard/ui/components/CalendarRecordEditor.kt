package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.core.ui.theme.areaWaterColor
import com.example.healtapp.core.ui.theme.areaMoveColor
import com.example.healtapp.core.ui.theme.areaFoodColor
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.features.dashboard.presentation.CalendarRecord
import com.example.healtapp.features.dashboard.presentation.CalendarRecords
import com.example.healtapp.features.dashboard.presentation.Diary
import com.example.healtapp.features.sleep.ui.components.SleepFormFields
import com.example.healtapp.features.sleep.presentation.sleepDraftForWakeDay
import java.time.LocalDate

@Composable
internal fun CalendarRecordEditor(state: CalendarRecords, onSave: (CalendarRecord, List<String>) -> Unit) {
    var editing by remember(state.date) { mutableStateOf<CalendarRecord?>(null) }
    LaunchedEffect(state.rows) {
        if (editing != null && state.rows.none { it == editing }) editing = null
    }
    state.message?.takeIf { editing == null }?.let {
        Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    listOf(Diary.SLEEP, Diary.WATER, Diary.ACTIVITY, Diary.MEAL).forEach { kind ->
        val rows = state.rows.filter { it.kind == kind }
        if (rows.isNotEmpty()) {
            val (label, icon, color) = when (kind) {
                Diary.SLEEP -> Triple("Сон", Icons.Filled.Bedtime, areaSleepColor())
                Diary.WATER -> Triple("Вода", Icons.Filled.WaterDrop, areaWaterColor())
                Diary.ACTIVITY -> Triple("Активность", Icons.AutoMirrored.Filled.DirectionsWalk, areaMoveColor())
                Diary.MEAL -> Triple("Питание", Icons.Filled.Restaurant, areaFoodColor())
            }
            AppCard(quiet = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(36.dp).background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                    }
                    Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        key(row.kind, row.id) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val title = when (kind) {
                        Diary.WATER -> "${row.title.substringAfter(" · ")}  ·  ${row.fields["Объём, мл"].orEmpty()} мл"
                        Diary.SLEEP -> row.title.substringAfter(" · ")
                        else -> row.title
                    }
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    if (row.editable && row.id > 0 && editing == null) {
                        IconButton(onClick = { editing = row }, enabled = !state.saving) { Icon(Icons.Outlined.Edit, contentDescription = "Изменить запись", modifier = Modifier.size(20.dp)) }
                    }
                }
                if (editing == row && row.kind == Diary.SLEEP) {
                    var start by remember(row) { mutableStateOf(row.fields.getValue("Засыпание")) }
                    var end by remember(row) { mutableStateOf(row.fields.getValue("Пробуждение")) }
                    var day by remember(row) { mutableStateOf(row.fields.getValue("Дата засыпания")) }
                    var quality by remember(row) { mutableStateOf(row.fields.getValue("Качество из 100").ifBlank { "50" }) }
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    SleepFormFields(
                        sleepDate = day,
                        sleepStart = start,
                        sleepEnd = end,
                        quality = quality,
                        isSaving = state.saving,
                        onSleepDateChange = { value ->
                            val draft = sleepDraftForWakeDay(LocalDate.parse(value), start, end)
                            day = draft.day
                            start = draft.start
                            end = draft.end
                        },
                        onSleepStartChange = { start = it },
                        onSleepEndChange = { end = it },
                        onQualityChange = { quality = it },
                        onSaveClick = { onSave(row, listOf(start, end, quality, row.fields["Заметка"].orEmpty(), day)) },
                        onCancelClick = { editing = null },
                    )
                } else if (editing == row) {
                    var fields by remember(row) { mutableStateOf(row.fields.values.toList()) }
                    row.fields.keys.forEachIndexed { index, label ->
                        AppTextField(
                            value = fields[index],
                            label = if (row.kind == Diary.SLEEP && index < 2) "$label (ЧЧ:ММ)" else label,
                            enabled = !state.saving,
                            singleLine = label != "Заметка",
                            onValueChange = { value -> fields = fields.toMutableList().apply { set(index, value) } },
                        )
                    }
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    AppButton(if (state.saving) "Сохраняем…" else "Сохранить", { onSave(row, fields) }, enabled = !state.saving)
                    TextButton(onClick = { editing = null }, enabled = !state.saving) { Text("Отмена") }
                } else {
                    row.fields.forEach { (label, value) ->
                        if (label != "Объём, мл" && value.isNotBlank() && !(row.kind == Diary.SLEEP && label in listOf("Заметка", "Дата засыпания")) && label !in listOf("Засыпание", "Пробуждение", "Название", "Ккал")) {
                            Text("$label · $value", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
        }
        }
    }
}
