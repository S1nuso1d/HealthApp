package com.example.healtapp.features.meal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.dto.profile.MealPreferencesDto
import com.example.healtapp.data.network.dto.profile.ProfileDto
import com.example.healtapp.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MealPlannerUiState(
    val loading: Boolean = true,
    val loadError: String? = null,
    val saved: MealPreferencesDto? = null,
    val profile: ProfileDto? = null,
    val step: Int? = null,
    val draft: MealPreferencesDto? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
)

@HiltViewModel
class MealPlannerViewModel @Inject constructor(
    private val preferences: MealPreferencesRemote,
    private val profiles: ProfileRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MealPlannerUiState())
    val uiState: StateFlow<MealPlannerUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null

    init {
        reload()
    }

    fun reload() {
        if (loadJob?.isActive == true || _uiState.value.saving) return
        _uiState.update { it.copy(loading = true, loadError = null) }
        loadJob = viewModelScope.launch {
            val profile = async { profiles.getMyProfile().getOrNull() }
            val result = preferences.load()
            val foundProfile = profile.await()
            result.onSuccess { saved ->
                _uiState.update { state ->
                    state.copy(
                        loading = false,
                        saved = saved,
                        profile = foundProfile,
                        step = if (saved == null) state.step ?: 0 else state.step,
                        draft = if (saved == null) state.draft ?: MealPreferencesDto(
                            diet_style = if (foundProfile?.is_vegetarian == true) "vegetarian" else "balanced",
                        ) else state.draft,
                    )
                }
            }.onFailure {
                _uiState.update { state -> state.copy(
                    loading = false,
                    profile = foundProfile,
                    loadError = "Не удалось загрузить параметры питания. Попробуйте ещё раз.",
                ) }
            }
        }
    }

    fun beginEdit() {
        _uiState.update { state ->
            val saved = state.saved ?: return@update state
            state.copy(draft = saved, step = 0, saveError = null)
        }
    }

    fun updateDraft(transform: (MealPreferencesDto) -> MealPreferencesDto) {
        _uiState.update { state ->
            val draft = state.draft ?: return@update state
            if (state.saving) state else state.copy(draft = transform(draft), saveError = null)
        }
    }

    fun next() {
        _uiState.update { state ->
            val step = state.step ?: return@update state
            val draft = state.draft ?: return@update state
            if (state.saving || step >= MEAL_QUESTIONNAIRE_STEPS - 1 ||
                (step == 6 && draft.meal_slots.size < MIN_PLANNED_MEAL_SLOTS)
            ) state else state.copy(step = step + 1, saveError = null)
        }
    }

    /** Returns false when Back should leave the whole feature, not switch an internal step. */
    fun back(): Boolean {
        val state = _uiState.value
        if (state.saving) return true
        val step = state.step ?: return false
        if (step > 0) _uiState.update { it.copy(step = step - 1, saveError = null) }
        else if (state.saved != null) _uiState.update { it.copy(step = null, draft = null, saveError = null) }
        else return false
        return true
    }

    fun confirm() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.saving || state.step != MEAL_QUESTIONNAIRE_STEPS - 1 || !draft.mealPreferencesValid()) return
        _uiState.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            preferences.save(draft.normalizedMealSlots())
                .onSuccess { saved ->
                    _uiState.update { it.copy(
                        saved = saved, step = null, draft = null, saving = false, saveError = null,
                    ) }
                }.onFailure {
                    _uiState.update { state -> state.copy(
                        saving = false,
                        saveError = "Не удалось сохранить параметры. Ответы остались в анкете.",
                    ) }
                }
        }
    }
}
