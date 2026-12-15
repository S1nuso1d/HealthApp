package com.example.healtapp.features.pills.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.dto.health.PillDto
import com.example.healtapp.data.network.api.HealthDiaryApi
import com.example.healtapp.data.network.dto.health.MedicationIntakeCreateDto
import com.example.healtapp.data.preferences.PillDoseLogStore
import com.example.healtapp.data.preferences.PillDoseStatus
import com.example.healtapp.domain.repository.HealthRepository
import com.example.healtapp.notifications.PillReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PillsUiState(
    val isLoading: Boolean = false,
    val pills: List<PillDto> = emptyList(),
    val todayStatusByPillId: Map<Int, PillDoseStatus> = emptyMap(),
    val adherencePercent: Int? = null,
    val pendingDoseIds: Set<Int> = emptySet(),
    val error: String? = null,
)

@HiltViewModel
class PillsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val healthRepository: HealthRepository,
    private val doseLogStore: PillDoseLogStore,
    private val healthDiaryApi: HealthDiaryApi,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PillsUiState())
    val uiState: StateFlow<PillsUiState> = _uiState.asStateFlow()

    init {
        loadPills()
    }

    fun loadPills() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            healthRepository.getPillReminders()
                .onSuccess { pills ->
                    rescheduleAll(pills)
                    val confirmedIntakes = runCatching {
                        healthDiaryApi.getMedicationIntakes(limit = 200)
                    }.getOrDefault(emptyList())
                    val todayStatuses = buildTodayMap(pills, confirmedIntakes)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pills = pills,
                            todayStatusByPillId = todayStatuses,
                            adherencePercent = doseLogStore.adherencePercent(7),
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
        }
    }

    fun logDose(pillId: Int, status: PillDoseStatus) {
        val current = _uiState.value
        if (pillId in current.pendingDoseIds) return
        if (current.todayStatusByPillId[pillId] == PillDoseStatus.Taken && status == PillDoseStatus.Skipped) {
            _uiState.update {
                it.copy(error = "Фактический приём уже сохранён. Удалить запись можно в истории приёма.")
            }
            return
        }

        if (status == PillDoseStatus.Skipped) {
            doseLogStore.logToday(pillId, status)
            _uiState.update {
                it.copy(
                    todayStatusByPillId = it.todayStatusByPillId + (pillId to status),
                    adherencePercent = doseLogStore.adherencePercent(7),
                    error = null,
                )
            }
            return
        }

        val pill = current.pills.firstOrNull { it.id == pillId } ?: return
        if (current.todayStatusByPillId[pillId] == PillDoseStatus.Taken) return
        _uiState.update { it.copy(pendingDoseIds = it.pendingDoseIds + pillId, error = null) }
        viewModelScope.launch {
            runCatching {
                healthDiaryApi.createMedicationIntake(
                    MedicationIntakeCreateDto(
                        medicationName = pill.name,
                        dosage = pill.dosage,
                        takenAt = Instant.now().toString(),
                        reminderId = pillId,
                    ),
                )
            }.onSuccess {
                doseLogStore.logToday(pillId, PillDoseStatus.Taken)
                _uiState.update { state ->
                    state.copy(
                        pendingDoseIds = state.pendingDoseIds - pillId,
                        todayStatusByPillId = state.todayStatusByPillId + (pillId to PillDoseStatus.Taken),
                        adherencePercent = doseLogStore.adherencePercent(7),
                        error = null,
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        pendingDoseIds = state.pendingDoseIds - pillId,
                        error = error.message?.takeIf(String::isNotBlank)
                            ?: "Не удалось сохранить подтверждение приёма. Проверьте подключение и повторите.",
                    )
                }
            }
        }
    }

    fun addPill(name: String, dosage: String, timeOfDay: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val pill = PillDto(name = name, dosage = dosage, timeOfDay = timeOfDay)
            healthRepository.createPillReminder(pill)
                .onSuccess { newPill ->
                    newPill.id?.let { id ->
                        PillReminderScheduler.schedulePillReminder(
                            context = appContext,
                            pillId = id,
                            name = newPill.name,
                            dosage = newPill.dosage,
                            timeOfDay = newPill.timeOfDay,
                            active = newPill.isActive,
                        )
                    }
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            pills = state.pills + newPill,
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
        }
    }

    fun updatePill(id: Int, name: String, dosage: String, timeOfDay: String, isActive: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val pill = PillDto(id = id, name = name, dosage = dosage, timeOfDay = timeOfDay, isActive = isActive)
            healthRepository.updatePillReminder(id, pill)
                .onSuccess { updatedPill ->
                    PillReminderScheduler.schedulePillReminder(
                        context = appContext,
                        pillId = id,
                        name = updatedPill.name,
                        dosage = updatedPill.dosage,
                        timeOfDay = updatedPill.timeOfDay,
                        active = updatedPill.isActive,
                    )
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            pills = state.pills.map { if (it.id == id) updatedPill else it },
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
        }
    }

    fun deletePill(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            healthRepository.deletePillReminder(id)
                .onSuccess {
                    PillReminderScheduler.cancelPillReminder(appContext, id)
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            pills = state.pills.filter { it.id != id },
                            todayStatusByPillId = state.todayStatusByPillId - id,
                            adherencePercent = doseLogStore.adherencePercent(7),
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.message) }
                }
        }
    }

    private fun rescheduleAll(pills: List<PillDto>) {
        pills.forEach { pill ->
            val id = pill.id ?: return@forEach
            PillReminderScheduler.schedulePillReminder(
                context = appContext,
                pillId = id,
                name = pill.name,
                dosage = pill.dosage,
                timeOfDay = pill.timeOfDay,
                active = pill.isActive,
            )
        }
    }

    private fun buildTodayMap(
        pills: List<PillDto>,
        confirmedIntakes: List<com.example.healtapp.data.network.dto.health.MedicationIntakeDto>,
    ): Map<Int, PillDoseStatus> {
        val today = LocalDate.now(ZoneId.systemDefault())
        val confirmedIds = confirmedIntakes.mapNotNull { intake ->
            val reminderId = intake.reminderId ?: return@mapNotNull null
            val takenToday = runCatching {
                Instant.parse(intake.takenAt).atZone(ZoneId.systemDefault()).toLocalDate() == today
            }.getOrDefault(false)
            reminderId.takeIf { takenToday }
        }.toSet()

        return pills.mapNotNull { pill ->
            val id = pill.id ?: return@mapNotNull null
            when {
                id in confirmedIds -> id to PillDoseStatus.Taken
                doseLogStore.todayStatus(id) != null -> id to doseLogStore.todayStatus(id)!!
                else -> null
            }
        }.toMap()
    }
}
