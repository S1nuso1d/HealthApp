package com.example.healtapp.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.glance.color.ColorProvider
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle

object WidgetColors {
    val Mint = 0xFF1DD1A1
    val MintDark = 0xFF10AC84
    val Sky = 0xFF54A0FF
    val SkyDark = 0xFF2E86DE

    fun fixed(hex: Long) = ColorProvider(day = Color(hex), night = Color(hex))

    val Surface = ColorProvider(
        day = Color(0xFFF7F5EE),
        night = Color(0xFF192321),
    )
    val SurfaceBorder = ColorProvider(
        day = Color(0xFFDCE3D9),
        night = Color(0xFF354540),
    )
    val TextPrimary = ColorProvider(
        day = Color(0xFF132B27),
        night = Color(0xFFF1F6F2),
    )
    val TextMuted = ColorProvider(
        day = Color(0xFF536963),
        night = Color(0xFFBACBC4),
    )
    val OnHero = fixed(0xFFFFFFFF)
    val HeroMuted = fixed(0xD9FFFFFF)
    val Track = ColorProvider(
        day = Color(0xFFE3E7DF),
        night = Color(0xFF35443F),
    )
    val Accent = pair(0xFF126C62, 0xFF83DCCD)
    val AccentMint = Accent
    val ButtonFill = pair(0xFF126C62, 0xFF83DCCD)
    val ButtonText = pair(0xFFFFFFFF, 0xFF0D302A)
    val ChipBg = ColorProvider(
        day = Color(0xFFE2EFE8),
        night = Color(0xFF293C36),
    )
    val ChipText = ColorProvider(
        day = Color(0xFF126C62),
        night = Color(0xFF95DED0),
    )
    private fun pair(day: Long, night: Long) = ColorProvider(day = Color(day), night = Color(night))

    val Sleep = pair(0xFF664982, 0xFFD8B8F4)
    val Water = pair(0xFF255B82, 0xFFA8D6F4)
    val Steps = pair(0xFF346947, 0xFFA6DAB1)
    val Nutrition = pair(0xFF8A4F24, 0xFFF5BE8C)
    val SleepTint = pair(0xFFF0E8F7, 0xFF342A40)
    val WaterTint = pair(0xFFE8F1F8, 0xFF233745)
    val StepsTint = pair(0xFFE7F0E7, 0xFF293D31)
    val NutritionTint = pair(0xFFF7EDE0, 0xFF403128)
}

object WidgetTextStyles {
    val heroScore = TextStyle(
        color = WidgetColors.OnHero,
        fontSize = 36.sp,
        fontWeight = FontWeight.Bold,
    )
    val heroLabel = TextStyle(
        color = WidgetColors.HeroMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
    )
    val heroBrief = TextStyle(
        color = WidgetColors.OnHero,
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
    )
    val sectionLabel = TextStyle(
        color = WidgetColors.TextMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
    )
    val metricValue = TextStyle(
        color = WidgetColors.TextPrimary,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
    )
    val metricSub = TextStyle(
        color = WidgetColors.TextMuted,
        fontSize = 9.sp,
    )
    val title = TextStyle(
        color = WidgetColors.TextPrimary,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
    )
    val waterHero = TextStyle(
        color = WidgetColors.TextPrimary,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
    )
    val chip = TextStyle(
        color = WidgetColors.ChipText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
    val button = TextStyle(
        color = WidgetColors.ButtonText,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
fun widgetProgressFraction(current: Int, goal: Int): Float =
    if (goal > 0) (current.toFloat() / goal.toFloat()).coerceIn(0f, 1f) else 0f

@Composable
fun widgetProgressFraction(current: Float, goal: Float): Float =
    if (goal > 0f) (current / goal).coerceIn(0f, 1f) else 0f

fun formatSteps(value: Int): String =
    "%,d".format(value).replace(',', ' ')
