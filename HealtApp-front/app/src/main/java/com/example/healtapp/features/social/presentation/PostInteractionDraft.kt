package com.example.healtapp.features.social.presentation

import com.example.healtapp.data.network.dto.social.FEED_DEFAULT_REACTIONS

internal val POST_REACTION_CHOICES = FEED_DEFAULT_REACTIONS + listOf(
    "😂", "😍", "😮", "😢", "😡", "🤔", "🙌", "💪", "🎉", "🥳", "💯", "✨", "🤩",
    "😎", "🙏", "👀", "🤝", "🫶", "💚", "💙", "⚡", "🏆", "😴", "🍀", "🚀",
)

internal const val MAX_POST_REACTIONS = 7

data class PostInteractionDraft(
    val commentsEnabled: Boolean = true,
    val reactionsEnabled: Boolean = true,
    val choices: List<String> = FEED_DEFAULT_REACTIONS,
) {
    fun toggleChoice(emoji: String): PostInteractionDraft = when {
        !reactionsEnabled || emoji !in POST_REACTION_CHOICES -> this
        emoji in choices && choices.size > 1 -> copy(choices = choices - emoji)
        emoji !in choices && choices.size < MAX_POST_REACTIONS -> copy(choices = choices + emoji)
        else -> this
    }

    fun requestAllowedReactions(): List<String>? = when {
        !reactionsEnabled -> emptyList()
        choices == FEED_DEFAULT_REACTIONS -> null
        else -> choices
    }

    fun hasCustomSettings(): Boolean = !commentsEnabled || requestAllowedReactions() != null
}
