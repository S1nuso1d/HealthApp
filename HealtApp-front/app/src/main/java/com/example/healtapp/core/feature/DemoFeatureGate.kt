package com.example.healtapp.core.feature

/**
 * Единый каталог функций, которые выпускаются постепенно.
 *
 * Существующие экраны приложения не добавляются сюда: демо-режим не должен
 * менять доступ к уже работающим возможностям HealthApp.
 */
enum class DemoFeature {
    PHYSICIAN_REPORTS,
    HEALTH_CALENDAR,
    PERIOD_COMPARISON,
    HABIT_INSIGHTS,
    PERSONAL_GOALS,
    SMART_NOTIFICATIONS,
    WEEKLY_HEALTH_REPORT,
    PERSONAL_NUTRITION_PLAN,
    TELEGRAM_INTEGRATION,
    TRAINING_CENTER,
    HEALTH_COMMUNITIES_V2,
    CHALLENGES,
}

/**
 * Централизованная политика доступности экспериментальных функций.
 *
 * UI и навигация должны обращаться к этому классу, а не проверять
 * состояние демо-режима собственными условиями.
 */
object DemoFeatureGate {

    fun isAvailable(
        feature: DemoFeature,
        demoModeEnabled: Boolean,
    ): Boolean = demoModeEnabled

    fun availableFeatures(
        demoModeEnabled: Boolean,
    ): Set<DemoFeature> = if (demoModeEnabled) {
        DemoFeature.entries.toSet()
    } else {
        emptySet()
    }
}
