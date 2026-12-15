package com.example.healtapp.features.doctorreport.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.api.ExportApi
import com.example.healtapp.data.network.dto.export.DoctorReportDto
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DoctorReportUiState(
    val startDate: String = LocalDate.now().minusDays(29).toString(),
    val endDate: String = LocalDate.now().toString(),
    val selectedMetrics: Set<String> = setOf(
        "sleep", "hydration", "nutrition", "activity", "state", "measurements",
        "symptoms", "medication_intakes",
    ),
    val report: DoctorReportDto? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class DoctorReportViewModel @Inject constructor(
    private val exportApi: ExportApi,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DoctorReportUiState())
    val uiState: StateFlow<DoctorReportUiState> = _uiState.asStateFlow()

    fun updateStartDate(value: String) {
        _uiState.update { it.copy(startDate = value, error = null, report = null) }
    }

    fun updateEndDate(value: String) {
        _uiState.update { it.copy(endDate = value, error = null, report = null) }
    }

    fun toggleMetric(metric: String, enabled: Boolean) {
        _uiState.update {
            val selected = if (enabled) it.selectedMetrics + metric else it.selectedMetrics - metric
            it.copy(selectedMetrics = selected, error = null, report = null)
        }
    }

    fun loadReport() {
        val state = _uiState.value
        val start = runCatching { LocalDate.parse(state.startDate) }.getOrNull()
        val end = runCatching { LocalDate.parse(state.endDate) }.getOrNull()
        if (start == null || end == null) {
            _uiState.update { it.copy(error = "Введите даты в формате ГГГГ-ММ-ДД") }
            return
        }
        if (start.isAfter(end)) {
            _uiState.update { it.copy(error = "Дата начала не может быть позже даты окончания") }
            return
        }
        if (end.isAfter(LocalDate.now())) {
            _uiState.update { it.copy(error = "Дата окончания не может быть в будущем") }
            return
        }
        if (state.selectedMetrics.isEmpty()) {
            _uiState.update { it.copy(error = "Выберите хотя бы одну категорию") }
            return
        }
        if (state.selectedMetrics.size > 8) {
            _uiState.update { it.copy(error = "Слишком много категорий") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, report = null) }
            runCatching {
                exportApi.getDoctorReport(
                    startDate = state.startDate,
                    endDate = state.endDate,
                    metrics = state.selectedMetrics.sorted().joinToString(","),
                )
            }.onSuccess { report ->
                _uiState.update { it.copy(isLoading = false, report = report) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error.message?.takeIf(String::isNotBlank)
                            ?: "Не удалось загрузить медицинский отчёт",
                    )
                }
            }
        }
    }
}
