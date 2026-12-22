package com.example.healtapp.features.auth.presentation

internal fun parseRegistrationMeasurement(raw: String, allowed: ClosedFloatingPointRange<Float>): Float? =
    raw.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it in allowed }

internal fun newPasswordValidationError(password: String): String? = when {
    password.length < 6 -> "Пароль должен быть не короче 6 символов"
    password.toByteArray(Charsets.UTF_8).size > 72 -> "Пароль слишком длинный (не более 72 байт)"
    else -> null
}
