package com.example.healtapp.features.weekly.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.data.network.dto.analytics.AnalyticsCompareDto
import com.example.healtapp.data.network.dto.wellness.AIBriefDto
import com.example.healtapp.domain.repository.WellnessRepository
import com.example.healtapp.features.dashboard.presentation.WeeklyMetricUi
import com.example.healtapp.features.dashboard.presentation.WeeklySummaryUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import retrofit2.HttpException

data class WeeklyReviewUiState(
    val isLoading: Boolean = true,
    val brief: AIBriefDto? = null,
    val isBriefLoading: Boolean = true,
    val briefUnavailable: String? = null,
    val compare: AnalyticsCompareDto? = null,
    val compareUnavailable: String? = null,
    val weeklySummary: WeeklySummaryUi? = null,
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
                it.copy(isLoading = true, isBriefLoading = true, briefUnavailable = null, overviewUnavailable = null, compareUnavailable = null)
            }
            launch {
                val brief = wellnessRepository.weeklyBrief(7)
                ensureActive()
                _uiState.update { it.withBriefResult(brief) }
            }
            val compareDeferred = async { wellnessRepository.compareAnalytics() }
            val overviewResult = wellnessRepository.getAnalyticsOverview(7)
            val compare = compareDeferred.await()
            val overview = overviewResult.getOrNull()
            ensureActive()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    overviewUnavailable = overviewResult.exceptionOrNull()?.let { UserFacingMessages.fromThrowable(it, "Не удалось загрузить показатели недели") },
                    compare = compare.getOrNull(),
                    weeklySummary = overview?.let { data ->
                        val trends = data.trends
                        WeeklySummaryUi(
                            periodLabel = "${data.meta.startDate} — ${data.meta.endDate}",
                            metrics = listOf(
                                WeeklyMetricUi(
                                    key = "sleep",
                                    label = "Сон",
                                    averageDisplay = trends?.avgSleepHours?.let { h -> "%.1f ч".format(h) } ?: "—",
                                    daysLogged = if (trends?.avgSleepHours != null) trends.daysWithData else 0,
                                    daysInPeriod = data.summary.periodDays,
                                    hint = "среднее за дни с записями",
                                ),
                                WeeklyMetricUi(
                                    key = "water",
                                    label = "Вода",
                                    averageDisplay = trends?.avgWaterMl?.let { ml -> "${ml.toInt()} мл" } ?: "—",
                                    daysLogged = if (trends?.avgWaterMl != null) trends.daysWithData else 0,
                                    daysInPeriod = data.summary.periodDays,
                                    hint = "среднее за дни с записями",
                                ),
                                WeeklyMetricUi(
                                    key = "steps",
                                    label = "Шаги",
                                    averageDisplay = trends?.avgSteps?.let { s -> s.toInt().toString() } ?: "—",
                                    daysLogged = if (trends?.avgSteps != null) trends.daysWithData else 0,
                                    daysInPeriod = data.summary.periodDays,
                                    hint = "среднее за дни с записями",
                                ),
                                WeeklyMetricUi(
                                    key = "calories",
                                    label = "Ккал",
                                    averageDisplay = trends?.avgCalories?.let { c -> c.toInt().toString() } ?: "—",
                                    daysLogged = if (trends?.avgCalories != null) trends.daysWithData else 0,
                                    daysInPeriod = data.summary.periodDays,
                                    hint = "среднее за дни с записями",
                                ),
                            ),
                        )
                    },
                    compareUnavailable = compare.exceptionOrNull()?.let {
                        if (it is HttpException && it.code() == 409) "Сравнение появится после двух снимков аналитики."
                        else UserFacingMessages.fromThrowable(it, "Не удалось загрузить сравнение")
                    },
                )
            }
        }
    }
}
