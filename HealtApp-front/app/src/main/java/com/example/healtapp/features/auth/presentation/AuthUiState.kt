package com.example.healtapp.features.auth.presentation


data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val repeatPassword: String = "",
    val verificationCode: String = "",
    val registerStep: RegisterStep = RegisterStep.Credentials,
    val firstName: String = "",
    val lastName: String = "",
    val nickname: String = "",
    val nicknameError: String? = null,
    val nicknameChecking: Boolean = false,
    val sex: String = "",
    val height: String = "",
    val weight: String = "",
    val birthDate: String = "",
    val acceptedLegal: Boolean = false,
    val avatarUri: android.net.Uri? = null,
    val avatarUploadFailed: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val infoMessage: String? = null,
    val isAuthorized: Boolean = false,
) {
    val awaitingEmailVerification: Boolean
        get() = registerStep == RegisterStep.Verify
}
