package com.example.healtapp.features.social

/** Local guardrails for values accepted by the community settings API. */
object ClubSettingsPolicy {
    const val PUBLIC = "public"
    const val PRIVATE = "private"
    const val ALL_MEMBERS = "all_members"
    const val ADMINS_MODERATORS = "admins_moderators"
    const val MAX_ALLOWED_REACTIONS = 3

    val availableReactions: List<String> = listOf(
        "\uD83D\uDC4D", // 👍
        "\u2764\uFE0F", // ❤️
        "\uD83D\uDD25", // 🔥
        "\uD83D\uDE02", // 😂
        "\uD83D\uDC4F", // 👏
        "\uD83D\uDE22", // 😢
        "\uD83D\uDE21", // 😡
    )

    val defaultAllowedReactions: List<String> = availableReactions.take(MAX_ALLOWED_REACTIONS)

    fun normalizeVisibility(value: String?): String =
        if (value == PRIVATE) PRIVATE else PUBLIC

    fun isPrivate(value: String?): Boolean = normalizeVisibility(value) == PRIVATE

    fun normalizePostingPolicy(value: String?): String =
        if (value == ADMINS_MODERATORS) ADMINS_MODERATORS else ALL_MEMBERS

    fun normalizeAllowedReactions(value: List<String>?): List<String> {
        val normalized = value.orEmpty()
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
            .take(MAX_ALLOWED_REACTIONS)
        return normalized.ifEmpty { defaultAllowedReactions }
    }

    fun toggleReaction(selected: List<String>, reaction: String): List<String> {
        val normalized = normalizeAllowedReactions(selected)
        return when {
            reaction in normalized && normalized.size > 1 -> normalized - reaction
            reaction in normalized -> normalized
            normalized.size < MAX_ALLOWED_REACTIONS -> normalized + reaction
            else -> normalized
        }
    }
}
