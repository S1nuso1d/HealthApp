package com.example.healtapp.features.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.healthconnect.HealthConnectReader
import com.example.healtapp.data.healthconnect.HealthConnectAccount
import com.example.healtapp.data.healthconnect.HealthConnectConsent
import com.example.healtapp.data.healthconnect.HealthConnectConsentRequired
import com.example.healtapp.data.healthconnect.StepSourceDiagnostics
import com.example.healtapp.data.network.api.IntegrationsApi
import com.example.healtapp.data.network.dto.integrations.FatSecretLinkDto
import com.example.healtapp.domain.repository.ImportRepository
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class IntegrationsUiState(
    val healthConnectSupported: Boolean = false,
    val healthConnectNeedsProviderUpdate: Boolean = false,
    val healthConnectCanRequestPermissions: Boolean = false,
    val healthConnectPermissionsGranted: Boolean = false,
    val healthConnectAccount: HealthConnectAccount? = null,
    val healthConnectConsentEnabled: Boolean = false,
    val lastHealthConnectImportAt: Instant? = null,
    val fatSecretToken: String = "",
    val fatSecretSecret: String = "",
    val fatSecretSearchQuery: String = "",
    val isBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val fatSecretPreview: String? = null,
)

@HiltViewModel
class IntegrationsViewModel @Inject constructor(
    private val healthConnectReader: HealthConnectReader,
    private val healthConnectConsent: HealthConnectConsent,
    private val importRepository: ImportRepository,
    private val integrationsApi: IntegrationsApi,
) : ViewModel() {

    private val gson = Gson()
    private var stepSourceJob: Job? = null
    private var permissionsJob: Job? = null
    private val _stepSources = MutableStateFlow<StepSourceDiagnostics>(StepSourceDiagnostics.NotChecked)
    internal val stepSources = _stepSources.asStateFlow()

    internal fun checkStepSources() {
        if (!_uiState.value.healthConnectConsentEnabled) return
        stepSourceJob?.cancel()
        _stepSources.value = StepSourceDiagnostics.Checking
        stepSourceJob = viewModelScope.launch {
            _stepSources.value = try {
                healthConnectReader.observedStepWriters()
            } catch (e: CancellationException) {
                throw e
            } catch (_: HealthConnectConsentRequired) {
                StepSourceDiagnostics.NotChecked
            } catch (_: SecurityException) {
                StepSourceDiagnostics.PermissionRequired
            } catch (_: Exception) {
                StepSourceDiagnostics.Error
            }
        }
    }

    private val _uiState = MutableStateFlow(IntegrationsUiState())
    val uiState: StateFlow<IntegrationsUiState> = _uiState.asStateFlow()

    init {
        refreshHealthConnectAvailability()
        viewModelScope.launch {
            healthConnectConsent.states.collect { state ->
                _uiState.update {
                    it.copy(
                        healthConnectAccount = state.account,
                        healthConnectConsentEnabled = state.grantId != null,
                        healthConnectPermissionsGranted = false,
                        lastHealthConnectImportAt = null,
                        message = null,
                    )
                }
                refreshHealthConnectPermissions()
            }
        }
    }

    fun setHealthConnectConsent(account: HealthConnectAccount, enabled: Boolean) {
        viewModelScope.launch {
            if (healthConnectConsent.setEnabled(account, enabled)) {
                AppRefreshBus.notifyDataChanged()
            } else {
                _uiState.update { it.copy(error = "Аккаунт изменился. Откройте настройки заново.") }
            }
        }
    }

    fun refreshHealthConnectAvailability() {
        _uiState.update {
            it.copy(
                healthConnectSupported = healthConnectReader.isSupported(),
                healthConnectNeedsProviderUpdate = healthConnectReader.needsProviderUpdate(),
                healthConnectCanRequestPermissions = healthConnectReader.canRequestPermissions(),
            )
        }
    }

    fun refreshHealthConnectPermissions() {
        stepSourceJob?.cancel()
        _stepSources.value = StepSourceDiagnostics.NotChecked
        permissionsJob?.cancel()
        if (!_uiState.value.healthConnectConsentEnabled || !healthConnectReader.canRequestPermissions()) {
            _uiState.update { it.copy(healthConnectPermissionsGranted = false) }
            return
        }
        permissionsJob = viewModelScope.launch {
            val ok = runCatching { healthConnectReader.hasImportableReadPermissions() }
                .getOrDefault(false)
            _uiState.update { it.copy(healthConnectPermissionsGranted = ok) }
        }
    }

    fun reportHealthConnectPermissionError(message: String) {
        _uiState.update { it.copy(error = message) }
    }

    fun updateFatSecretToken(v: String) {
        _uiState.update { it.copy(fatSecretToken = v, error = null) }
    }

    fun updateFatSecretSecret(v: String) {
        _uiState.update { it.copy(fatSecretSecret = v, error = null) }
    }

    fun updateFatSecretSearchQuery(v: String) {
        _uiState.update { it.copy(fatSecretSearchQuery = v, error = null) }
    }

    fun syncFromHealthConnect(days: Int = 30) {
        viewModelScope.launch {
            if (_uiState.value.isBusy) return@launch
            val grant = healthConnectConsent.grant() ?: return@launch
            if (grant.account != _uiState.value.healthConnectAccount) return@launch
            _uiState.update { it.copy(isBusy = true, message = null, error = null) }
            importRepository.importHealthConnectRecords { healthConnectReader.readRecordSnapshot(days) }
                .onSuccess { res ->
                    if (healthConnectConsent.grant() != grant) {
                        _uiState.update { it.copy(isBusy = false) }
                        return@onSuccess
                    }
                    val msg = buildString {
                        append(
                            when {
                                res.applied > 0 -> "Сон: ${res.sleeps_created}, активность: ${res.activities_created}, питание: ${res.meals_created}, показатели: ${res.health_samples_created}"
                                res.errors.isEmpty() && res.warnings.isEmpty() -> "Нет новых записей для импорта. Шаги обновляются на экране «Движение»."
                                else -> "Нет подтверждённых импортированных записей."
                            }
                        )
                        if (res.errors.isNotEmpty()) append("\nНе приняты сервером: ${res.errors.size}")
                        for (warning in res.warnings.take(3)) append("\n$warning")
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            message = msg,
                            fatSecretPreview = null,
                            lastHealthConnectImportAt = if (res.applied > 0 || (res.errors.isEmpty() && res.warnings.isEmpty())) {
                                Instant.now()
                            } else {
                                it.lastHealthConnectImportAt
                            },
                        )
                    }
                    if (res.applied > 0) AppRefreshBus.notifyDataChanged()
                }
                .onFailure { failure ->
                    val message = when {
                        healthConnectConsent.grant() != grant -> null
                        failure is SecurityException -> failure.message
                        else -> "Не удалось выполнить импорт Health Connect"
                    }
                    _uiState.update { it.copy(isBusy = false, error = message) }
                }
        }
    }

    fun linkFatSecret() {
        val s = _uiState.value
        if (s.fatSecretToken.isBlank() || s.fatSecretSecret.isBlank()) {
            _uiState.update { it.copy(error = "Укажи token и secret из OAuth FatSecret") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching {
                integrationsApi.linkFatSecret(
                    FatSecretLinkDto(
                        access_token = s.fatSecretToken.trim(),
                        access_secret = s.fatSecretSecret.trim(),
                    ),
                )
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        message = "FatSecret привязан",
                        fatSecretPreview = null,
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        error = e.message ?: "Не удалось привязать FatSecret",
                    )
                }
            }
        }
    }

    fun unlinkFatSecret() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { integrationsApi.unlinkFatSecret() }
                .onSuccess {
                    _uiState.update {
                        it.copy(isBusy = false, message = "Связь с FatSecret снята", fatSecretPreview = null)
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            error = e.message ?: "Не удалось отвязать",
                        )
                    }
                }
        }
    }

    fun searchFatSecretFoods() {
        val q = _uiState.value.fatSecretSearchQuery.trim()
        if (q.isBlank()) {
            _uiState.update { it.copy(error = "Введи запрос для поиска") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            runCatching { integrationsApi.searchFoods(q) }
                .onSuccess { json ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            fatSecretPreview = gson.toJson(json),
                            message = "Ответ FatSecret (поиск)",
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            error = e.message ?: "Ошибка поиска",
                        )
                    }
                }
        }
    }
}
