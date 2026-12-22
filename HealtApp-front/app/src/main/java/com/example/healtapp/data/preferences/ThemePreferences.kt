package com.example.healtapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.core.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "theme_prefs")

enum class ChartStyle(val title: String) { BARS("Столбцы"), LINE("Линия"), AREA("Область") }
enum class ChartMetric(val title: String) { SLEEP("Сон"), STEPS("Движение") }

enum class ProfileLayoutStyle(val title: String, val description: String) {
    MINIMAL("Минимализм", "Компактные разделы, показатели по запросу"),
    HEALTH_CENTER("Центр здоровья", "Показатели тела, динамика и цели"),
    HYBRID("Гибридный", "Быстрые действия и отдельные разделы");

    companion object {
        fun fromStorage(value: String?) = entries.firstOrNull { it.name == value } ?: HYBRID
    }
}

/** One DataStore version for the first frame and later appearance changes. */
data class RootAppearance(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentAppearance = AccentAppearance(),
    val whiteBottomBar: Boolean = false,
    val charts: Map<ChartMetric, ChartStyle> = emptyMap(),
    val seasonal: SeasonalAppearance = SeasonalAppearance(),
) {
    fun isDark(systemIsDark: Boolean): Boolean = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemIsDark
    }
}

class ThemePreferences(
    private val context: Context,
) {
    private val profileLayoutKey = stringPreferencesKey("profile_layout")
    val profileLayout = context.themeDataStore.data.map { ProfileLayoutStyle.fromStorage(it[profileLayoutKey]) }

    suspend fun setProfileLayout(style: ProfileLayoutStyle) {
        context.themeDataStore.edit { it[profileLayoutKey] = style.name }
    }

    private val seasonalEnabledKey = booleanPreferencesKey("seasonal_enabled")
    private val seasonalPaletteKey = stringPreferencesKey("seasonal_palette")
    private val seasonalModeKey = stringPreferencesKey("seasonal_mode")
    private val seasonalHatKey = booleanPreferencesKey("seasonal_hat")
    private val seasonalGarlandKey = booleanPreferencesKey("seasonal_garland")

    val seasonalAppearance = context.themeDataStore.data.map(::readSeasonal)

    private fun readSeasonal(preferences: Preferences): SeasonalAppearance =
        SeasonalAppearance.fromStorage(
            enabled = preferences[seasonalEnabledKey],
            palette = preferences[seasonalPaletteKey],
            mode = preferences[seasonalModeKey],
            hat = preferences[seasonalHatKey],
            garland = preferences[seasonalGarlandKey],
        )

    suspend fun setSeasonalEnabled(enabled: Boolean) {
        context.themeDataStore.edit { it[seasonalEnabledKey] = enabled }
    }

    suspend fun setSeasonalPalette(palette: SeasonalPalette) {
        context.themeDataStore.edit { it[seasonalPaletteKey] = palette.name }
    }

    suspend fun setSeasonalMode(mode: SeasonalMode) {
        context.themeDataStore.edit { it[seasonalModeKey] = mode.name }
    }

    suspend fun setSeasonalHat(enabled: Boolean) {
        context.themeDataStore.edit { it[seasonalHatKey] = enabled }
    }

    suspend fun setSeasonalGarland(enabled: Boolean) {
        context.themeDataStore.edit { it[seasonalGarlandKey] = enabled }
    }

    private val accentEnabledKey = booleanPreferencesKey("accent_enabled")
    private val accentSeedKey = stringPreferencesKey("accent_seed_hex")
    private val customAccentSeedKey = stringPreferencesKey("accent_custom_seed_hex")
    private val accentMonochromeKey = booleanPreferencesKey("accent_monochrome")

    val accentAppearance = context.themeDataStore.data.map(::readAccent)

    private fun readAccent(preferences: Preferences): AccentAppearance =
        AccentAppearance.fromStorage(
            enabled = preferences[accentEnabledKey],
            hex = preferences[accentSeedKey],
            monochrome = preferences[accentMonochromeKey],
            customHex = preferences[customAccentSeedKey],
        )

    suspend fun setAccentEnabled(enabled: Boolean) =
        setAccentMode(if (enabled) AccentMode.UNIFIED else AccentMode.CLASSIC)

    suspend fun setAccentMode(mode: AccentMode) {
        context.themeDataStore.edit {
            it[accentEnabledKey] = mode != AccentMode.CLASSIC
            it[accentMonochromeKey] = mode == AccentMode.MONOCHROME
        }
    }

    suspend fun setAccentColor(seedArgb: Long) {
        val hex = AccentAppearance(seedArgb = seedArgb).seedHex
        context.themeDataStore.edit { it[accentSeedKey] = hex }
    }

    suspend fun setCustomAccentColor(seedArgb: Long) {
        val hex = AccentAppearance(seedArgb = seedArgb).seedHex
        context.themeDataStore.edit {
            it[accentSeedKey] = hex
            it[customAccentSeedKey] = hex
        }
    }

    private val themeKey = stringPreferencesKey("theme_mode")
    private val chartKeys = ChartMetric.entries.associateWith { stringPreferencesKey("chart_${it.name}") }
    val charts = context.themeDataStore.data.map(::readCharts)

    private fun readCharts(preferences: Preferences): Map<ChartMetric, ChartStyle> =
        chartKeys.mapValues { (_, key) ->
            ChartStyle.entries.firstOrNull { it.name == preferences[key] } ?: ChartStyle.BARS
        }

    suspend fun setChart(metric: ChartMetric, style: ChartStyle) {
        context.themeDataStore.edit { it[chartKeys.getValue(metric)] = style.name }
    }

    private val whiteBarKey = booleanPreferencesKey("white_bottom_bar")
    val whiteBottomBar: Flow<Boolean> = context.themeDataStore.data.map { it[whiteBarKey] ?: false }

    val rootAppearance: Flow<RootAppearance> = context.themeDataStore.data.map { preferences ->
        RootAppearance(
            themeMode = ThemeMode.fromStorageKey(preferences[themeKey]),
            accent = readAccent(preferences),
            whiteBottomBar = preferences[whiteBarKey] ?: false,
            charts = readCharts(preferences),
            seasonal = readSeasonal(preferences),
        )
    }.catch { failure ->
        if (failure !is IOException) throw failure
        emit(RootAppearance())
    }

    suspend fun setWhiteBottomBar(white: Boolean) {
        context.themeDataStore.edit { it[whiteBarKey] = white }
    }

    fun themeModeFlow(): Flow<ThemeMode> =
        context.themeDataStore.data.map { prefs ->
            ThemeMode.fromStorageKey(prefs[themeKey])
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[themeKey] = mode.storageKey
        }
    }
}
