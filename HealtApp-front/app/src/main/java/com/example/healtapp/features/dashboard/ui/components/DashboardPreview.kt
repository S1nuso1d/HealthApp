package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.healtapp.features.dashboard.presentation.DashboardUiState

@Preview(name = "Баланс дня · начало", showBackground = true, widthDp = 393, heightDp = 260)
@Composable
private fun DashboardHeaderExpandedPreview() {
    TodayHeader(
        greeting = "Доброе утро",
        score = 78,
        caption = "Сводка сна, питания, воды и активности",
        collapseFraction = 0f,
    )
}

@Preview(name = "Баланс дня · середина", showBackground = true, widthDp = 393, heightDp = 180)
@Composable
private fun DashboardHeaderMidScrollPreview() {
    TodayHeader(
        greeting = "Доброе утро",
        score = 78,
        caption = "Сводка сна, питания, воды и активности",
        collapseFraction = 0.5f,
    )
}

@Preview(name = "Баланс дня · компактно", showBackground = true, widthDp = 393, heightDp = 100)
@Composable
private fun DashboardHeaderCollapsedPreview() {
    TodayHeader(
        greeting = "Доброе утро",
        score = 78,
        caption = "Сводка сна, питания, воды и активности",
        collapseFraction = 1f,
    )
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
