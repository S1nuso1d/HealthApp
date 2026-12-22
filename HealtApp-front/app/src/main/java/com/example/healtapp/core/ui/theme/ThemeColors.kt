package com.example.healtapp.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Composable
fun isAppDarkTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun accentOr(classic: Color): Color = LocalAccentPalette.current?.let { Color(it.foreground) } ?: classic

@Composable
fun accentContainerOr(classic: Color): Color = LocalAccentPalette.current?.let { Color(it.container) } ?: classic

@Composable
fun onAccentOr(classic: Color): Color = LocalAccentPalette.current?.let { Color(it.onAccent) } ?: classic

@Composable
fun onAccentContainerOr(classic: Color): Color = LocalAccentPalette.current?.let { Color(it.onContainer) } ?: classic

@Composable
fun themedCardBlue(): Color = accentContainerOr(if (isAppDarkTheme()) CardBlueDark else CardBlue)

@Composable
fun themedCardMint(): Color = accentContainerOr(if (isAppDarkTheme()) CardMintDark else CardMint)

@Composable
fun themedCardLavender(): Color = accentContainerOr(if (isAppDarkTheme()) CardLavenderDark else CardLavender)

/** Один цвет — одна область здоровья во всём приложении (светлая и тёмная версии). */
@Composable
fun areaSleepColor(): Color = accentOr(if (isAppDarkTheme()) AccentSleepOnDark else AccentSleep)

@Composable
fun areaWaterColor(): Color = accentOr(if (isAppDarkTheme()) AccentWaterOnDark else AccentWater)

@Composable
fun areaMoveColor(): Color = accentOr(if (isAppDarkTheme()) AccentMoveOnDark else AccentMove)

@Composable
fun areaFoodColor(): Color = accentOr(if (isAppDarkTheme()) AccentFoodOnDark else AccentFood)
