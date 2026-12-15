package com.example.healtapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.demoModeDataStore by preferencesDataStore(name = "demo_mode_prefs")

class DemoModePreferences(
    private val context: Context,
) {
    private val enabledKey = booleanPreferencesKey("enabled")

    val enabled: Flow<Boolean> = context.demoModeDataStore.data.map { preferences ->
        preferences[enabledKey] ?: false
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.demoModeDataStore.edit { preferences ->
            preferences[enabledKey] = enabled
        }
    }
}
