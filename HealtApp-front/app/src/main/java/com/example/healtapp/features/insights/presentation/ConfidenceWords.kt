package com.example.healtapp.features.insights.presentation

import kotlin.math.roundToInt

/** Перевод чисел анализатора в слова, понятные человеку. */
object ConfidenceWords {
    /** Число делений шкалы (1–4) по уверенности анализатора 0..1. */
    fun level(confidence: Double?): Int = when {
        confidence == null -> 1
        confidence < 0.45 -> 1
        confidence < 0.60 -> 2
        confidence < 0.75 -> 3
        else -> 4
    }

    /** Шанс случайности простыми словами: «около 3 из 100». null, если p-value не пришёл. */
    fun luckChance(pValue: Double?): String? {
        if (pValue == null) return null
        val per100 = (pValue * 100).roundToInt()
        return when {
            pValue < 0.005 -> "меньше 1 из 100"
            per100 >= 100 -> "почти наверняка случайность"
            else -> "около $per100 из 100"
        }
    }
}
