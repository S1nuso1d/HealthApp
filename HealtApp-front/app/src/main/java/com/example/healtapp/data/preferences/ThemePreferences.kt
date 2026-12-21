package com.example.healtapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.core.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "theme_prefs")

enum class ChartStyle(val title: String) { BARS("Столбцы"), LINE("Линия"), AREA("Область") }
enum class ChartMetric(val title: String) { SLEEP("Сон"), STEPS("Движение") }

class ThemePreferences(
    private val context: Context,
) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val chartKeys = ChartMetric.entries.associateWith { stringPreferencesKey("chart_${it.name}") }
    val charts = context.themeDataStore.data.map { preferences ->
        chartKeys.mapValues { (_, key) ->
            ChartStyle.entries.firstOrNull { it.name == preferences[key] } ?: ChartStyle.BARS
        }
    }

    suspend fun setChart(metric: ChartMetric, style: ChartStyle) {
        context.themeDataStore.edit { it[chartKeys.getValue(metric)] = style.name }
    }

    private val whiteBarKey = booleanPreferencesKey("white_bottom_bar")
    val whiteBottomBar: Flow<Boolean> = context.themeDataStore.data.map { it[whiteBarKey] ?: false }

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
