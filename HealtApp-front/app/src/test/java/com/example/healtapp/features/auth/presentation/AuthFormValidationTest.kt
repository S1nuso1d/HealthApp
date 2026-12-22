package com.example.healtapp.features.auth.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AuthFormValidationTest {
    @Test
    fun registrationAcceptsDecimalCommaAndRejectsNonFiniteOrOutOfRange() {
        val heights = 100f..250f
        assertEquals(172.5f, parseRegistrationMeasurement(" 172,5 ", heights)!!, 0.0001f)
        assertEquals(100f, parseRegistrationMeasurement("100", heights)!!, 0.0001f)
        assertEquals(250f, parseRegistrationMeasurement("250", heights)!!, 0.0001f)
        listOf("", "NaN", "Infinity", "-Infinity", "99.9", "250,1").forEach {
            assertNull(parseRegistrationMeasurement(it, heights))
        }
    }

    @Test
    fun newPasswordLimitsUtf8BytesNotOnlyCharacters() {
        assertNotNull(newPasswordValidationError("12345"))
        assertNull(newPasswordValidationError("123456"))
        assertNull(newPasswordValidationError("a".repeat(72)))
        assertNotNull(newPasswordValidationError("a".repeat(73)))
        assertNull(newPasswordValidationError("а".repeat(36)))
        assertNotNull(newPasswordValidationError("а".repeat(37)))
        assertNull(newPasswordValidationError("🙂".repeat(18)))
        assertNotNull(newPasswordValidationError("🙂".repeat(19)))
    }
}
