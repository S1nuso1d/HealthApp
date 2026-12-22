package com.example.healtapp.core.common

/** Wire units are never shown as technical identifiers in analytics UI. */
internal fun analyticsUnitLabel(unit: String?): String = when (unit?.trim()) {
    "score_1_10", "score_1__10", "из 10" -> "из 10"
    "hours", "hour_of_day", "ч" -> "ч"
    "ml", "мл" -> "мл"
    "mg", "мг" -> "мг"
    "steps", "шагов" -> "шагов"
    "points", "балл" -> "балл"
    "kcal", "ккал" -> "ккал"
    "minutes", "мин" -> "мин"
    else -> ""
}

private val scoreToken = Regex("\\bscore_1_+10\\b")

// Older server responses contain the wire token inside the already composed proof line.
internal fun localizeAnalyticsScoreText(text: String): String = scoreToken.replace(text, "из 10")
