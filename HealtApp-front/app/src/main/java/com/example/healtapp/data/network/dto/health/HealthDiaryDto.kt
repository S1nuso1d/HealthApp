package com.example.healtapp.data.network.dto.health

import com.google.gson.annotations.SerializedName

data class SymptomEntryDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("user_id") val userId: Int? = null,
    @SerializedName("symptom") val symptom: String,
    @SerializedName("severity") val severity: Int? = null,
    @SerializedName("occurred_at") val occurredAt: String,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)

data class SymptomEntryCreateDto(
    @SerializedName("symptom") val symptom: String,
    @SerializedName("severity") val severity: Int? = null,
    @SerializedName("occurred_at") val occurredAt: String,
    @SerializedName("notes") val notes: String? = null,
)

data class MedicationIntakeDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("user_id") val userId: Int? = null,
    @SerializedName("reminder_id") val reminderId: Int? = null,
    @SerializedName("medication_name") val medicationName: String,
    @SerializedName("dosage") val dosage: String? = null,
    @SerializedName("taken_at") val takenAt: String,
    @SerializedName("notes") val notes: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
)

data class MedicationIntakeCreateDto(
    @SerializedName("medication_name") val medicationName: String,
    @SerializedName("dosage") val dosage: String? = null,
    @SerializedName("taken_at") val takenAt: String,
    @SerializedName("reminder_id") val reminderId: Int? = null,
    @SerializedName("notes") val notes: String? = null,
)


data class SymptomEntryUpdateDto(
    @SerializedName("symptom") val symptom: String? = null,
    @SerializedName("severity") val severity: Int? = null,
    @SerializedName("occurred_at") val occurredAt: String? = null,
    @SerializedName("notes") val notes: String? = null,
)
