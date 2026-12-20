package com.example.healtapp.features.social

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClubSettingsPolicyTest {
    @Test
    fun `normalization keeps unique reactions and limits selection to three`() {
        val result = ClubSettingsPolicy.normalizeAllowedReactions(
            listOf("👍", "👍", " ❤️ ", "🔥", "👏"),
        )

        assertEquals(listOf("👍", "❤️", "🔥"), result)
    }

    @Test
    fun `toggle cannot remove the last reaction or add a fourth`() {
        val onlyOne = listOf("👍")
        assertEquals(onlyOne, ClubSettingsPolicy.toggleReaction(onlyOne, "👍"))

        val three = listOf("👍", "❤️", "🔥")
        assertEquals(three, ClubSettingsPolicy.toggleReaction(three, "👏"))
    }

    @Test
    fun `invalid visibility falls back to public`() {
        assertEquals("public", ClubSettingsPolicy.normalizeVisibility("unknown"))
        assertTrue(ClubSettingsPolicy.isPrivate("private"))
    }
}
