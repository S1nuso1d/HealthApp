package com.example.healtapp.features.settings.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.core.export.HealthReportExporter
import com.example.healtapp.data.network.api.ExportApi
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DataPrivacyUiState(
    val deletePassword: String = "",
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val deleteSuccessEvent: Boolean = false,
    val isExportingReport: Boolean = false,
    val exportError: String? = null,
)

@HiltViewModel
class DataPrivacyViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val tokenStorage: TokenStorage,
    private val exportApi: ExportApi,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DataPrivacyUiState())
    val uiState: StateFlow<DataPrivacyUiState> = _uiState.asStateFlow()

    fun updateDeletePassword(value: String) {
        _uiState.update { it.copy(deletePassword = value, deleteError = null) }
    }

    fun consumeDeleteSuccess() {
        _uiState.update { it.copy(deleteSuccessEvent = false) }
    }

    fun exportHealthReport() {
        if (_uiState.value.isExportingReport) return
        _uiState.update { it.copy(isExportingReport = true, exportError = null) }
        viewModelScope.launch {
            runCatching {
                val report = exportApi.getReport(30)
                val csv = runCatching { exportApi.getCsv(90).bytes() }.getOrNull()
                HealthReportExporter.shareReport(appContext, report, csv)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(exportError = UserFacingMessages.fromThrowable(error, "Не удалось сформировать отчёт"))
                }
            }
            _uiState.update { it.copy(isExportingReport = false) }
        }
    }

    fun deleteAccount() {
        val pwd = _uiState.value.deletePassword
        if (pwd.isBlank()) {
            _uiState.update {
                it.copy(deleteError = UserFacingMessages.PASSWORD_REQUIRED_TO_DELETE)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(isDeleting = true, deleteError = null)
            }
            authRepository.deleteAccount(pwd)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deletePassword = "",
                            deleteSuccessEvent = true,
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            deleteError = UserFacingMessages.fromThrowable(
                                e,
                                "Не удалось удалить аккаунт",
                            ),
                        )
                    }
                }
        }
    }
}
