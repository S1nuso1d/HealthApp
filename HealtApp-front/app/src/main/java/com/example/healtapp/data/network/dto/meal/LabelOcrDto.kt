package com.example.healtapp.data.network.dto.meal

import com.google.gson.annotations.SerializedName

/** Ответ `POST /meal/label/ocr`: распознанный текст и КБЖУ на 100 г. */
data class LabelOcrResponseDto(
    val text: String = "",
    val parsed: LabelParsedDto = LabelParsedDto(),
)

data class LabelParsedDto(
    @SerializedName("calories_100g") val calories100g: Float? = null,
    @SerializedName("protein_g_100g") val proteinG100g: Float? = null,
    @SerializedName("fat_g_100g") val fatG100g: Float? = null,
    @SerializedName("carbs_g_100g") val carbsG100g: Float? = null,
    val basis: String? = null,
    @SerializedName("energy_estimated") val energyEstimated: Boolean = false,
    val consistent: Boolean = true,
    val complete: Boolean = false,
    val warnings: List<String> = emptyList(),
)
