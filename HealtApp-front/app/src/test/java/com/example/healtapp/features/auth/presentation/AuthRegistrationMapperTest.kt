package com.example.healtapp.features.auth.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AuthRegistrationMapperTest {
    @Test
    fun rejectsFutureMalformedAndOverAgeBirthDates() {
        val today = LocalDate.of(2026, 12, 21)
        assertEquals(26, AuthRegistrationMapper.ageAtRegistration("2000-12-21", today))
        assertEquals(25, AuthRegistrationMapper.ageAtRegistration("2000-12-22", today))
        assertNull(AuthRegistrationMapper.ageAtRegistration("2027-01-01", today))
        assertNull(AuthRegistrationMapper.ageAtRegistration("1900-01-01", today))
        assertNull(AuthRegistrationMapper.ageAtRegistration("2000-02-31", today))
    }

    @Test
    fun sendsPrimaryProfileOnly() {
        val profile = AuthRegistrationMapper.buildProfileDraft(
            AuthUiState(
                firstName = " Анна ", lastName = " Тестова ", nickname = " qa_test ",
                birthDate = "2000-01-01", sex = "female", height = "168", weight = "62,5",
            ),
        )
        assertEquals("Анна", profile.first_name)
        assertEquals("qa_test", profile.nickname)
        assertEquals(62.5f, requireNotNull(profile.weight_kg), 0.001f)
        assertNull(profile.goal)
        assertNull(profile.activity_level)
        assertNull(profile.is_vegetarian)
        assertNull(profile.has_allergies)
        assertNull(profile.allergies_text)
    }
}
