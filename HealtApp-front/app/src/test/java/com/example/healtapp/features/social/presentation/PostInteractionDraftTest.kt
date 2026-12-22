package com.example.healtapp.features.social.presentation

import com.example.healtapp.data.network.dto.social.FEED_DEFAULT_REACTIONS
import com.example.healtapp.data.network.dto.social.FeedPostCreateDto
import com.example.healtapp.data.network.dto.social.FeedPostDto
import com.example.healtapp.data.network.dto.social.FeedResponseDto
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class PostInteractionDraftTest {
    @Test fun distinctionBetweenDefaultsDisabledAndOrderedCustomChoices() {
        val standard = PostInteractionDraft()
        assertNull(standard.requestAllowedReactions())
        assertFalse(standard.hasCustomSettings())
        assertTrue(standard.copy(commentsEnabled = false).hasCustomSettings())
        val custom = standard.toggleChoice("😂").toggleChoice("🔥")
        assertEquals(listOf("👍", "❤️", "👏", "😊", "😂"), custom.requestAllowedReactions())
        val paused = custom.copy(reactionsEnabled = false)
        assertEquals(emptyList<String>(), paused.requestAllowedReactions())
        assertEquals(custom.choices, paused.copy(reactionsEnabled = true).choices)
    }

    @Test fun selectionCannotExceedSevenRemoveLastOrIncludeUnknownEmoji() {
        val full = listOf("💚", "💙", "🚀").fold(PostInteractionDraft()) { draft, emoji -> draft.toggleChoice(emoji) }
        assertEquals(MAX_POST_REACTIONS, full.choices.size)
        assertFalse("🚀" in full.choices)
        val one = full.choices.dropLast(1).fold(full) { draft, emoji -> draft.toggleChoice(emoji) }
        assertEquals(1, one.choices.size)
        assertEquals(one, one.toggleChoice(one.choices.single()))
        assertEquals(one, one.toggleChoice("invalid"))
    }

    @Test fun gsonOldResponsesFallbackAndDisabledValuesSurvive() {
        val gson = Gson()
        val old = gson.fromJson("""{"id":7,"author":{"user_id":3,"display_name":"QA"}}""", FeedPostDto::class.java)
        assertTrue(old.commentsEnabled())
        assertEquals(FEED_DEFAULT_REACTIONS, old.allowedReactions())
        val disabled = gson.fromJson("""{"id":7,"comments_enabled":false,"allowed_reactions":[]}""", FeedPostDto::class.java)
        assertFalse(disabled.commentsEnabled())
        assertTrue(disabled.allowedReactions().isEmpty())
        assertNull(gson.fromJson("""{"posts":[]}""", FeedResponseDto::class.java).interaction_settings_supported)
        assertEquals(true, gson.fromJson("""{"posts":[],"interaction_settings_supported":true}""", FeedResponseDto::class.java)
            .interaction_settings_supported)
    }

    @Test fun gsonEmitsExplicitDisabledArrayOnlyForDisabledDraft() {
        val gson = Gson()
        val standard = JsonParser.parseString(gson.toJson(FeedPostCreateDto())).asJsonObject
        assertTrue(standard["comments_enabled"].asBoolean)
        assertFalse(standard.has("allowed_reactions"))
        val disabled = JsonParser.parseString(gson.toJson(
            FeedPostCreateDto(comments_enabled = false, allowed_reactions = emptyList()),
        )).asJsonObject
        assertFalse(disabled["comments_enabled"].asBoolean)
        assertEquals(0, disabled["allowed_reactions"].asJsonArray.size())
    }
}
