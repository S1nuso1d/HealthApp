package com.example.healtapp.data.preferences

import java.util.Locale

enum class AccentMode { CLASSIC, UNIFIED, MONOCHROME }

data class AccentAppearance(
    val enabled: Boolean = false,
    val seedArgb: Long = DEFAULT_SEED_ARGB,
    val monochrome: Boolean = false,
    val customSeedArgb: Long? = null,
) {
    val mode: AccentMode get() = when {
        !enabled -> AccentMode.CLASSIC
        monochrome -> AccentMode.MONOCHROME
        else -> AccentMode.UNIFIED
    }

    val seedHex: String get() = "#%06X".format(Locale.ROOT, seedArgb and 0xFFFFFFL)

    companion object {
        const val DEFAULT_SEED_ARGB = 0xFF167D76L
        private val hexColor = Regex("[0-9a-fA-F]{6}")

        fun parseHex(hex: String?): Long? {
            val value = hex?.trim()?.removePrefix("#") ?: return null
            return if (hexColor.matches(value)) 0xFF000000L or value.toLong(16) else null
        }

        fun fromStorage(
            enabled: Boolean?,
            hex: String?,
            monochrome: Boolean? = null,
            customHex: String? = null,
        ): AccentAppearance =
            AccentAppearance(
                enabled = enabled == true,
                seedArgb = parseHex(hex) ?: DEFAULT_SEED_ARGB,
                monochrome = enabled == true && monochrome == true,
                customSeedArgb = parseHex(customHex),
            )
    }
}
