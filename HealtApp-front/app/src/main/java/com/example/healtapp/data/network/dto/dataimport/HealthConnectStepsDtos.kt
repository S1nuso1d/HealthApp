package com.example.healtapp.data.network.dto.dataimport

data class HealthConnectStepsRequestDto(
    val expected_user_id: Int,
    val changes: List<HealthConnectStepChangeDto>,
)

data class HealthConnectStepChangeDto(
    val external_id: String,
    val modified_at: String,
    val data: HealthConnectDailyStepsDataDto,
    val op: String = "upsert",
    val source_type: String = "health_connect",
    val source_provider: String = "android",
    val record_type: String = "StepsDaily",
    val entity_type: String = "health_samples",
)

data class HealthConnectDailyStepsDataDto(
    val recorded_at: String,
    val text_value: String,
    val value1: Int,
    val metric: String = "steps_daily",
    val source: String = "health_connect",
)

data class HealthConnectStepsResponseDto(
    val applied: Int,
    val errors: List<String>,
    val warnings: List<String> = emptyList(),
)
