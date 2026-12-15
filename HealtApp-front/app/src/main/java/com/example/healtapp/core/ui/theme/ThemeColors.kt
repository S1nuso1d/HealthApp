package com.example.healtapp.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Composable
fun isAppDarkTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

@Composable
fun themedCardBlue(): Color = if (isAppDarkTheme()) CardBlueDark else CardBlue

@Composable
fun themedCardMint(): Color = if (isAppDarkTheme()) CardMintDark else CardMint

@Composable
fun themedCardLavender(): Color = if (isAppDarkTheme()) CardLavenderDark else CardLavender

/** Один цвет — одна область здоровья во всём приложении (светлая и тёмная версии). */
@Composable
fun areaSleepColor(): Color = if (isAppDarkTheme()) AccentSleepOnDark else AccentSleep

@Composable
fun areaWaterColor(): Color = if (isAppDarkTheme()) AccentWaterOnDark else AccentWater

@Composable
fun areaMoveColor(): Color = if (isAppDarkTheme()) AccentMoveOnDark else AccentMove

@Composable
fun areaFoodColor(): Color = if (isAppDarkTheme()) AccentFoodOnDark else AccentFood
