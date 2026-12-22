package com.example.healtapp.data.network.dto.dataimport

import com.google.gson.JsonObject

data class HealthConnectRecordChangeDto(
    val external_id: String,
    val modified_at: String,
    val record_type: String,
    val entity_type: String,
    val source_application: String,
    val data: JsonObject,
    val op: String = "upsert",
    val source_type: String = "health_connect",
    val source_provider: String = "android",
)

data class HealthConnectRecordsRequestDto(
    val expected_user_id: Int,
    val changes: List<HealthConnectRecordChangeDto>,
)

data class HealthConnectRecordsSnapshot(
    val records: List<HealthConnectRecordChangeDto>,
    val warnings: List<String>,
)
