package com.example.healtapp.features.achievements.ui

import com.example.healtapp.data.network.dto.gamification.AchievementItemDto
import org.junit.Assert.assertEquals
import org.junit.Test

class AchievementsDisplayTest {
    @Test
    fun groupsApiItemsInDisplayOrderWithoutDroppingNewKinds() {
        val records = listOf(
            item("record", "r"), item("daily", "d1"), item("new_kind", "x"),
            item("journey", "j"), item("daily", "d2"), item("monthly", "m"),
        )

        val groups = achievementGroups(records)

        assertEquals(listOf("daily", "monthly", "journey", "record", "other"), groups.map { it.kind })
        assertEquals(listOf("d1", "d2"), groups.first().items.map { it.code })
        assertEquals(records.toSet(), groups.flatMap { it.items }.toSet())
        assertEquals(emptyList<AchievementGroup>(), achievementGroups(emptyList()))
    }

    @Test
    fun progressMeasuresDistanceBetweenCurrentAndNextRank() {
        assertEquals(0f, seasonRankProgress(60, 60, 60), 0.001f)
        assertEquals(0.5f, seasonRankProgress(90, 60, 30), 0.001f)
        assertEquals(59f / 60f, seasonRankProgress(119, 60, 1), 0.001f)
        assertEquals(0f, seasonRankProgress(30, 60, 90), 0.001f)
    }

    private fun item(kind: String, code: String) = AchievementItemDto(
        code = code,
        title = code,
        description = "",
        icon_key = "",
        points = 1,
        unlocked = false,
        kind = kind,
    )
}
