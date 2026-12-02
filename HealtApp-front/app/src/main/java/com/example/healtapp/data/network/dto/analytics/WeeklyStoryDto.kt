package com.example.healtapp.data.network.dto.analytics

import com.google.gson.annotations.SerializedName

/** Ответ `GET /analytics/weekly-story`: итоги недели из собственных данных пользователя. */
data class WeeklyStoryDto(
    @SerializedName("enough_data") val enoughData: Boolean = false,
    @SerializedName("days_used") val daysUsed: Int = 0,
    val headline: String = "",
    val lines: List<WeeklyStoryLineDto> = emptyList(),
    @SerializedName("try_next") val tryNext: String? = null,
    val message: String? = null,
)

data class WeeklyStoryLineDto(
    /** best_day, change, sleep или pattern. */
    val kind: String = "",
    val text: String = "",
)
