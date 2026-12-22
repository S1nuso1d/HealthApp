package com.example.healtapp.data.healthconnect

import com.google.gson.JsonObject
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class HealthConnectMappingTest {
    @Test
    fun copiesProviderIdentityAndModificationTimeWithoutInventingValues() {
        val edited = Instant.parse("2026-03-29T11:28:42.123Z")
        val data = JsonObject().apply { addProperty("value1", 72) }
        val record = healthConnectUpsert("android.records", "external-id", edited, "HeartRateRecord", "health_samples", data)!!
        assertEquals("android.records", record.source_application)
        assertEquals("external-id", record.external_id)
        assertEquals(edited.toString(), record.modified_at)
        assertEquals("upsert", record.op)
        assertEquals("health_connect", record.source_type)
        assertEquals("android", record.source_provider)
        assertEquals("health_samples", record.entity_type)
        assertEquals(72, record.data["value1"].asInt)
        assertFalse(record.data.has("value2"))
    }

    @Test
    fun skipsMissingOrInvalidProviderIdentityInsteadOfGuessing() {
        assertNull(healthConnectUpsert("invalid app", "known", Instant.EPOCH, "WeightRecord", "health_samples", JsonObject()))
        assertNull(healthConnectUpsert("android.records", "", Instant.EPOCH, "WeightRecord", "health_samples", JsonObject()))
    }
}
