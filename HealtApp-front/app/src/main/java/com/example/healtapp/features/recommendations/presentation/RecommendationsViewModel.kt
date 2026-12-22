package com.example.healtapp.features.recommendations.presentation

import com.example.healtapp.data.network.dto.ai.RecommendationWordingRequestDto

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.domain.repository.AiRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RecommendationsViewModel @Inject constructor(
    private val aiRepository: AiRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RecommendationsUiState(isLoading = true)
    )
    val uiState: StateFlow<RecommendationsUiState> = _uiState.asStateFlow()
    private val dismissedIds = mutableSetOf<Int>()

    init {
        loadRecommendations()

        viewModelScope.launch {
            AppRefreshBus.events.collect {
                loadRecommendations()
            }
        }
    }

    fun loadRecommendations(days: Int = 7) {
        viewModelScope.launch {
            val silent = _uiState.value.recommendations.isNotEmpty()
            if (!silent) {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            }

            val result = aiRepository.getRecommendations(days)

            result.onSuccess { response ->
                val items = response.recommendations
                    .filter { rec ->
                        rec.saved_id?.let { it in dismissedIds } != true &&
                            (rec.status.equals("active", ignoreCase = true) || rec.status.isBlank())
                    }
                    .map { recommendation ->
                        RecommendationUiItem(
                            category = recommendation.category,
                            title = recommendation.title,
                            description = recommendation.description,
                            priority = recommendation.priority,
                            status = recommendation.status,
                            confidence = recommendation.confidence,
                            action = recommendation.action,
                            personalizedTip = recommendation.personalized_tip,
                            progressLabel = recommendation.progress_label,
                            savedId = recommendation.saved_id,
                            explanation = recommendation.explanation,
                        )
                    }

                _uiState.update { it.copy(
                    isLoading = false,
                    error = null,
                    healthScore = response.health_score,
                    periodDays = response.period_days,
                    recommendations = items,
                ) }
            }.onFailure { throwable ->
                val message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: "Не удалось загрузить рекомендации"
                _uiState.value = RecommendationsUiState(
                    isLoading = false,
                    error = message,
                    healthScore = 0,
                    periodDays = days,
                    recommendations = emptyList()
                )
            }
        }
    }

    fun recommendationWording(id: Int, request: RecommendationWordingRequestDto, onResult: (String?) -> Unit) {
        viewModelScope.launch { onResult(aiRepository.recommendationWording(id, request).getOrNull()) }
    }

    fun dismiss(id: Int, onDismissed: () -> Unit) {
        if (_uiState.value.dismissingId != null) return
        _uiState.update { it.copy(dismissingId = id, actionError = null) }
        viewModelScope.launch {
            aiRepository.dismissRecommendation(id)
                .onSuccess {
                    dismissedIds.add(id)
                    _uiState.update {
                        it.copy(
                            dismissingId = null,
                            recommendations = it.recommendations.filterNot { item -> item.savedId == id },
                        )
                    }
                    onDismissed()
                }
                .onFailure {
                    _uiState.update {
                        it.copy(dismissingId = null, actionError = "Не удалось скрыть совет. Попробуйте ещё раз.")
                    }
                }
        }
    }

    fun refresh() = loadRecommendations()
}
