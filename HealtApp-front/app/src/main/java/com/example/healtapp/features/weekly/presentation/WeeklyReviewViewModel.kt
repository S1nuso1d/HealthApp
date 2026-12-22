package com.example.healtapp.features.weekly.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.data.network.dto.wellness.AIBriefDto
import com.example.healtapp.domain.repository.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WeeklyReviewUiState(
    val isLoading: Boolean = true,
    val brief: AIBriefDto? = null,
    val isBriefLoading: Boolean = true,
    val briefUnavailable: String? = null,
    val weeklySummary: WeeklyObservationUi? = null,
    val overviewUnavailable: String? = null,
)

internal fun WeeklyReviewUiState.withBriefResult(result: Result<AIBriefDto>): WeeklyReviewUiState =
    copy(
        isBriefLoading = false,
        brief = result.getOrNull(),
        briefUnavailable = if (result.isFailure) "ИИ-разбор сейчас недоступен." else null,
    )

@HiltViewModel
class WeeklyReviewViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(WeeklyReviewUiState())
    val uiState: StateFlow<WeeklyReviewUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, isBriefLoading = true, briefUnavailable = null, overviewUnavailable = null)
            }
            launch {
                val brief = wellnessRepository.weeklyBrief(7)
                ensureActive()
                _uiState.update { it.withBriefResult(brief) }
            }
            val overviewResult = wellnessRepository.getAnalyticsOverview(7)
            val overview = overviewResult.getOrNull()
            ensureActive()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    overviewUnavailable = overviewResult.exceptionOrNull()?.let { UserFacingMessages.fromThrowable(it, "Не удалось загрузить показатели недели") },
                    weeklySummary = overview?.toWeeklyObservation(),
                )
            }
        }
    }
}
