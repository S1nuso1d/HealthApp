package com.example.healtapp.features.hydration.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
internal fun NutritionWaterCard(state: HydrationUiState, onQuickAdd: () -> Unit, onChoose: () -> Unit) {
    val progress = if (state.target > 0) state.waterToday.toFloat() / state.target else null
    val enabled = !state.isLoading && !state.savingWater
    AppCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Вода", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (progress != null && !state.isLoading) {
                Text("${(progress * 100).roundToInt()}%", color = areaWaterColor(), style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(
            when {
                state.isLoading -> "Обновляем…"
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
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onQuickAdd, enabled = enabled) { Text("+250 мл") }
            TextButton(onClick = onChoose, enabled = enabled) { Text("Другой объём") }
        }
    }
}
