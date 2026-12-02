package com.example.healtapp.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Палитра «спокойная и честная»: тёплый нейтральный фон, чернильный текст, один
 * глубокий бирюзовый бренд-цвет и по одному акценту на область здоровья.
 *
 * Старые имена (MintPrimary, SkyPrimary…) оставлены, чтобы не править 190 файлов
 * сразу: они указывают на новые значения. В новом коде используйте Brand* и Accent*.
 */

// ---- Бренд ----
val BrandTeal = Color(0xFF1F6F6B)
val BrandTealDark = Color(0xFF17504E)
val BrandTealOnDark = Color(0xFF5CCBBE)
/** Светлый оттенок для колец и деталей поверх тёмно-бирюзового hero-блока. */
val HeroAccentSoft = Color(0xFFBFEDE6)

// ---- Акценты областей: один цвет = одна область во всём приложении ----
val AccentSleep = Color(0xFF4B52C9)
val AccentWater = Color(0xFF0E8FA3)
val AccentMove = Color(0xFF2F8F5B)
val AccentFood = Color(0xFFC9771A)

val AccentSleepOnDark = Color(0xFF9AA0F2)
val AccentWaterOnDark = Color(0xFF5CC8DA)
val AccentMoveOnDark = Color(0xFF6CD19A)
val AccentFoodOnDark = Color(0xFFEBA757)

// ---- Совместимость со старыми именами ----
val MintPrimary = BrandTeal
val MintPrimaryDark = BrandTealDark
val SkyPrimary = AccentWater
val SkyPrimaryDark = Color(0xFF0B6F80)

// ---- Фон и поверхности ----
val AppBackgroundTop = Color(0xFFF6F4EF)
val AppBackgroundBottom = Color(0xFFF6F4EF)
val AppBackground = Color(0xFFF6F4EF)

/** Тёмная тема: не чисто чёрный, с лёгким зелёным подтоном — в тон бирюзовому бренду. */
val AppBackgroundTopDark = Color(0xFF0F1514)
val AppBackgroundBottomDark = Color(0xFF111917)
val AppBackgroundDark = Color(0xFF0F1514)

val AppSurface = Color(0xFFFFFFFF)
val AppSurfaceSoft = Color(0xFFFBFAF7)

val AppSurfaceDark = Color(0xFF18201F)
val AppSurfaceSoftDark = Color(0xFF202A28)

/** Осветлённые бренд и вода: на тёмном фоне исходные тона теряют контраст. */
val MintOnDark = BrandTealOnDark
val MintOnDarkSoft = Color(0xFF2E8F86)
val SkyOnDark = AccentWaterOnDark
val SkyOnDarkSoft = Color(0xFF2A8EA0)

// ---- Текст (контраст с белым/фоном не ниже WCAG AA для основного и вторичного текста) ----
val TextPrimary = Color(0xFF17201F)
val TextSecondary = Color(0xFF55605B)
val TextHint = Color(0xFF8A938E)

val TextPrimaryDark = Color(0xFFEEF2EF)
val TextSecondaryDark = Color(0xFFA9B6B1)

val BorderSoft = Color(0x1F17201F)
val DividerSoft = Color(0x1417201F)

val BorderSoftDark = Color(0x2EEEF2EF)
val DividerSoftDark = Color(0x1FEEF2EF)

val ErrorColor = Color(0xFFC62F2A)
val SuccessColor = Color(0xFF2F8F5B)
val WarningColor = Color(0xFFC9771A)

// ---- Подложки карточек: вода / активность / сон ----
val CardBlue = Color(0xFFE5F1F3)
val CardMint = Color(0xFFE6F1EA)
val CardLavender = Color(0xFFEBEBF8)

val CardBlueDark = Color(0xFF14292D)
val CardMintDark = Color(0xFF142A20)
val CardLavenderDark = Color(0xFF1E2040)
