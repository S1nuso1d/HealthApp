package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.healtapp.features.dashboard.presentation.DashboardUiState

@Preview(name = "Баланс дня", showBackground = true, widthDp = 393)
@Preview(name = "Узкий экран", showBackground = true, widthDp = 320, fontScale = 1.4f)
@Composable
private fun DashboardHeaderPreview() {
    com.example.healtapp.core.ui.theme.HealthAppTheme(darkTheme = false) {
        TodayHeader(greeting = "Доброе утро", score = 78, isEvening = false)
    }
}

@Preview(name = "Карточки здоровья", showBackground = true, widthDp = 393, heightDp = 360)
@Composable
private fun DashboardMetricGridPreview() {
    TodayMetricGrid(
        uiState = DashboardUiState(
            sleepHours = 7.5f,
            sleepTargetHours = 8f,
            waterMl = 1250,
            waterTargetMl = 2500,
            stepsToday = 4200,
            stepsGoal = 10000,
            caloriesToday = 1450,
            caloriesTarget = 2200,
            proteinToday = 85f,
            fatToday = 43f,
            carbsToday = 123f,
        ),
        onOpenSleep = {},
        onOpenHydration = {},
        onOpenNutrition = {},
        onOpenActivity = {},
    )
}
