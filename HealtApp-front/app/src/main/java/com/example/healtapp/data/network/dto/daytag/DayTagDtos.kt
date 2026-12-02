package com.example.healtapp.data.network.dto.daytag

import com.google.gson.annotations.SerializedName

// Лежат в пакете dto: правила ProGuard/R8 сохраняют имена полей только там,
// иначе в release-сборке Gson перестанет разбирать ответ.

data class DayTagDto(
    val day: String,
    val tag: String,
)

data class DayTagRequestDto(
    @SerializedName("tag") val tag: String,
)
