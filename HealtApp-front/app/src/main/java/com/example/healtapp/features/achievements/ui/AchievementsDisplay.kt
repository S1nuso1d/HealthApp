package com.example.healtapp.features.achievements.ui

import com.example.healtapp.data.network.dto.gamification.AchievementItemDto

internal data class AchievementGroup(
    val kind: String,
    val title: String,
    val items: List<AchievementItemDto>,
)

internal fun achievementGroups(items: List<AchievementItemDto>): List<AchievementGroup> {
    val labels = mapOf(
        "daily" to "За день",
        "monthly" to "За месяц",
        "journey" to "Длинный путь",
        "record" to "Личные рекорды",
    )
    val grouped = items.groupBy { it.kind.takeIf(labels::containsKey) ?: "other" }
    return (labels + ("other" to "Другие награды")).mapNotNull { (kind, title) ->
        grouped[kind]?.let { AchievementGroup(kind, title, it) }
    }
}

internal fun seasonRankProgress(seasonPoints: Int, rankMinimum: Int, pointsToNext: Int): Float {
    val gained = (seasonPoints.toLong() - rankMinimum).coerceAtLeast(0L)
    return (gained.toFloat() / (gained + pointsToNext.coerceAtLeast(1))).coerceIn(0f, 1f)
}
