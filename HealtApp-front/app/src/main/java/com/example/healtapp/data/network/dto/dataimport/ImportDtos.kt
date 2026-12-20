package com.example.healtapp.data.network.dto.dataimport

import com.example.healtapp.data.network.dto.activity.ActivityCreateRequestDto
import com.example.healtapp.data.network.dto.hydration.CreateHydrationRequestDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.sleep.CreateSleepRequestDto

data class ImportChangeDto(
    val op: String,
    val record_type: String,
    val external_id: String,
    val modified_at: String,
    val entity_type: String,
    val source_application: String? = null,
    val data: com.google.gson.JsonObject? = null,
    val source_type: String = "health_connect",
    val source_provider: String = "android",
)

data class ImportBatchRequestDto(
    val expected_user_id: Int? = null,
    val changes: List<ImportChangeDto>? = null,
    val hydration: List<CreateHydrationRequestDto> = emptyList(),
    val meals: List<MealCreateRequestDto> = emptyList(),
    val sleeps: List<CreateSleepRequestDto> = emptyList(),
    val activities: List<ActivityCreateRequestDto> = emptyList(),
    val health_samples: List<HealthSampleCreateDto> = emptyList(),
)

data class ImportBatchResponseDto(
    val hydration_created: Int = 0,
    val meals_created: Int = 0,
    val sleeps_created: Int = 0,
    val activities_created: Int = 0,
    val health_samples_created: Int = 0,
    val applied: Int? = null,
    val errors: List<String> = emptyList(),
)

data class CsvImportRequestDto(
    val text: String,
)
