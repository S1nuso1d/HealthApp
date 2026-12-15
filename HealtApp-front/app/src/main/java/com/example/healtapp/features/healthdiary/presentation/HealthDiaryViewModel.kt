package com.example.healtapp.features.healthdiary.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.api.HealthDiaryApi
import com.example.healtapp.data.network.dto.health.MedicationIntakeDto
import com.example.healtapp.data.network.dto.health.SymptomEntryCreateDto
import com.example.healtapp.data.network.dto.health.SymptomEntryDto
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HealthDiaryUiState(
    val symptoms: List<SymptomEntryDto> = emptyList(),
    val medicationIntakes: List<MedicationIntakeDto> = emptyList(),
    val symptom: String = "",
    val severity: Float = 5f,
    val notes: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

@HiltViewModel
class HealthDiaryViewModel @Inject constructor(
    private val api: HealthDiaryApi,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HealthDiaryUiState())
    val uiState: StateFlow<HealthDiaryUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun updateSymptom(value: String) = _uiState.update {
        it.copy(symptom = value.take(120), error = null, message = null)
    }

    fun updateSeverity(value: Float) = _uiState.update {
        it.copy(severity = value.coerceIn(1f, 10f))
    }

    fun updateNotes(value: String) = _uiState.update {
        it.copy(notes = value.take(2000), error = null)
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                val symptoms = api.getSymptoms()
                val intakes = api.getMedicationIntakes()
                symptoms to intakes
            }.onSuccess { (symptoms, intakes) ->
                _uiState.update {
                    it.copy(
                        symptoms = symptoms,
                        medicationIntakes = intakes,
                        isLoading = false,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = error.message?.takeIf(String::isNotBlank)
                            ?: "Не удалось загрузить медицинский дневник",
                    )
                }
            }
        }
    }

    fun saveSymptom() {
        val state = _uiState.value
        val symptom = state.symptom.trim()
        if (symptom.isBlank()) {
            _uiState.update { it.copy(error = "Укажите симптом") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, message = null) }
            runCatching {
                api.createSymptom(
                    SymptomEntryCreateDto(
                        symptom = symptom,
                        severity = state.severity.toInt(),
                        occurredAt = Instant.now().toString(),
                        notes = state.notes.trim().takeIf(String::isNotBlank),
                    ),
                )
            }.onSuccess { created ->
                _uiState.update {
                    it.copy(
                        symptoms = (listOf(created) + it.symptoms).distinctBy(SymptomEntryDto::id),
                        symptom = "",
                        notes = "",
                        isSaving = false,
                        message = "Симптом сохранён",
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = error.message?.takeIf(String::isNotBlank)
                            ?: "Не удалось сохранить симптом",
                    )
                }
            }
        }
    }

    fun deleteSymptom(id: Int) {
        viewModelScope.launch {
            runCatching { api.deleteSymptom(id) }
                .onSuccess {
                    _uiState.update {
                        it.copy(symptoms = it.symptoms.filterNot { entry -> entry.id == id })
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(error = error.message?.takeIf(String::isNotBlank) ?: "Не удалось удалить запись")
                    }
                }
        }
    }

    fun deleteMedicationIntake(id: Int) {
        viewModelScope.launch {
            runCatching { api.deleteMedicationIntake(id) }
                .onSuccess {
                    _uiState.update {
                        it.copy(medicationIntakes = it.medicationIntakes.filterNot { entry -> entry.id == id })
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(error = error.message?.takeIf(String::isNotBlank) ?: "Не удалось удалить запись")
                    }
                }
        }
    }
}
