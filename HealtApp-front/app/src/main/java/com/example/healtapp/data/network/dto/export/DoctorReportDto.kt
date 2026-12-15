package com.example.healtapp.data.network.dto.export

import com.google.gson.annotations.SerializedName

data class DoctorReportDto(
    val meta: DoctorReportMetaDto,
    @SerializedName("selected_metrics") val selectedMetrics: List<String> = emptyList(),
    val data: Map<String, List<Map<String, Any?>>> = emptyMap(),
    val disclaimer: String? = null,
)

data class DoctorReportMetaDto(
    @SerializedName("generated_at") val generatedAt: String? = null,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("period_days") val periodDays: Int? = null,
)
