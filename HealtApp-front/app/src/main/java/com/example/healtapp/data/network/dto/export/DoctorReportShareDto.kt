package com.example.healtapp.data.network.dto.export

import com.google.gson.annotations.SerializedName

data class DoctorReportShareCreateDto(
    @SerializedName("start_date") val startDate: String,
    @SerializedName("end_date") val endDate: String,
    @SerializedName("metrics") val metrics: List<String>,
    @SerializedName("expires_in_hours") val expiresInHours: Int = 24,
)

data class DoctorReportShareCreatedDto(
    @SerializedName("id") val id: Int,
    @SerializedName("share_url") val shareUrl: String,
    @SerializedName("start_date") val startDate: String,
    @SerializedName("end_date") val endDate: String,
    @SerializedName("metrics") val metrics: List<String>,
    @SerializedName("expires_at") val expiresAt: String,
)

data class DoctorReportShareDto(
    @SerializedName("id") val id: Int,
    @SerializedName("start_date") val startDate: String,
    @SerializedName("end_date") val endDate: String,
    @SerializedName("metrics") val metrics: List<String>,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("expires_at") val expiresAt: String,
    @SerializedName("revoked_at") val revokedAt: String?,
    @SerializedName("is_active") val isActive: Boolean,
)
