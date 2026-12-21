package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.layout.*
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

@Composable
internal fun CalendarRecordEditor(state: CalendarRecords, onSave: (CalendarRecord, List<String>) -> Unit) {
    var editing by remember(state.date) { mutableStateOf<CalendarRecord?>(null) }
    LaunchedEffect(state.rows) {
        if (editing != null && state.rows.none { it == editing }) editing = null
    }
    state.rows.forEach { row ->
        key(row.kind, row.id) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(row.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (row.editable && row.id > 0 && editing == null) {
                        TextButton(onClick = { editing = row }, enabled = !state.saving) { Text("Изменить") }
                    }
                }
                if (editing == row) {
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
                        if (value.isNotBlank() && label !in listOf("Засыпание", "Пробуждение", "Название", "Ккал")) {
                            Text("$label · $value", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
