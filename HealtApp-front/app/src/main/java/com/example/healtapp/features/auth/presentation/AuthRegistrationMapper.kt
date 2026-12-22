package com.example.healtapp.features.auth.presentation

import com.example.healtapp.data.network.dto.auth.RegisterProfileDraftDto
import java.time.LocalDate
import java.time.Period

object AuthRegistrationMapper {
    fun ageAtRegistration(birthDate: String, today: LocalDate = LocalDate.now()): Int? {
        val birth = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull() ?: return null
        if (!birth.isBefore(today)) return null
        return Period.between(birth, today).years.takeIf { it in 1..120 }
    }

    fun buildProfileDraft(state: AuthUiState): RegisterProfileDraftDto = RegisterProfileDraftDto(
        first_name = state.firstName.trim().ifBlank { null },
        last_name = state.lastName.trim().ifBlank { null },
        nickname = state.nickname.trim().ifBlank { null },
        age = ageAtRegistration(state.birthDate),
        birth_date = state.birthDate.trim().ifBlank { null },
        sex = state.sex.ifBlank { null },
        height_cm = parseRegistrationMeasurement(state.height, 100f..250f),
        weight_kg = parseRegistrationMeasurement(state.weight, 30f..300f),
    )
}
