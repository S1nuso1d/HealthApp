package com.example.healtapp.core.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = BrandTeal,
    onPrimary = AppSurface,
    primaryContainer = Color(0xFFD5E8E5),
    onPrimaryContainer = TextPrimary,
    secondary = AccentWater,
    onSecondary = AppSurface,
    secondaryContainer = Color(0xFFD3E9EE),
    onSecondaryContainer = TextPrimary,
    tertiary = AccentSleep,
    onTertiary = AppSurface,
    tertiaryContainer = Color(0xFFE3E4F8),
    onTertiaryContainer = TextPrimary,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = AppSurface,
    onSurface = TextPrimary,
    surfaceVariant = AppSurfaceSoft,
    onSurfaceVariant = TextSecondary,
    outline = BorderSoft,
    outlineVariant = DividerSoft,
    error = ErrorColor
)

/**
 * Тёмная тема — те же мята и небо, только осветлённые под тёмный фон.
 *
 * Раньше здесь была отдельная чёрно-серая палитра: тёмная тема выглядела как
 * другое приложение. Теперь роли совпадают со светлой темой (primary — небо,
 * secondary — мята), поэтому один и тот же экран узнаётся в обеих темах.
 */
private val DarkColors = darkColorScheme(
    primary = BrandTealOnDark,
    onPrimary = Color(0xFF06201D),
    primaryContainer = Color(0xFF1B4A46),
    onPrimaryContainer = Color(0xFFD5F2EE),
    secondary = AccentWaterOnDark,
    onSecondary = Color(0xFF03242B),
    secondaryContainer = Color(0xFF17454F),
    onSecondaryContainer = Color(0xFFD0EEF4),
    tertiary = AccentSleepOnDark,
    onTertiary = Color(0xFF14163F),
    background = AppBackgroundDark,
    onBackground = TextPrimaryDark,
    surface = AppSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = AppSurfaceSoftDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderSoftDark,
    outlineVariant = Color(0xFF25332F),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3A0906),
)

@Composable
fun HealthAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    /**
     * Material You: подхватывать цвета обоев системы.
     *
     * Выключено по умолчанию — бирюзовый бренд и цвета областей (сон, вода, движение, еда) и подменять их
     * обоями стоит только по явному желанию пользователя.
     */
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        // Динамическая палитра появилась в Android 12; на более старых версиях
        // системного источника цветов просто нет.
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
