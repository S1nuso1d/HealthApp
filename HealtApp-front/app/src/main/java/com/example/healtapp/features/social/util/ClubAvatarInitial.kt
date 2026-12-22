package com.example.healtapp.features.social.util

/** First Unicode letter, not the first punctuation/digit/code unit in a channel title. */
internal fun clubAvatarInitial(title: String): String {
    var index = 0
    while (index < title.length) {
        val codePoint = Character.codePointAt(title, index)
        if (Character.isLetter(codePoint)) {
            return String(Character.toChars(Character.toUpperCase(codePoint)))
        }
        index += Character.charCount(codePoint)
    }
    return "?"
}
