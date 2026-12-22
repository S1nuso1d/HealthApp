package com.example.healtapp.features.hydration.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.data.network.dto.hydration.HydrationDto
import com.example.healtapp.features.hydration.presentation.HydrationUiState
import com.example.healtapp.features.nutrition.presentation.nutritionHistoryMayBeIncomplete
import com.example.healtapp.features.nutrition.presentation.nutritionRecordDate
import com.example.healtapp.features.nutrition.presentation.nutritionRecordTime
import com.example.healtapp.features.nutrition.presentation.nutritionSummaryWaterMl
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun NutritionDiaryWater(
    date: LocalDate,
    today: LocalDate,
    state: HydrationUiState,
    pendingMl: Int,
    onAdd: () -> Unit,
    onRetry: () -> Unit,
    onEdit: (HydrationDto, Int?, onSuccess: () -> Unit) -> Unit,
    onClearError: () -> Unit,
) {
    val records = remember(date, today, state.diaryHistory, state.todayRecords, state.confirmedWaterToday) {
        if (date == today && state.confirmedWaterToday != null) state.todayRecords.filter { nutritionRecordDate(it.record_time) == date }
        else state.diaryHistory?.filter { nutritionRecordDate(it.record_time) == date }
    }
    val historyIncomplete = remember(date, today, state.diaryHistory, state.confirmedWaterToday) {
        (date != today || state.confirmedWaterToday == null) &&
            nutritionHistoryMayBeIncomplete(date, state.diaryHistory.orEmpty().map { it.record_time })
    }
    var editing by remember(date) { mutableStateOf<HydrationDto?>(null) }
    var deleting by remember(date) { mutableStateOf<HydrationDto?>(null) }
    var amountText by remember(date) { mutableStateOf("") }
    val canWrite = !date.isAfter(today) && !state.savingWater && !state.diaryHistorySaving

    if (date == today) {
        NutritionWaterCard(state, onChoose = onAdd, actionAllowed = canWrite)
    } else {
        NutritionWaterCard(
            confirmedMl = nutritionSummaryWaterMl(records?.map { it.amount_ml }, !historyIncomplete),
            target = state.diaryReferenceTarget ?: 0,
            isLoading = records == null && state.diaryHistoryLoading,
            enabled = canWrite,
            onChoose = onAdd,
            pendingMessage = if (pendingMl > 0) "Ожидает синхронизации: +$pendingMl мл" else null,
            error = state.diaryHistoryLoadError,
            unavailableMessage = if (historyIncomplete) "За эту дату загружена не вся история воды"
                else "Нет подтверждённых данных о воде",
            compareToCurrentGoal = true,
        )
        if (state.diaryHistoryLoadError != null) {
            TextButton(onClick = onRetry, enabled = !state.diaryHistoryLoading) { Text("Повторить") }
        }
    }
    if (records.orEmpty().isNotEmpty()) AppCard {
        Text("Записи воды", style = MaterialTheme.typography.titleSmall)
        records.orEmpty().sortedBy { nutritionRecordTime(it.record_time) }.forEach { record ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val time = nutritionRecordTime(record.record_time)?.format(DateTimeFormatter.ofPattern("HH:mm"))
                Text(
                    text = "${record.amount_ml} мл" + (time?.let { " · $it" } ?: ""),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (record.source == "manual" && record.id > 0) {
                    IconButton(enabled = canWrite, onClick = {
                        onClearError()
                        amountText = record.amount_ml.toString()
                        editing = record
                    }) { Icon(Icons.Outlined.Edit, contentDescription = "Изменить объём воды") }
                    IconButton(enabled = canWrite, onClick = {
                        onClearError()
                        deleting = record
                    }) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Удалить запись о воде") }
                }
            }
        }
    }

    editing?.let { record ->
        val amount = amountText.toIntOrNull()?.takeIf { it in 1..10000 }
        val close = { if (!state.diaryHistorySaving) editing = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Изменить объём воды") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(amountText, { amountText = it }, "Миллилитры", keyboardType = KeyboardType.Number,
                        enabled = !state.diaryHistorySaving, isError = amountText.isNotBlank() && amount == null)
                    state.diaryHistoryWriteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            dismissButton = { TextButton(onClick = close, enabled = !state.diaryHistorySaving) { Text("Отмена") } },
            confirmButton = {
                TextButton(enabled = amount != null && canWrite, onClick = {
                    amount?.let { onEdit(record, it) { editing = null } }
                }) { Text("Сохранить") }
            },
        )
    }
    deleting?.let { record ->
        val close = { if (!state.diaryHistorySaving) deleting = null }
        AlertDialog(
            onDismissRequest = close,
            title = { Text("Удалить запись о воде?") },
            text = {
                Text(state.diaryHistoryWriteError ?: "${record.amount_ml} мл",
                    color = if (state.diaryHistoryWriteError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            },
            dismissButton = { TextButton(onClick = close, enabled = !state.diaryHistorySaving) { Text("Отмена") } },
            confirmButton = {
                TextButton(enabled = canWrite, onClick = { onEdit(record, null) { deleting = null } }) { Text("Удалить") }
            },
        )
    }
}
