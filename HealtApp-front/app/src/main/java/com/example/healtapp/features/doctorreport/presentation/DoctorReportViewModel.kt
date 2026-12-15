package com.example.healtapp.features.doctorreport.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.api.ExportApi
import com.example.healtapp.data.network.dto.export.DoctorReportDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareCreateDto
import com.example.healtapp.data.network.dto.export.DoctorReportShareDto
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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
    val shares: List<DoctorReportShareDto> = emptyList(),
    val isLoadingShares: Boolean = false,
    val isCreatingShare: Boolean = false,
    val shareUrl: String? = null,
    val shareExpiresAt: String? = null,
    val shareError: String? = null,
)

@HiltViewModel
class DoctorReportViewModel @Inject constructor(
    private val exportApi: ExportApi,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DoctorReportUiState())
    val uiState: StateFlow<DoctorReportUiState> = _uiState.asStateFlow()

    init {
        loadShares()
    }

    fun updateStartDate(value: String) {
        _uiState.update {
            it.copy(startDate = value, error = null, report = null, shareUrl = null, shareExpiresAt = null)
        }
    }

    fun updateEndDate(value: String) {
        _uiState.update {
            it.copy(endDate = value, error = null, report = null, shareUrl = null, shareExpiresAt = null)
        }
    }

    fun toggleMetric(metric: String, enabled: Boolean) {
        _uiState.update {
            val selected = if (enabled) it.selectedMetrics + metric else it.selectedMetrics - metric
            it.copy(
                selectedMetrics = selected,
                error = null,
                report = null,
                shareUrl = null,
                shareExpiresAt = null,
            )
        }
    }

    private fun validatedPeriod(state: DoctorReportUiState): Pair<LocalDate, LocalDate>? {
        val start = runCatching { LocalDate.parse(state.startDate) }.getOrNull()
        val end = runCatching { LocalDate.parse(state.endDate) }.getOrNull()
        if (start == null || end == null) {
            _uiState.update { it.copy(error = "Введите даты в формате ГГГГ-ММ-ДД") }
            return null
        }
        if (start.isAfter(end)) {
            _uiState.update { it.copy(error = "Дата начала не может быть позже даты окончания") }
            return null
        }
        if (end.isAfter(LocalDate.now())) {
            _uiState.update { it.copy(error = "Дата окончания не может быть в будущем") }
            return null
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > 366) {
            _uiState.update { it.copy(error = "Период не может превышать 366 дней") }
            return null
        }
        if (state.selectedMetrics.isEmpty()) {
            _uiState.update { it.copy(error = "Выберите хотя бы одну категорию") }
            return null
        }
        return start to end
    }

    fun loadReport() {
        val state = _uiState.value
        if (validatedPeriod(state) == null) return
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

    fun loadShares() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingShares = true, shareError = null) }
            runCatching { exportApi.getDoctorReportShares() }
                .onSuccess { shares ->
                    _uiState.update { it.copy(shares = shares, isLoadingShares = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingShares = false,
                            shareError = error.message?.takeIf(String::isNotBlank)
                                ?: "Не удалось загрузить список ссылок",
                        )
                    }
                }
        }
    }

    fun createShare() {
        val state = _uiState.value
        if (validatedPeriod(state) == null) {
            _uiState.update { it.copy(shareError = it.error ?: "Проверьте параметры отчёта") }
            return
        }
        if (state.report == null) {
            _uiState.update { it.copy(shareError = "Сначала сформируйте отчёт") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isCreatingShare = true, shareError = null, shareUrl = null, shareExpiresAt = null)
            }
            runCatching {
                exportApi.createDoctorReportShare(
                    DoctorReportShareCreateDto(
                        startDate = state.startDate,
                        endDate = state.endDate,
                        metrics = state.selectedMetrics.sorted(),
                        expiresInHours = 24,
                    ),
                )
            }.onSuccess { created ->
                _uiState.update {
                    it.copy(
                        isCreatingShare = false,
                        shareUrl = created.shareUrl,
                        shareExpiresAt = created.expiresAt,
                    )
                }
                loadShares()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isCreatingShare = false,
                        shareError = error.message?.takeIf(String::isNotBlank)
                            ?: "Не удалось создать ссылку",
                    )
                }
            }
        }
    }

    fun revokeShare(shareId: Int) {
        viewModelScope.launch {
            runCatching { exportApi.revokeDoctorReportShare(shareId) }
                .onSuccess { loadShares() }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            shareError = error.message?.takeIf(String::isNotBlank)
                                ?: "Не удалось отозвать ссылку",
                        )
                    }
                }
        }
    }
}
