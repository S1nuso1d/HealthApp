package com.example.healtapp.features.healthdiary.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.FeatureGlassCard
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.core.ui.components.FeatureSectionTitle
import com.example.healtapp.features.healthdiary.presentation.HealthDiaryViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val diaryDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault())

private fun formatDiaryDate(value: String): String =
    runCatching { diaryDateFormatter.format(Instant.parse(value)) }
        .recoverCatching { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(java.time.LocalDateTime.parse(value)) }
        .getOrDefault(value)

@Composable
fun HealthDiaryScreen(
    onBack: () -> Unit,
    viewModel: HealthDiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    FeatureScreenShell(
        title = "Медицинский дневник",
        subtitle = "Симптомы и фактический приём лекарств",
        icon = Icons.Filled.MonitorHeart,
        onBack = onBack,
    ) {
        FeatureSectionTitle(
            title = "Добавить симптом",
            subtitle = "Запись отражает ваши наблюдения и не является диагнозом",
        )
        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.symptom,
                    onValueChange = viewModel::updateSymptom,
                    label = { Text("Что беспокоит?") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.occurredAt,
                    onValueChange = viewModel::updateOccurredAt,
                    label = { Text("Дата и время события") },
                    supportingText = { Text("Формат: ДД.ММ.ГГГГ ЧЧ:ММ") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Text(
                    text = "Выраженность: ${state.severity.toInt()} из 10",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = state.severity,
                    onValueChange = viewModel::updateSeverity,
                    valueRange = 1f..10f,
                    steps = 8,
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = viewModel::updateNotes,
                    label = { Text("Дополнительные заметки") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                AppButton(
                    text = if (state.isSaving) "Сохраняем…" else "Сохранить симптом",
                    onClick = viewModel::saveSymptom,
                    enabled = !state.isSaving,
                )
            }
        }

        state.error?.let { error ->
            Text(error, color = MaterialTheme.colorScheme.error)
        }
        state.message?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.primary)
        }

        FeatureSectionTitle(
            title = "История симптомов",
            subtitle = "Последние сохранённые наблюдения",
        )
        FeatureGlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Период истории", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = state.filterStartDate,
                    onValueChange = viewModel::updateFilterStartDate,
                    label = { Text("С даты") },
                    supportingText = { Text("ДД.ММ.ГГГГ · необязательно") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.filterEndDate,
                    onValueChange = viewModel::updateFilterEndDate,
                    label = { Text("По дату") },
                    supportingText = { Text("ДД.ММ.ГГГГ · необязательно") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = viewModel::clearDateFilter) {
                        Text("Сбросить")
                    }
                    TextButton(onClick = viewModel::applyDateFilter) {
                        Text("Применить")
                    }
                }
            }
        }
        if (state.isLoading && state.symptoms.isEmpty() && state.medicationIntakes.isEmpty()) {
            CircularProgressIndicator()
        } else if (state.symptoms.isEmpty()) {
            FeatureGlassCard {
                Text("Записей пока нет. Добавьте первый симптом выше.")
            }
        } else {
            state.symptoms.forEach { entry ->
                FeatureGlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(entry.symptom, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${formatDiaryDate(entry.occurredAt)} · Выраженность: ${entry.severity?.let { "$it/10" } ?: "не указана"}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        entry.notes?.takeIf(String::isNotBlank)?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (state.editingSymptomId == entry.id) {
                            OutlinedTextField(
                                value = state.editSymptom,
                                onValueChange = viewModel::updateEditSymptom,
                                label = { Text("Название симптома") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = state.editOccurredAt,
                                onValueChange = viewModel::updateEditOccurredAt,
                                label = { Text("Дата и время") },
                                supportingText = { Text("Формат: ДД.ММ.ГГГГ ЧЧ:ММ") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                            )
                            Text(
                                "Выраженность: ${state.editSeverity.toInt()} из 10",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Slider(
                                value = state.editSeverity,
                                onValueChange = viewModel::updateEditSeverity,
                                valueRange = 1f..10f,
                                steps = 8,
                            )
                            OutlinedTextField(
                                value = state.editNotes,
                                onValueChange = viewModel::updateEditNotes,
                                label = { Text("Заметки") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = viewModel::cancelEdit) {
                                    Text("Отмена")
                                }
                                TextButton(
                                    onClick = viewModel::saveSymptomEdits,
                                    enabled = !state.isUpdating,
                                ) {
                                    Text(if (state.isUpdating) "Сохраняем…" else "Сохранить")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                TextButton(onClick = { viewModel.beginEdit(entry) }) {
                                    Text("Изменить")
                                }
                                TextButton(onClick = { entry.id?.let(viewModel::deleteSymptom) }) {
                                    Text("Удалить")
                                }
                            }
                        }
                    }
                }
            }
        }

        FeatureSectionTitle(
            title = "Фактический приём лекарств",
            subtitle = "Сюда попадают только дозы, которые вы подтвердили кнопкой «Принял» в напоминаниях",
        )
        if (state.medicationIntakes.isEmpty()) {
            FeatureGlassCard {
                Text("Подтверждённых приёмов пока нет. Напоминания сами по себе не создают запись о приёме.")
            }
        } else {
            state.medicationIntakes.forEach { intake ->
                FeatureGlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(intake.medicationName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(intake.dosage, formatDiaryDate(intake.takenAt)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        intake.notes?.takeIf(String::isNotBlank)?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { intake.id?.let(viewModel::deleteMedicationIntake) }) {
                                Text("Удалить запись")
                            }
                        }
                    }
                }
            }
        }
    }
}
