package com.example.healtapp.features.hydration.presentation

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.preferences.HydrationPrefs
import com.example.healtapp.data.preferences.PendingSyncStore
import com.example.healtapp.data.preferences.WidgetSnapshot
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.data.sync.PendingSyncFlusher
import com.example.healtapp.domain.repository.HydrationRepository
import com.example.healtapp.domain.repository.ProfileRepository
import com.example.healtapp.widget.refreshAllWidgets
import dagger.hilt.android.lifecycle.HiltViewModel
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
    private val widgetSnapshotStore: WidgetSnapshotStore,
    private val hydrationPrefs: HydrationPrefs,
    private val recoveryModePrefs: com.example.healtapp.data.preferences.RecoveryModePrefs,
    private val workoutWaterBoostPrefs: com.example.healtapp.data.preferences.WorkoutWaterBoostPrefs,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HydrationUiState())
    val uiState: StateFlow<HydrationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            hydrationPrefs.customQuickAmountsFlow.collect { custom ->
                _uiState.update { it.copy(customQuickAmounts = custom) }
            }
        }
        viewModelScope.launch {
            AppRefreshBus.events.collect { load() }
        }
        load()
    }

    fun load() {
        viewModelScope.launch {
            pendingSyncFlusher.flush()
            val pendingCount = pendingSyncStore.load().hydration.size + pendingSyncStore.load().meals.size
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null,
                pendingSyncCount = pendingCount,
            )

            val waterTarget = recoveryModePrefs.waterTarget(
                profileRepository.getMyProfile()
                    .getOrNull()
                    ?.target_water_ml
                    ?.toInt()
                    ?.takeIf { it > 0 }
                    ?: 2500,
            ) + workoutWaterBoostPrefs.extraMlToday()

            val result = repository.getTodayHydrationSummary()

            result.onSuccess { summary ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    waterToday = summary.total_ml,
                    todayRecords = summary.records,
                    target = waterTarget,
                )
                val snap = widgetSnapshotStore.load() ?: WidgetSnapshot()
                widgetSnapshotStore.save(snap.copy(waterMl = summary.total_ml))
                refreshAllWidgets(appContext)
            }.onFailure { throwable ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = throwable.message ?: "Не удалось загрузить данные по воде"
                )
            }
        }
    }

    fun setAmountWheelVisible(visible: Boolean) {
        _uiState.update {
            if (it.savingWater) it else it.copy(showAmountWheel = visible, waterSaveError = null)
        }
    }

    fun addWater(amount: Int) {
        if (amount <= 0 || _uiState.value.savingWater) return
        _uiState.update { it.copy(savingWater = true, waterSaveError = null, error = null) }
        viewModelScope.launch {
            val result = repository.addHydration(amount)
            result.onSuccess { record ->
                // The repository already queues a write when the connection cannot be established.
                val queued = record.source == "offline"
                _uiState.update {
                    it.copy(
                        savingWater = false,
                        showAmountWheel = false,
                        progressCelebrateToken = it.progressCelebrateToken + 1,
                        waterToday = if (queued) it.waterToday + amount else it.waterToday,
                    )
                }
                if (queued) {
                    val snap = widgetSnapshotStore.load() ?: WidgetSnapshot()
                    widgetSnapshotStore.save(snap.copy(waterMl = _uiState.value.waterToday))
                    refreshAllWidgets(appContext)
                } else {
                    AppRefreshBus.notifyDataChanged()
                }
            }.onFailure { failure ->
                if (failure is kotlinx.coroutines.CancellationException) throw failure
                val message = if (failure is java.io.IOException) {
                    "Нет подтверждения. Проверьте историю воды перед повторной отправкой."
                } else {
                    "Не удалось сохранить воду. Проверьте объём и повторите попытку."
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
