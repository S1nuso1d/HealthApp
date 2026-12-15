package com.example.healtapp.features.demo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.feature.DemoFeature
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen

@Composable
fun DemoFeaturesScreen(
    onBack: () -> Unit,
) {
    AppScreen(
        title = "Новые возможности",
        subtitle = "Экспериментальные направления HealthApp",
        onNavigateBack = onBack,
        scrollable = true,
    ) {
        Text(
            text = "Здесь собраны функции, которые планируются к постепенному запуску. " +
                "Наличие пункта в списке не означает, что функция уже реализована.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DemoFeature.entries.forEach { feature ->
                AppCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = feature.title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Запланировано · находится в разработке",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private val DemoFeature.title: String
    get() = when (this) {
        DemoFeature.PHYSICIAN_REPORTS -> "Отчёты для врача"
        DemoFeature.HEALTH_CALENDAR -> "Календарь здоровья"
        DemoFeature.PERIOD_COMPARISON -> "Сравнение периодов"
        DemoFeature.HABIT_INSIGHTS -> "Карта привычек"
        DemoFeature.PERSONAL_GOALS -> "Персональные цели"
        DemoFeature.SMART_NOTIFICATIONS -> "Умные уведомления"
        DemoFeature.WEEKLY_HEALTH_REPORT -> "Недельный отчёт"
        DemoFeature.PERSONAL_NUTRITION_PLAN -> "Персональный план питания"
        DemoFeature.TELEGRAM_INTEGRATION -> "Интеграция с Telegram"
        DemoFeature.TRAINING_CENTER -> "Тренировочный центр"
        DemoFeature.HEALTH_COMMUNITIES_V2 -> "Сообщества HealthApp"
        DemoFeature.CHALLENGES -> "Соревнования и челленджи"
    }
}
