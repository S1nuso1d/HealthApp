package com.example.healtapp.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

/** Проверяются только ветки без Android Keystore (он недоступен в обычных JVM-тестах). */
class SecureTextTest {
    @Test
    fun legacyPlaintextIsReadAsIs() {
        assertEquals("""{"a":1}""", SecureText.decrypt("""{"a":1}"""))
    }

    @Test
    fun emptyStringStaysEmpty() {
        assertEquals("", SecureText.encrypt(""))
        assertEquals("", SecureText.decrypt(""))
    }
}
