package com.example.healtapp.data.network.dto.ai

data class AIRecommendationDto(
    val category: String,
    val title: String,
    val description: String,
    val priority: String,
    val status: String = "active",
    val confidence: Float? = null,
    val action: String? = null,
    val personalized_tip: String? = null,
    val progress_label: String? = null,
    val related_insight_title: String? = null,
    val related_insight_type: String? = null,
    val saved_id: Int? = null,
    val explanation: RecommendationExplanationDto? = null,
)


data class RecommendationExplanationDto(
    val window_days: Int,
    val evidence: List<RecommendationEvidenceDto> = emptyList(),
)

data class RecommendationEvidenceDto(
    val label: String,
    val metric: String = "",
    val value: Double,
    val unit: String,
)
data class RecommendationWordingRequestDto(
    val consent: Boolean,
    val metric: String,
    val unit: String,
    val value: Double,
    val window_days: Int,
)

data class RecommendationWordingResponseDto(val text: String)