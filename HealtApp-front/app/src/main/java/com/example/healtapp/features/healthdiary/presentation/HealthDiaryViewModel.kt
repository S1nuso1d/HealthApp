package com.example.healtapp.features.healthdiary.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.api.HealthDiaryApi
import com.example.healtapp.data.network.dto.health.MedicationIntakeDto
import com.example.healtapp.data.network.dto.health.SymptomEntryCreateDto
import com.example.healtapp.data.network.dto.health.SymptomEntryDto
import com.example.healtapp.data.network.dto.health.SymptomEntryUpdateDto
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private val diaryInputFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun toDiaryInput(value: String): String =
    runCatching {
        diaryInputFormatter.format(
            Instant.parse(value).atZone(ZoneId.systemDefault()).toLocalDateTime(),
        )
    }.recoverCatching {
        diaryInputFormatter.format(LocalDateTime.parse(value))
    }.getOrDefault("")

private fun toApiDateTime(value: String): String? =
    runCatching {
        LocalDateTime.parse(value.trim(), diaryInputFormatter)
            .atZone(ZoneId.systemDefault())
            .toOffsetDateTime()
            .toString()
    }.getOrNull()

data class HealthDiaryUiState(
    val symptoms: List<SymptomEntryDto> = emptyList(),
    val medicationIntakes: List<MedicationIntakeDto> = emptyList(),
    val symptom: String = "",
    val severity: Float = 5f,
    val notes: String = "",
    val occurredAt: String = diaryInputFormatter.format(LocalDateTime.now()),
    val editingSymptomId: Int? = null,
    val editSymptom: String = "",
    val editSeverity: Float = 5f,
    val editNotes: String = "",
    val editOccurredAt: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isUpdating: Boolean = false,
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

    fun updateOccurredAt(value: String) = _uiState.update {
        it.copy(occurredAt = value.take(16), error = null)
    }

    fun updateEditSymptom(value: String) = _uiState.update {
        it.copy(editSymptom = value.take(120), error = null)
    }

    fun updateEditSeverity(value: Float) = _uiState.update {
        it.copy(editSeverity = value.coerceIn(1f, 10f))
    }

    fun updateEditNotes(value: String) = _uiState.update {
        it.copy(editNotes = value.take(2000), error = null)
    }

    fun updateEditOccurredAt(value: String) = _uiState.update {
        it.copy(editOccurredAt = value.take(16), error = null)
    }

    fun beginEdit(entry: SymptomEntryDto) {
        _uiState.update {
            it.copy(
                editingSymptomId = entry.id,
                editSymptom = entry.symptom,
                editSeverity = (entry.severity ?: 5).toFloat(),
                editNotes = entry.notes.orEmpty(),
                editOccurredAt = toDiaryInput(entry.occurredAt),
                error = null,
                message = null,
            )
        }
    }

    fun cancelEdit() {
        _uiState.update {
            it.copy(editingSymptomId = null, editSymptom = "", editNotes = "", editOccurredAt = "")
        }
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
        val occurredAt = toApiDateTime(state.occurredAt)
        if (symptom.isBlank()) {
            _uiState.update { it.copy(error = "Укажите симптом") }
            return
        }
        if (occurredAt == null) {
            _uiState.update { it.copy(error = "Введите дату и время в формате ДД.ММ.ГГГГ ЧЧ:ММ") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, message = null) }
            runCatching {
                api.createSymptom(
                    SymptomEntryCreateDto(
                        symptom = symptom,
                        severity = state.severity.toInt(),
                        occurredAt = occurredAt,
                        notes = state.notes.trim().takeIf(String::isNotBlank),
                    ),
                )
            }.onSuccess { created ->
                _uiState.update {
                    it.copy(
                        symptoms = (listOf(created) + it.symptoms).distinctBy(SymptomEntryDto::id)
                            .sortedByDescending { entry -> entry.occurredAt },
                        symptom = "",
                        notes = "",
                        occurredAt = diaryInputFormatter.format(LocalDateTime.now()),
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

    fun saveSymptomEdits() {
        val state = _uiState.value
        val id = state.editingSymptomId ?: return
        val symptom = state.editSymptom.trim()
        val occurredAt = toApiDateTime(state.editOccurredAt)
        if (symptom.isBlank()) {
            _uiState.update { it.copy(error = "Укажите название симптома") }
            return
        }
        if (occurredAt == null) {
            _uiState.update { it.copy(error = "Введите дату и время в формате ДД.ММ.ГГГГ ЧЧ:ММ") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, error = null, message = null) }
            runCatching {
                api.updateSymptom(
                    id,
                    SymptomEntryUpdateDto(
                        symptom = symptom,
                        severity = state.editSeverity.toInt(),
                        occurredAt = occurredAt,
                        notes = state.editNotes.trim().takeIf(String::isNotBlank),
                    ),
                )
            }.onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        symptoms = it.symptoms.map { entry ->
                            if (entry.id == id) updated else entry
                        }.sortedByDescending { entry -> entry.occurredAt },
                        editingSymptomId = null,
                        editSymptom = "",
                        editNotes = "",
                        editOccurredAt = "",
                        isUpdating = false,
                        message = "Изменения сохранены",
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isUpdating = false,
                        error = error.message?.takeIf(String::isNotBlank)
                            ?: "Не удалось изменить запись",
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
                        it.copy(
                            symptoms = it.symptoms.filterNot { entry -> entry.id == id },
                            editingSymptomId = if (it.editingSymptomId == id) null else it.editingSymptomId,
                        )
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
