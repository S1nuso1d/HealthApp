package com.example.healtapp.features.meal.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.R
import com.example.healtapp.core.ui.design.AreaSummaryCard
import com.example.healtapp.core.ui.theme.areaFoodColor
import com.example.healtapp.data.preferences.GentleMode
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.ProgressRing
import com.example.healtapp.core.ui.components.progressCelebrateEffect
import com.example.healtapp.core.ui.theme.brandingGradient
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.heroContentColor

@Composable
fun MealNutritionSummaryCard(
    caloriesConsumed: Int?,
    caloriesTarget: Int,
    proteinConsumed: Float?,
    proteinTarget: Float,
    fatConsumed: Float?,
    fatTarget: Float,
    carbsConsumed: Float?,
    carbsTarget: Float,
    caffeine: Float?,
    isHistorical: Boolean = false,
    dataStatus: String? = null,
    targetsHint: String? = null,
    celebrateToken: Int = 0,
    onEditTargets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (gentle) {
            // «Мягкий режим»: без калорий, норм и сравнения «съедено / цель»
            AppCard {
                Text(
                    text = stringResource(R.string.gentle_meals_hidden),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            AppCard(modifier = Modifier.progressCelebrateEffect(celebrateToken)) {
                val remaining = caloriesConsumed?.let { caloriesTarget - it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val value = if (caloriesTarget > 0) remaining?.let { kotlin.math.abs(it) } else caloriesConsumed
                        Text(
                            when {
                                value == null -> "— ккал"
                                remaining != null && remaining < 0 && caloriesTarget > 0 -> "+$value ккал"
                                else -> "$value ккал"
                            },
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        )
                        Text(
                            when {
                                caloriesConsumed == null -> "Нет подтверждённого итога по калориям"
                                caloriesTarget > 0 -> "Съедено $caloriesConsumed из $caloriesTarget ккал"
                                else -> stringResource(R.string.meal_no_target)
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (caloriesTarget > 0 && caloriesConsumed != null) ProgressRing(
                        progress = (caloriesConsumed / caloriesTarget.toFloat()).coerceIn(0f, 1.15f),
                        text = "${(caloriesConsumed * 100f / caloriesTarget).toInt()}%",
                        color = areaFoodColor(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MacroChip("Белки", proteinConsumed?.toInt(), proteinTarget.toInt(), "г", Modifier.weight(1f))
                    MacroChip("Жиры", fatConsumed?.toInt(), fatTarget.toInt(), "г", Modifier.weight(1f))
                    MacroChip("Углеводы", carbsConsumed?.toInt(), carbsTarget.toInt(), "г", Modifier.weight(1f))
                }
                if (isHistorical && (caloriesTarget > 0 || proteinTarget > 0f || fatTarget > 0f || carbsTarget > 0f)) {
                    Text("Сравнение с текущими целями", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                dataStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (caffeine != null && caffeine > 0f) {
                Text(
                    text = stringResource(R.string.meal_caffeine, caffeine.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            targetsHint?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MacroChip(
    label: String,
    consumed: Int?,
    target: Int,
    unit: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = when {
                target > 0 -> "${consumed ?: "—"}/$target $unit"
                else -> "${consumed ?: "—"} $unit"
            },
            style = MaterialTheme.typography.labelLarge,
        )
        if (target > 0 && consumed != null) com.example.healtapp.core.ui.design.AnimatedProgressBar(
            progress = consumed / target.toFloat(), color = areaFoodColor(), height = 4.dp,
            trackColor = areaFoodColor().copy(alpha = 0.14f),
        )
    }
}
