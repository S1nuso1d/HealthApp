package com.example.healtapp.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import com.example.healtapp.core.common.AvatarJpegBytes
import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.domain.repository.AuthRepository
import com.example.healtapp.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()
    private var nicknameCheckJob: Job? = null

    fun onEvent(event: AuthEvent) {
        if (_uiState.value.isLoading) return
        when (event) {
            is AuthEvent.EmailChanged -> {
                _uiState.value = _uiState.value.copy(email = event.value, error = null, infoMessage = null)
            }
            is AuthEvent.PasswordChanged -> {
                _uiState.value = _uiState.value.copy(password = event.value, error = null)
            }
            is AuthEvent.RepeatPasswordChanged -> {
                _uiState.value = _uiState.value.copy(repeatPassword = event.value, error = null)
            }
            is AuthEvent.VerificationCodeChanged -> {
                val filtered = event.value.filter { it in '0'..'9' }.take(6)
                _uiState.value = _uiState.value.copy(verificationCode = filtered, error = null)
            }
            is AuthEvent.FirstNameChanged -> {
                _uiState.value = _uiState.value.copy(firstName = event.value, error = null)
            }
            is AuthEvent.LastNameChanged -> {
                _uiState.value = _uiState.value.copy(lastName = event.value, error = null)
            }
            is AuthEvent.NicknameChanged -> onNicknameChanged(event.value)
            is AuthEvent.SexChanged -> {
                _uiState.value = _uiState.value.copy(sex = event.value, error = null)
            }
            is AuthEvent.HeightChanged -> {
                _uiState.value = _uiState.value.copy(height = event.value, error = null)
            }
            is AuthEvent.WeightChanged -> {
                _uiState.value = _uiState.value.copy(weight = event.value, error = null)
            }
            is AuthEvent.BirthDateChanged -> {
                _uiState.value = _uiState.value.copy(birthDate = event.value, error = null)
            }
            is AuthEvent.LegalAcceptedChanged -> {
                _uiState.value = _uiState.value.copy(acceptedLegal = event.accepted, error = null)
            }
            is AuthEvent.AvatarChanged -> {
                _uiState.value = _uiState.value.copy(avatarUri = event.uri)
            }
            AuthEvent.SubmitLogin -> login()
            AuthEvent.SubmitRegisterNext -> advanceRegisterStep()
            AuthEvent.SubmitRegisterBack -> goBackRegisterStep()
            AuthEvent.SubmitRegisterSendCode -> sendRegistrationCode()
            AuthEvent.SubmitRegisterConfirm -> confirmRegistration()
            AuthEvent.RegisterEditCredentials -> {
                _uiState.value = _uiState.value.copy(
                    registerStep = RegisterStep.Credentials,
                    verificationCode = "",
                    error = null,
                    infoMessage = null,
                )
            }
        }
    }

    private fun onNicknameChanged(value: String) {
        _uiState.value = _uiState.value.copy(
            nickname = value,
            nicknameError = null,
            nicknameChecking = false,
            error = null,
        )
        nicknameCheckJob?.cancel()
        val trimmed = value.trim()
        if (trimmed.length < 3) return
        nicknameCheckJob = viewModelScope.launch {
            delay(450)
            _uiState.value = _uiState.value.copy(nicknameChecking = true)
            authRepository.checkNickname(trimmed)
                .onSuccess { availability ->
                    _uiState.value = _uiState.value.copy(
                        nicknameChecking = false,
                        nicknameError = if (availability.available) {
                            null
                        } else {
                            availability.message ?: "Этот никнейм уже занят"
                        },
                    )
                }
                .onFailure {
                    _uiState.value = _uiState.value.copy(nicknameChecking = false)
                }
        }
    }

    private fun login() {
        val state = _uiState.value
        if (state.isLoading) return
        if (state.email.isBlank() || state.password.isBlank()) {
            _uiState.value = state.copy(error = "Заполни email и пароль")
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            authRepository.login(state.email.trim(), state.password)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(isLoading = false, isAuthorized = true, error = null)
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = UserFacingMessages.fromThrowable(throwable, "Ошибка входа"),
                    )
                }
        }
    }

    private fun advanceRegisterStep() {
        val state = _uiState.value
        when (state.registerStep) {
            RegisterStep.Credentials -> sendRegistrationCode()
            RegisterStep.Verify -> {
                if (state.verificationCode.length < 6) {
                    _uiState.value = state.copy(error = "Введите 6-значный код из письма")
                } else {
                    _uiState.value = state.copy(registerStep = RegisterStep.Profile, error = null)
                }
            }
            RegisterStep.Profile -> confirmRegistration()
        }
    }

    private fun validateProfileStep(state: AuthUiState): String? {
        if (state.firstName.isBlank()) {
            return "Укажите имя"
        }
        if (state.lastName.isBlank()) {
            return "Укажите фамилию"
        }
        val height = parseRegistrationMeasurement(state.height, 100f..250f)
        if (height == null) {
            return "Укажите рост от 100 до 250 см"
        }
        val weight = parseRegistrationMeasurement(state.weight, 30f..300f)
        if (weight == null) {
            return "Укажите вес от 30 до 300 кг"
        }
        if (AuthRegistrationMapper.ageAtRegistration(state.birthDate) == null) {
            return "Укажите корректную дату рождения"
        }
        if (state.sex !in setOf(Constants.Sex.MALE, Constants.Sex.FEMALE)) {
            return "Укажите пол"
        }
        if (state.nicknameError != null) {
            return state.nicknameError
        }
        if (state.nicknameChecking) {
            return "Подождите — проверяем никнейм"
        }
        return null
    }

    private fun goBackRegisterStep() {
        val state = _uiState.value
        val previous = when (state.registerStep) {
            RegisterStep.Credentials -> null
            RegisterStep.Verify -> RegisterStep.Credentials
            RegisterStep.Profile -> RegisterStep.Verify
        }
        if (previous != null) {
            _uiState.value = state.copy(registerStep = previous, error = null, infoMessage = null)
        }
    }

    private fun sendRegistrationCode() {
        val state = _uiState.value
        if (state.isLoading) return
        if (!state.acceptedLegal) {
            _uiState.value = state.copy(error = "Ознакомьтесь с политикой и условиями использования")
            return
        }
        if (state.email.isBlank() || state.password.isBlank() || state.repeatPassword.isBlank()) {
            _uiState.value = state.copy(error = "Заполни email и пароль")
            return
        }
        if (state.password != state.repeatPassword) {
            _uiState.value = state.copy(error = "Пароли не совпадают")
            return
        }
        newPasswordValidationError(state.password)?.let { error ->
            _uiState.value = state.copy(error = error)
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null, infoMessage = null)
            authRepository.sendRegistrationCode(state.email.trim(), state.password)
                .onSuccess {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        registerStep = RegisterStep.Verify,
                        verificationCode = "",
                        error = null,
                        infoMessage = null,
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = UserFacingMessages.fromThrowable(throwable, "Не удалось отправить код"),
                    )
                }
        }
    }

    private fun confirmRegistration() {
        val state = _uiState.value
        if (state.isLoading) return
        if (state.registerStep != RegisterStep.Profile || !state.acceptedLegal) return
        validateProfileStep(state)?.let { message ->
            _uiState.value = state.copy(error = message)
            return
        }
        if (state.verificationCode.length < 6) {
            _uiState.value = state.copy(error = "Введи 6-значный код из письма")
            return
        }

        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            val profile = AuthRegistrationMapper.buildProfileDraft(state)
            authRepository.confirmRegistration(
                email = state.email.trim(),
                password = state.password,
                code = state.verificationCode,
                profile = profile,
            )
                .onSuccess {
                    val avatarFailed = state.avatarUri?.let { uri ->
                        try {
                            withContext(Dispatchers.IO) {
                                val bytes = AvatarJpegBytes.fromUri(context, uri)
                                profileRepository.uploadAvatar(bytes, "image/jpeg").getOrThrow()
                            }
                            false
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            true
                        }
                    } ?: false
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = null,
                        avatarUploadFailed = avatarFailed,
                        avatarUri = null,
                        isAuthorized = true,
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = UserFacingMessages.fromThrowable(
                            throwable,
                            "Неверный код или ошибка сервера",
                        ),
                    )
                }
        }
    }

    fun consumeAuthorization() {
        _uiState.value = _uiState.value.copy(isAuthorized = false)
    }
}
