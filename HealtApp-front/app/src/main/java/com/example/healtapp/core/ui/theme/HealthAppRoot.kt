package com.example.healtapp.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.example.healtapp.data.preferences.ChartMetric
import com.example.healtapp.data.preferences.ChartStyle
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.core.navigation.AppNavGraph
import com.example.healtapp.core.ui.components.UpdateRequiredDialog
import com.example.healtapp.data.preferences.ThemePreferences
import com.example.healtapp.data.preferences.SeasonalAppearance
import com.example.healtapp.data.preferences.AccentAppearance

internal val LocalChartStyles = compositionLocalOf<Map<ChartMetric, ChartStyle>> { emptyMap() }
internal val LocalSeasonalAppearance = compositionLocalOf { SeasonalAppearance() }

@Composable
fun HealthAppRoot(themePreferences: ThemePreferences) {
    val themeMode by themePreferences.themeModeFlow()
        .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val updateRequired by AppRefreshBus.updateRequired.collectAsStateWithLifecycle()

    SystemBarsAppearance(darkTheme = darkTheme)

    val accent by themePreferences.accentAppearance.collectAsStateWithLifecycle(initialValue = AccentAppearance())
    HealthAppTheme(darkTheme = darkTheme, accentAppearance = accent) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            val whiteBottomBar by themePreferences.whiteBottomBar.collectAsStateWithLifecycle(initialValue = false)
            val charts by themePreferences.charts.collectAsStateWithLifecycle(initialValue = emptyMap())
            val seasonal by themePreferences.seasonalAppearance.collectAsStateWithLifecycle(initialValue = SeasonalAppearance())
            CompositionLocalProvider(LocalChartStyles provides charts, LocalSeasonalAppearance provides seasonal) {
                AppNavGraph(whiteBottomBar = whiteBottomBar)
            }
            if (updateRequired) {
                UpdateRequiredDialog()
            }
        }
    }
}

/**
 * Подстраивает контрастность иконок системных панелей под выбранную в приложении тему.
 *
 * Ориентироваться на тему системы нельзя: пользователь может включить тёмную тему
 * приложения при светлой системной — тогда тёмные иконки утонули бы в тёмном фоне.
 */
@Composable
private fun SystemBarsAppearance(darkTheme: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }
}
