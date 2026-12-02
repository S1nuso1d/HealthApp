package com.example.healtapp.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class CrashReportingRedactTest {

    @Test
    fun masksEmailTokenAndCodes() {
        val out = CrashReporting.redact(
            "login ivan@example.com Bearer abc.def-123 password=Hunter2 код: 123456 user_id=5",
        )!!
        assertFalse(out.contains("ivan@example.com"))
        assertFalse(out.contains("abc.def-123"))
        assertFalse(out.contains("Hunter2"))
        assertFalse(out.contains("123456"))
        assertEquals(true, out.contains("user_id=5"))
    }

    @Test
    fun nullStaysNull() {
        assertNull(CrashReporting.redact(null))
    }
}
