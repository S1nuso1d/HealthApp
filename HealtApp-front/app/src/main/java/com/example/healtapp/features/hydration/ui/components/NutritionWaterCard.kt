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
internal fun NutritionWaterCard(state: HydrationUiState, onChoose: () -> Unit, actionAllowed: Boolean = true) {
    val pending = state.pendingWater
    NutritionWaterCard(
        confirmedMl = state.confirmedWaterToday?.toLong(),
        target = state.target,
        isLoading = state.isLoading,
        enabled = actionAllowed && !state.isLoading && !state.savingWater,
        pendingMessage = if (pending.queuedCount > 0) {
            if (pending.todayMl > 0) "На устройстве: +${pending.todayMl} мл до подтверждения"
            else "Ожидают синхронизации: ${pending.queuedCount}"
        } else null,
        error = state.error,
        onChoose = onChoose,
    ) {
        if (pending.ageReviewCount > 0) {
            Text("Записи приостановлены, нужна проверка: ${pending.ageReviewCount}.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (pending.rejectedCount > 0) {
            Text("Не удалось синхронизировать некоторые записи о воде",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun NutritionWaterCard(
    confirmedMl: Long?,
    target: Int,
    isLoading: Boolean,
    enabled: Boolean,
    onChoose: () -> Unit,
    pendingMessage: String? = null,
    error: String? = null,
    unavailableMessage: String = "Подтверждённый объём пока недоступен",
    compareToCurrentGoal: Boolean = false,
    details: @Composable () -> Unit = {},
) {
    val progress = confirmedMl?.takeIf { target > 0 }?.let { it.toFloat() / target }
    AppCard(onClick = if (enabled) onChoose else null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(Dimens.RadiusS), color = areaWaterColor().copy(alpha = 0.13f)) {
                Icon(Icons.Filled.WaterDrop, contentDescription = null,
                    modifier = Modifier.size(36.dp).padding(8.dp), tint = areaWaterColor())
            }
            Spacer(Modifier.width(8.dp))
            Text("Вода", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (progress != null && !isLoading) {
                Text("${(progress * 100).roundToInt()}%", color = areaWaterColor(), style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(
            when {
                isLoading && pendingMessage == null -> "Загружаем…"
                confirmedMl == null -> unavailableMessage
                target > 0 -> "$confirmedMl / $target мл"
                else -> "$confirmedMl мл"
            },
            modifier = Modifier.padding(vertical = Dimens.SpaceS),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (progress != null) AnimatedProgressBar(
            progress = progress, color = areaWaterColor(),
            trackColor = areaWaterColor().copy(alpha = 0.14f),
        )
        if (compareToCurrentGoal && progress != null) {
            Text("Сравнение с текущей целью", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        pendingMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        details()
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
