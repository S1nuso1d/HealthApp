package com.example.healtapp.data.preferences

import java.util.Locale

data class AccentAppearance(
    val enabled: Boolean = false,
    val seedArgb: Long = DEFAULT_SEED_ARGB,
) {
    val seedHex: String get() = "#%06X".format(Locale.ROOT, seedArgb and 0xFFFFFFL)

    companion object {
        const val DEFAULT_SEED_ARGB = 0xFF167D76L
        private val hexColor = Regex("[0-9a-fA-F]{6}")

        fun parseHex(hex: String?): Long? {
            val value = hex?.trim()?.removePrefix("#") ?: return null
            return if (hexColor.matches(value)) 0xFF000000L or value.toLong(16) else null
        }

        fun fromStorage(enabled: Boolean?, hex: String?): AccentAppearance =
            AccentAppearance(enabled ?: false, parseHex(hex) ?: DEFAULT_SEED_ARGB)
    }
}
