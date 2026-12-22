package com.example.healtapp.data.preferences

enum class SeasonalPalette(val title: String, val argbColors: List<Long>) {
    MULTICOLOR("Разноцветная", listOf(0xFFFF545FL, 0xFFFFC45AL, 0xFF53DC9EL, 0xFF63BDFFL, 0xFFCE8DFFL)),
    WARM("Тёплая", listOf(0xFFFFA145L, 0xFFFFCB65L, 0xFFFFE7A8L)),
    COOL("Холодная", listOf(0xFF59BCFFL, 0xFF89E6FFL, 0xFFAAAEFFL, 0xFFD8F6FFL)),
}

enum class SeasonalMode(val title: String, val description: String) {
    STEADY("Постоянный свет", "Без движения"),
    TWINKLE("Мерцание", "Огоньки медленно меняют яркость"),
    WAVE("Волна", "Свет плавно проходит вдоль гирлянды"),
}

data class SeasonalAppearance(
    val enabled: Boolean = false,
    val palette: SeasonalPalette = SeasonalPalette.MULTICOLOR,
    val mode: SeasonalMode = SeasonalMode.STEADY,
    val hat: Boolean = true,
    val garland: Boolean = true,
) {
    companion object {
        internal fun fromStorage(
            enabled: Boolean? = null,
            palette: String? = null,
            mode: String? = null,
            hat: Boolean? = null,
            garland: Boolean? = null,
        ) = SeasonalAppearance(
            enabled = enabled ?: false,
            palette = SeasonalPalette.entries.firstOrNull { it.name == palette } ?: SeasonalPalette.MULTICOLOR,
            mode = SeasonalMode.entries.firstOrNull { it.name == mode } ?: SeasonalMode.STEADY,
            hat = hat ?: true,
            garland = garland ?: true,
        )
    }
}
