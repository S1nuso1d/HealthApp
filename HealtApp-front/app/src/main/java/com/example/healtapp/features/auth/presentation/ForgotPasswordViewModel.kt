package com.example.healtapp.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ForgotPasswordUiState(
    val email: String = "",
    val code: String = "",
    val newPassword: String = "",
    /** false — вводим email, true — код отправлен и вводим код + новый пароль. */
    val codeSent: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null,
    val passwordChanged: Boolean = false,
)

@HiltViewModel
class ForgotPasswordViewModel @Inject constructor(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ForgotPasswordUiState())
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    fun updateEmail(value: String) {
        _uiState.value = _uiState.value.copy(email = value, error = null, infoMessage = null)
    }

    fun updateCode(value: String) {
        _uiState.value = _uiState.value.copy(
            code = value.filter { it.isDigit() }.take(6),
            error = null,
        )
    }

    fun updateNewPassword(value: String) {
        _uiState.value = _uiState.value.copy(newPassword = value, error = null)
    }

    /** Вернуться к вводу email (например, если ошиблись адресом). */
    fun backToEmail() {
        _uiState.value = _uiState.value.copy(
            codeSent = false,
            code = "",
            newPassword = "",
            error = null,
            infoMessage = null,
        )
    }

    /** Шаг 1: отправить код на почту. Пароль при этом не меняется. */
    fun sendCode() {
        val email = _uiState.value.email.trim()
        if (email.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "Введи email")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null, infoMessage = null)

            authRepository.forgotPassword(email)
                .onSuccess { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        codeSent = true,
                        infoMessage = message,
                        error = null,
                    )
                }
                .onFailure { t ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = UserFacingMessages.fromThrowable(t, "Не удалось отправить запрос"),
                    )
                }
        }
    }

    /** Шаг 2: проверить код и задать новый пароль. */
    fun resetPassword() {
        val state = _uiState.value
        if (state.code.length != 6) {
            _uiState.value = state.copy(error = "Введи 6-значный код из письма")
            return
        }
        if (state.newPassword.length < 6) {
            _uiState.value = state.copy(error = "Пароль должен быть не короче 6 символов")
            return
        }
        // bcrypt принимает не более 72 байт (кириллица — по 2 байта на символ)
        if (state.newPassword.toByteArray(Charsets.UTF_8).size > 72) {
            _uiState.value = state.copy(error = "Пароль слишком длинный (не более 72 байт)")
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)

            authRepository.resetPassword(state.email, state.code, state.newPassword)
                .onSuccess { message ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        passwordChanged = true,
                        infoMessage = message,
                        error = null,
                        newPassword = "",
                    )
                }
                .onFailure { t ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = UserFacingMessages.fromThrowable(t, "Не удалось изменить пароль"),
                    )
                }
        }
    }
}
