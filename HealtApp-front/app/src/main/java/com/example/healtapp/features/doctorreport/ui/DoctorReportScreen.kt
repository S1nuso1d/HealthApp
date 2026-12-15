package com.example.healtapp.features.doctorreport.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SelectableDates
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.healtapp.core.export.HealthReportExporter
import com.example.healtapp.core.common.ShareUtils
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.FeatureScreenShell
import com.example.healtapp.features.doctorreport.presentation.DoctorReportViewModel

private val reportMetrics = listOf(
    "sleep" to "Сон",
    "hydration" to "Вода",
    "nutrition" to "Питание",
    "activity" to "Активность",
    "state" to "Самочувствие",
    "measurements" to "Измерения",
    "symptoms" to "Симптомы",
    "medication_intakes" to "Фактический приём лекарств",
)

private val reportFieldNames = mapOf(
    "started_at" to "Начало",
    "ended_at" to "Окончание",
    "recorded_at" to "Дата и время",
    "duration_hours" to "Продолжительность, ч",
    "quality_score" to "Оценка качества",
    "deep_sleep_minutes" to "Глубокий сон, мин",
    "rem_sleep_minutes" to "Быстрый сон (REM), мин",
    "amount_ml" to "Объём, мл",
    "drink_type" to "Тип напитка",
    "meal_type" to "Приём пищи",
    "name" to "Название",
    "calories" to "Калорийность, ккал",
    "protein_g" to "Белки, г",
    "fat_g" to "Жиры, г",
    "carbs_g" to "Углеводы, г",
    "activity_type" to "Вид активности",
    "duration_minutes" to "Продолжительность, мин",
    "steps" to "Шаги",
    "distance_km" to "Расстояние, км",
    "calories_burned" to "Сожжено, ккал",
    "average_heart_rate" to "Средний пульс, уд/мин",
    "mood" to "Настроение",
    "energy" to "Энергия",
    "stress" to "Стресс",
    "focus" to "Концентрация",
    "wellbeing" to "Самочувствие",
    "notes" to "Заметки",
    "symptom" to "Симптом",
    "severity" to "Выраженность, из 10",
    "medication_name" to "Препарат",
    "dosage" to "Дозировка",
    "period_end" to "Окончание периода",
    "metric" to "Показатель",
    "value1" to "Значение",
    "value2" to "Дополнительное значение",
    "text_value" to "Текстовое значение",
    "source" to "Источник данных",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DoctorReportScreen(
    onBack: () -> Unit,
) {
    val viewModel: DoctorReportViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportError by remember { mutableStateOf<String?>(null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val startDatePickerState = key(state.startDate, state.endDate) {
        rememberDatePickerState(
            initialSelectedDateMillis = state.startDate.toUtcMillisOrNull(),
            selectableDates = DateRangeSelectable(
                maxDateMillis = state.endDate.toUtcMillisOrNull(),
            ),
        )
    }
    val endDatePickerState = key(state.startDate, state.endDate) {
        rememberDatePickerState(
            initialSelectedDateMillis = state.endDate.toUtcMillisOrNull(),
            selectableDates = DateRangeSelectable(
                minDateMillis = state.startDate.toUtcMillisOrNull(),
            ),
        )
    }

    if (showStartDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        startDatePickerState.selectedDateMillis?.let { millis ->
                            viewModel.updateStartDate(millis.toIsoDate())
                        }
                        showStartDatePicker = false
                    },
                ) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Отмена") }
            },
        ) {
            DatePicker(state = startDatePickerState)
        }
    }
    if (showEndDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        endDatePickerState.selectedDateMillis?.let { millis ->
                            viewModel.updateEndDate(millis.toIsoDate())
                        }
                        showEndDatePicker = false
                    },
                ) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Отмена") }
            },
        ) {
            DatePicker(state = endDatePickerState)
        }
    }

    FeatureScreenShell(
        title = "Отчёт для врача",
        subtitle = "Выберите период и данные для выгрузки",
        icon = Icons.Filled.Description,
        onBack = onBack,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = state.startDate.toDisplayDate(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Начало периода") },
                modifier = Modifier.fillMaxWidth().clickable { showStartDatePicker = true },
                singleLine = true,
            )
            OutlinedTextField(
                value = state.endDate.toDisplayDate(),
                onValueChange = {},
                readOnly = true,
                label = { Text("Конец периода") },
                modifier = Modifier.fillMaxWidth().clickable { showEndDatePicker = true },
                singleLine = true,
            )
            Text("Показатели", style = MaterialTheme.typography.titleMedium)
            reportMetrics.forEach { (key, title) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(title, modifier = Modifier.weight(1f).padding(top = 12.dp))
                    Checkbox(
                        checked = key in state.selectedMetrics,
                        onCheckedChange = { viewModel.toggleMetric(key, it) },
                    )
                }
            }
            Button(
                onClick = viewModel::loadReport,
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator()
                } else {
                    Text("Сформировать отчёт")
                }
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            state.report?.let { report ->
                Text(
                    "Период: ${report.meta.startDate.orEmpty()} — ${report.meta.endDate.orEmpty()} " +
                        "(${report.meta.periodDays ?: "—"} дн.)",
                    style = MaterialTheme.typography.titleSmall,
                )
                report.data.forEach { (category, records) ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = reportMetrics.firstOrNull { it.first == category }?.second ?: category,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (records.isEmpty()) {
                                Text("За выбранный период записей нет")
                            } else {
                                records.forEachIndexed { index, record ->
                                    Text("Запись ${index + 1}", style = MaterialTheme.typography.labelLarge)
                                    record.forEach { (field, value) ->
                                        if (value != null) {
                                            Text("${reportFieldNames[field] ?: field}: $value", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        scope.launch {
                            runCatching { HealthReportExporter.shareDoctorReport(context, report) }
                                .onSuccess { exportError = null }
                                .onFailure { exportError = "Не удалось создать PDF: ${it.message ?: "ошибка экспорта"}" }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Экспортировать PDF")
                }

                Button(
                    onClick = viewModel::createShare,
                    enabled = !state.isCreatingShare,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isCreatingShare) {
                        CircularProgressIndicator()
                    } else {
                        Text("Создать защищённую ссылку на 24 часа")
                    }
                }
                state.shareUrl?.let { url ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Ссылка создана", style = MaterialTheme.typography.titleMedium)
                            Text(url, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "Действует до: ${state.shareExpiresAt.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(
                                onClick = { ShareUtils.shareText(context, url, "Отчёт HealthApp для врача") },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Поделиться ссылкой")
                            }
                        }
                    }
                }
                exportError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                report.disclaimer?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Text("Мои ссылки для врача", style = MaterialTheme.typography.titleMedium)
        if (state.isLoadingShares && state.shares.isEmpty()) {
            CircularProgressIndicator()
        }
        state.shares.forEach { share ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "${share.startDate} — ${share.endDate}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Категории: ${share.metrics.joinToString { metric -> reportMetrics.firstOrNull { it.first == metric }?.second ?: metric }}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        if (share.isActive) "Активна до ${share.expiresAt}" else "Неактивна или отозвана",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (share.isActive) {
                        Button(
                            onClick = { viewModel.revokeShare(share.id) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Отозвать ссылку")
                        }
                    }
                }
            }
        }
        state.shareError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}


private fun String.toUtcMillisOrNull(): Long? =
    runCatching { LocalDate.parse(this).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()

private fun Long.toIsoDate(): String =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate().toString()

private fun String.toDisplayDate(): String =
    runCatching {
        LocalDate.parse(this).format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))
    }.getOrDefault(this)


@OptIn(ExperimentalMaterial3Api::class)
private class DateRangeSelectable(
    private val minDateMillis: Long? = null,
    private val maxDateMillis: Long? = null,
) : SelectableDates {
    private val todayMillis = LocalDate.now(ZoneOffset.UTC)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()

    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        (minDateMillis == null || utcTimeMillis >= minDateMillis) &&
            utcTimeMillis <= minOf(maxDateMillis ?: todayMillis, todayMillis)

    override fun isSelectableYear(year: Int): Boolean {
        val minYear = minDateMillis?.let {
            Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).year
        }
        val maxYear = minOf(
            maxDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).year }
                ?: LocalDate.now(ZoneOffset.UTC).year,
            LocalDate.now(ZoneOffset.UTC).year,
        )
        return (minYear == null || year >= minYear) && year <= maxYear
    }
}
