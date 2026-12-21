package com.example.healtapp.data.network.dto.sleep

data class SleepDto(
    val id: Int,
    val user_id: Int,
    val sleep_start: String,
    val sleep_end: String,
    val duration_hours: Float,
    val quality_score: Int? = null,
    val notes: String? = null,
    val created_at: String? = null,
    val source: String? = null,
    val deep_sleep_minutes: Int? = null,
    val rem_sleep_minutes: Int? = null,
    val awakenings_count: Int? = null,
    val sleep_latency_minutes: Int? = null,
    val awake_time_minutes: Int? = null,
    val time_in_bed_minutes: Int? = null,
    val day_type: String? = null,
)
