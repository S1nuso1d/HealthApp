package com.example.healtapp.features.hydration.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.design.AnimatedProgressBar
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.areaWaterColor
import com.example.healtapp.features.hydration.presentation.HydrationUiState
import kotlin.math.roundToInt

@Composable
internal fun NutritionWaterCard(state: HydrationUiState, onChoose: () -> Unit) {
    val progress = state.confirmedWaterToday?.takeIf { state.target > 0 }?.let { it.toFloat() / state.target }
    val enabled = !state.isLoading && !state.savingWater
    AppCard(onClick = if (enabled) onChoose else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(Dimens.RadiusS), color = areaWaterColor().copy(alpha = 0.13f)) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null,
                    modifier = Modifier.size(36.dp).padding(8.dp), tint = areaWaterColor())
            }
            Spacer(Modifier.width(8.dp))
            Text("Вода", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (progress != null && !state.isLoading) {
                Text("${(progress * 100).roundToInt()}%", color = areaWaterColor(), style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(
            when {
                state.isLoading && state.pendingWater.todayMl == 0 -> "Обновляем…"
                state.confirmedWaterToday == null -> "Подтверждённый объём пока недоступен"
                state.target > 0 -> "${state.waterToday} / ${state.target} мл"
                else -> "${state.waterToday} мл"
            },
            modifier = Modifier.padding(vertical = Dimens.SpaceS),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (progress != null) AnimatedProgressBar(
            progress = progress, color = areaWaterColor(),
            trackColor = areaWaterColor().copy(alpha = 0.14f),
        )
        if (state.pendingWater.queuedCount > 0) {
            val label = if (state.pendingWater.todayMl > 0) {
                "На устройстве: +${state.pendingWater.todayMl} мл до подтверждения"
            } else {
                "Ожидает синхронизации: ${state.pendingWater.queuedCount}"
            }
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.pendingWater.ageReviewCount > 0) {
            Text(
                "Отправка приостановлена, нужна проверка: ${state.pendingWater.ageReviewCount}.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.pendingWater.rejectedCount > 0) {
            Text("Не удалось синхронизировать некоторые записи о воде", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error)
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
