package com.example.healtapp.features.health.presentation

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HealthHistoryTimeTest {
    @Test fun sqliteUtcAndOffsetRepresentSameInstant() {
        val expected = Instant.parse("2025-01-02T22:00:00Z")
        assertEquals(expected, healthHistoryInstant("2025-01-02T22:00:00", "health_connect"))
        assertEquals(expected, healthHistoryInstant("2025-01-03T01:00:00+03:00", "health_connect"))
        assertNull(healthHistoryInstant("invalid", "health_connect"))
    }

    @Test fun manualNaiveTimestampUsesLocalZone() {
        val expected = Instant.parse("2025-01-02T22:00:00Z")
        assertEquals(expected, healthHistoryInstant("2025-01-03T01:00:00", "manual", ZoneId.of("Europe/Moscow")))
    }
}
