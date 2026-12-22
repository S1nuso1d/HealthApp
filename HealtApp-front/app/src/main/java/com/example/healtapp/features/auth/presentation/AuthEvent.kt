package com.example.healtapp.features.auth.presentation

sealed interface AuthEvent {
    data class EmailChanged(val value: String) : AuthEvent
    data class PasswordChanged(val value: String) : AuthEvent
    data class RepeatPasswordChanged(val value: String) : AuthEvent
    data class VerificationCodeChanged(val value: String) : AuthEvent
    data class FirstNameChanged(val value: String) : AuthEvent
    data class LastNameChanged(val value: String) : AuthEvent
    data class NicknameChanged(val value: String) : AuthEvent
    data class SexChanged(val value: String) : AuthEvent
    data class HeightChanged(val value: String) : AuthEvent
    data class WeightChanged(val value: String) : AuthEvent
    data class LegalAcceptedChanged(val accepted: Boolean) : AuthEvent
    data class AvatarChanged(val uri: android.net.Uri?) : AuthEvent
    data class BirthDateChanged(val value: String) : AuthEvent
    data object SubmitLogin : AuthEvent
    data object SubmitRegisterNext : AuthEvent
    data object SubmitRegisterBack : AuthEvent
    data object SubmitRegisterSendCode : AuthEvent
    data object SubmitRegisterConfirm : AuthEvent
    data object RegisterEditCredentials : AuthEvent
}
