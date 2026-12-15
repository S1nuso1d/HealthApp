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
    caloriesConsumed: Int,
    caloriesTarget: Int,
    proteinConsumed: Float,
    proteinTarget: Float,
    fatConsumed: Float,
    fatTarget: Float,
    carbsConsumed: Float,
    carbsTarget: Float,
    caffeine: Float,
    kcalProgress: Float,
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
            Box(modifier = Modifier.fillMaxWidth()) {
                AreaSummaryCard(
                    title = stringResource(R.string.meal_kcal_title),
                    value = stringResource(R.string.meal_kcal_value, caloriesConsumed),
                    caption = if (caloriesTarget > 0) {
                        stringResource(R.string.meal_kcal_of, caloriesTarget)
                    } else {
                        stringResource(R.string.meal_no_target)
                    },
                    accent = areaFoodColor(),
                    progress = if (caloriesTarget > 0) kcalProgress.coerceIn(0f, 1f) else null,
                    modifier = Modifier.progressCelebrateEffect(celebrateToken),
                )
                IconButton(
                    onClick = onEditTargets,
                    modifier = Modifier.align(Alignment.TopEnd),
                ) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Изменить ориентиры",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (caffeine > 0f) {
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MacroChip("Белки", proteinConsumed.toInt(), proteinTarget.toInt(), "г", Modifier.weight(1f))
                MacroChip("Жиры", fatConsumed.toInt(), fatTarget.toInt(), "г", Modifier.weight(1f))
                MacroChip("Углеводы", carbsConsumed.toInt(), carbsTarget.toInt(), "г", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MacroChip(
    label: String,
    consumed: Int,
    target: Int,
    unit: String,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                "$consumed",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentPrimaryColor(),
            )
            Text(
                if (target > 0) "из $target $unit" else unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (target > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((consumed / target.toFloat()).coerceIn(0.04f, 1f))
                            .height(6.dp)
                            .background(areaFoodColor(), RoundedCornerShape(4.dp)),
                    )
                }
            }
        }
    }
}
