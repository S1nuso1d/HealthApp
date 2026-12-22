package com.example.healtapp.features.hydration.presentation

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.data.network.dto.hydration.HydrationDto
import com.example.healtapp.features.nutrition.presentation.nutritionRecordDate
import com.example.healtapp.features.nutrition.presentation.nutritionWriteTime
import java.time.LocalDate
import com.example.healtapp.data.network.offline.OfflineActionQueue
import com.example.healtapp.data.network.offline.OfflineReplayGate
import com.google.gson.Gson
import com.example.healtapp.data.preferences.HydrationPrefs
import com.example.healtapp.data.preferences.PendingSyncStore
import com.example.healtapp.widget.withObservedWater
import com.example.healtapp.widget.observedWaterFor
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.data.sync.PendingSyncFlusher
import com.example.healtapp.domain.repository.HydrationRepository
import com.example.healtapp.domain.repository.ProfileRepository
import com.example.healtapp.widget.refreshAllWidgets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HydrationViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val repository: HydrationRepository,
    private val profileRepository: ProfileRepository,
    private val pendingSyncStore: PendingSyncStore,
    private val pendingSyncFlusher: PendingSyncFlusher,
    private val offlineActionQueue: OfflineActionQueue,
    private val replayGate: OfflineReplayGate,
    private val gson: Gson,
    private val widgetSnapshotStore: WidgetSnapshotStore,
    private val hydrationPrefs: HydrationPrefs,
    private val recoveryModePrefs: com.example.healtapp.data.preferences.RecoveryModePrefs,
    private val workoutWaterBoostPrefs: com.example.healtapp.data.preferences.WorkoutWaterBoostPrefs,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HydrationUiState())
    val uiState: StateFlow<HydrationUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var diaryHistoryJob: Job? = null
    private var diaryHistoryRequested = false

    init {
        viewModelScope.launch {
            hydrationPrefs.customQuickAmountsFlow.collect { custom ->
                _uiState.update { it.copy(customQuickAmounts = custom) }
            }
        }
        viewModelScope.launch {
            AppRefreshBus.events.collect {
                load()
                if (diaryHistoryRequested) loadDiaryHistory(force = true)
            }
        }
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            if (_uiState.value.confirmedWaterToday == null) {
                val pending = loadPendingWater()
                _uiState.update { it.copy(pendingWater = pending) }
            }
            runCatching { pendingSyncFlusher.flush() }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
            }

            val referenceTarget = profileRepository.getMyProfile().getOrNull()
                ?.target_water_ml?.toInt()?.takeIf { it > 0 }
            val waterTarget = recoveryModePrefs.waterTarget(referenceTarget ?: 2500) + workoutWaterBoostPrefs.extraMlToday()
            _uiState.update { it.copy(diaryReferenceTarget = referenceTarget) }

            val widgetScope = widgetSnapshotStore.captureScope()
            val result = repository.getTodayHydrationSummary()

            val pending = loadPendingWater()
            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        confirmedWaterToday = summary.total_ml,
                        todayRecords = summary.records,
                        target = waterTarget,
                        pendingWater = pending,
                    )
                }
                if (widgetScope != null) {
                    val water = summary.observedWaterFor(widgetScope.account.userId, widgetScope.date.toString())
                    widgetSnapshotStore.update(widgetScope) { current ->
                        (water?.let(current::withObservedWater) ?: current).copy(waterGoalMl = referenceTarget ?: 0)
                    }
                    refreshAllWidgets(appContext)
                }
            }.onFailure { throwable ->
                if (throwable is kotlinx.coroutines.CancellationException) throw throwable
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pendingWater = pending,
                        error = UserFacingMessages.fromThrowable(throwable, "Не удалось загрузить данные по воде"),
                    )
                }
            }
        }
    }

    fun loadDiaryHistory(force: Boolean = false) {
        diaryHistoryRequested = true
        if (!force && (_uiState.value.diaryHistory != null || diaryHistoryJob?.isActive == true)) return
        diaryHistoryJob?.cancel()
        diaryHistoryJob = viewModelScope.launch {
            _uiState.update { it.copy(diaryHistoryLoading = true, diaryHistoryLoadError = null) }
            val result = repository.getHydrationHistory()
            currentCoroutineContext().ensureActive()
            result.onSuccess { rows ->
                _uiState.update { it.copy(diaryHistory = rows, diaryHistoryLoading = false) }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(diaryHistoryLoading = false, diaryHistoryLoadError =
                        UserFacingMessages.fromThrowable(error, "Не удалось загрузить историю воды"))
                }
            }
        }
    }

    suspend fun pendingDiaryWater(date: LocalDate): Int = loadPendingWater(date).todayMl

    fun clearDiaryWaterError() {
        _uiState.update { it.copy(diaryHistoryWriteError = null) }
    }

    fun saveDiaryWaterRecord(record: HydrationDto, date: LocalDate, amount: Int?, onSuccess: () -> Unit) {
        if (_uiState.value.diaryHistorySaving || date.isAfter(LocalDate.now()) ||
            nutritionRecordDate(record.record_time) != date || record.id <= 0 ||
            record.source != "manual" ||
            (amount != null && amount !in 1..10000)
        ) return
        _uiState.update { it.copy(diaryHistorySaving = true, diaryHistoryWriteError = null) }
        viewModelScope.launch {
            val result = if (amount == null) repository.deleteHydration(record.id)
                else repository.updateHydration(record.id, amount, record.record_time, source = record.source).map { Unit }
            currentCoroutineContext().ensureActive()
            result.onSuccess {
                _uiState.update { it.copy(diaryHistorySaving = false) }
                onSuccess()
                AppRefreshBus.notifyDataChanged()
            }.onFailure { failure ->
                _uiState.update { it.copy(diaryHistorySaving = false, diaryHistoryWriteError =
                    UserFacingMessages.fromThrowable(failure, "Не удалось изменить запись воды")) }
            }
        }
    }

    private suspend fun loadPendingWater(date: LocalDate = LocalDate.now()): PendingWaterState = withContext(Dispatchers.IO) {
        pendingWaterForSession(
            actions = offlineActionQueue.getActions(),
            legacy = pendingSyncStore.load().hydration,
            session = replayGate.currentScope(),
            today = date,
            gson = gson,
        )
    }

    fun setAmountWheelVisible(visible: Boolean) {
        _uiState.update {
            if (it.savingWater) it else it.copy(showAmountWheel = visible, waterSaveError = null)
        }
    }

    fun addWater(amount: Int) = addWaterAt(amount, null)

    fun addWaterForDiaryDate(amount: Int, date: LocalDate) {
        val at = nutritionWriteTime(date) ?: return
        addWaterAt(amount, at)
    }

    private fun addWaterAt(amount: Int, recordTimeIso: String?) {
        if (amount <= 0 || _uiState.value.savingWater) return
        _uiState.update { it.copy(savingWater = true, waterSaveError = null, error = null) }
        viewModelScope.launch {
            val result = repository.addHydration(amount, recordTimeIso)
            result.onSuccess { record ->
                // The repository already queues a write when the connection cannot be established.
                val queued = record.source == "offline"
                val pending = if (queued) loadPendingWater() else null
                _uiState.update {
                    it.copy(
                        savingWater = false,
                        showAmountWheel = false,
                        progressCelebrateToken = it.progressCelebrateToken + 1,
                        pendingWater = pending ?: it.pendingWater,
                        diaryPendingRevision = if (queued) it.diaryPendingRevision + 1 else it.diaryPendingRevision,
                    )
                }
                if (!queued) AppRefreshBus.notifyDataChanged()
            }.onFailure { failure ->
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                val message = if (failure is java.io.IOException) {
                    "Нет подтверждения. Проверьте историю воды перед повторной отправкой."
                } else {
                    UserFacingMessages.fromThrowable(failure, "Не удалось сохранить воду. Повторите попытку.")
                }
                _uiState.update {
                    it.copy(
                        savingWater = false,
                        waterSaveError = message.takeIf { _ -> it.showAmountWheel },
                        error = message.takeUnless { _ -> it.showAmountWheel },
                    )
                }
            }
        }
    }

    fun updateRecord(id: Int, amountMl: Int, recordTimeIso: String?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            repository.updateHydration(id, amountMl, recordTimeIso)
                .onSuccess {
                    load()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Не удалось обновить запись",
                    )
                }
        }
    }

    fun deleteRecord(id: Int) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            repository.deleteHydration(id)
                .onSuccess {
                    load()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Не удалось удалить запись",
                    )
                }
        }
    }

    fun addCustomQuickAmount(ml: Int) {
        viewModelScope.launch {
            val ok = hydrationPrefs.addCustomQuickAmount(ml)
            if (!ok) {
                _uiState.update {
                    it.copy(
                        error = when {
                            ml !in HydrationPrefs.MIN_ML..HydrationPrefs.MAX_ML ->
                                "Укажите объём от ${HydrationPrefs.MIN_ML} до ${HydrationPrefs.MAX_ML} мл"
                            it.customQuickAmounts.size >= HydrationPrefs.MAX_CUSTOM_BUTTONS ->
                                "Можно сохранить не больше ${HydrationPrefs.MAX_CUSTOM_BUTTONS} своих кнопок"
                            else -> "Такая кнопка уже есть в быстром добавлении"
                        },
                    )
                }
            }
        }
    }

    fun removeCustomQuickAmount(ml: Int) {
        viewModelScope.launch {
            hydrationPrefs.removeCustomQuickAmount(ml)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
