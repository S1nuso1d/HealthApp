package com.example.healtapp.features.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.healthconnect.HealthConnectForegroundSync
import com.example.healtapp.data.healthconnect.HealthConnectReader
import com.example.healtapp.data.network.api.IntegrationsApi
import com.example.healtapp.data.network.dto.integrations.FatSecretLinkDto
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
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
    val linked: Boolean = false,
    val backgroundAvailable: Boolean = false,
    val backgroundGranted: Boolean = false,
    val healthConnectPermissionsGranted: Boolean = false,
    val healthConnectGrantedPermissionCount: Int = 0,
    val healthConnectRequiredPermissionCount: Int = HealthConnectReader.requiredReadPermissions().size,
    val healthConnectLastSuccessfulSyncAt: Instant? = null,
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
    private val hcSync: HealthConnectForegroundSync,
    private val integrationsApi: IntegrationsApi,
) : ViewModel() {

    private val gson = Gson()

    private val _uiState = MutableStateFlow(IntegrationsUiState())
    val uiState: StateFlow<IntegrationsUiState> = _uiState.asStateFlow()

    init {
        refreshHealthConnectAvailability()
        refreshHealthConnectPermissions()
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
        viewModelScope.launch {
            val granted = healthConnectReader.grantedReadPermissions()
            val count = granted.intersect(HealthConnectReader.requiredReadPermissions()).size
            val linked = hcSync.linked()
            val last = hcSync.lastSuccess()
            val available = runCatching { healthConnectReader.backgroundAvailable() }.getOrDefault(false)
            _uiState.update {
                it.copy(
                    linked = linked,
                    backgroundAvailable = available,
                    backgroundGranted = available &&
                        androidx.health.connect.client.permission.HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted,
                    healthConnectPermissionsGranted = count > 0,
                    healthConnectGrantedPermissionCount = count,
                    healthConnectLastSuccessfulSyncAt = last,
                )
            }
        }
    }

    fun disconnectHealthConnect() {
        viewModelScope.launch {
            hcSync.disconnect()
            _uiState.update { it.copy(linked = false, message = "Синхронизация отключена", error = null) }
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

    fun syncFromHealthConnect() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(isBusy = true, message = null, error = null) }
        viewModelScope.launch {
            val result = hcSync.connectAndSync()
            _uiState.update {
                it.copy(
                    isBusy = false,
                    message = if (result.isSuccess) "Разрешённые категории синхронизированы" else null,
                    error = if (result.isFailure) "Синхронизация не завершена. Проверьте сеть и доступ, затем повторите." else null,
                )
            }
            refreshHealthConnectPermissions()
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
