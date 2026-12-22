package com.example.healtapp.data.healthconnect

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class StepImportTest {
    @Test
    fun preservesZeroAndDateWithoutCreatingMissingDays() {
        val now = Instant.parse("2026-03-29T13:40:00Z")
        val request = stepImportRequest(42, mapOf("2026-03-27" to 0, "2026-03-29" to 1200), now)
        assertEquals(42, request.expected_user_id)
        assertEquals(listOf("2026-03-27", "2026-03-29"), request.changes.map { it.external_id })
        val change = request.changes.first()
        assertEquals("upsert", change.op)
        assertEquals("health_connect", change.source_type)
        assertEquals("android", change.source_provider)
        assertEquals("StepsDaily", change.record_type)
        assertEquals("health_samples", change.entity_type)
        assertEquals(now.toString(), change.modified_at)
        assertEquals("health_connect", change.data.source)
        assertEquals("steps_daily", change.data.metric)
        assertEquals(0, change.data.value1)
        assertEquals("2026-03-27T00:00:00Z", change.data.recorded_at)
        assertEquals("2026-03-27", change.data.text_value)
        val json = com.google.gson.Gson().toJsonTree(request).asJsonObject
        assertEquals(42, json.get("expected_user_id").asInt)
        val serialized = json.getAsJsonArray("changes").first().asJsonObject
        assertTrue(serialized.getAsJsonObject("data").getAsJsonPrimitive("value1").isNumber)
        assertFalse(serialized.getAsJsonObject("data").has("period_end"))
    }

    @Test
    fun absentObservationsDoNotGenerateDeletesOrZeros() {
        assertTrue(stepImportRequest(42, emptyMap(), Instant.EPOCH).changes.isEmpty())
    }
}
