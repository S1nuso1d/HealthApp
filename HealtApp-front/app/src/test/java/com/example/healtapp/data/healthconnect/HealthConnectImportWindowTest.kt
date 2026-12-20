package com.example.healtapp.data.healthconnect

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthConnectImportWindowTest {
    private val now = Instant.parse("2026-06-01T12:00:00Z")
    private val overlap = Duration.ofHours(2)

    @Test
    fun firstImportUsesBoundedHistory() {
        assertEquals(
            Instant.parse("2026-05-18T12:00:00Z"),
            HealthConnectImportWindow.start(now, null, 14, overlap),
        )
    }

    @Test
    fun laterImportRewindsByOverlapButNeverBeyondConfiguredWindow() {
        assertEquals(
            Instant.parse("2026-05-31T10:00:00Z"),
            HealthConnectImportWindow.start(
                now,
                Instant.parse("2026-05-31T12:00:00Z"),
                14,
                overlap,
            ),
        )
        assertEquals(
            Instant.parse("2026-05-18T12:00:00Z"),
            HealthConnectImportWindow.start(
                now,
                Instant.parse("2026-05-01T12:00:00Z"),
                14,
                overlap,
            ),
        )
    }

    @Test
    fun clockRollbackCannotStartAfterEndOfWindow() {
        assertEquals(now.minus(Duration.ofDays(14)),
            HealthConnectImportWindow.start(now, now.plus(Duration.ofDays(2)), 14, overlap))
    }
}
