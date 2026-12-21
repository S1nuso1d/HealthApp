package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.data.preferences.GentleMode
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.R
import com.example.healtapp.core.ui.design.AnimatedProgressBar
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.areaFoodColor
import com.example.healtapp.core.ui.theme.areaMoveColor
import com.example.healtapp.core.ui.theme.areaSleepColor
import com.example.healtapp.core.ui.theme.areaWaterColor
import com.example.healtapp.features.dashboard.presentation.DashboardUiState
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/** Четыре плитки дня: сон, вода, движение, питание — у каждой свой цвет и полоса прогресса. */
@Composable
fun TodayMetricGrid(
    uiState: DashboardUiState,
    onOpenSleep: () -> Unit,
    onOpenHydration: () -> Unit,
    onOpenNutrition: () -> Unit,
    onOpenActivity: () -> Unit,
    modifier: Modifier = Modifier,
    onAddWater: (() -> Unit)? = null,
) {
    val ru = Locale.forLanguageTag("ru")
    val numbers = NumberFormat.getIntegerInstance(ru)

    fun share(value: Float, target: Float): Float = if (target > 0f) (value / target).coerceIn(0f, 1f) else 0f

    val totalSleepMinutes = (uiState.sleepHours * 60f).roundToInt()
    val sleepValue = stringResource(R.string.today_duration_hm, totalSleepMinutes / 60, totalSleepMinutes % 60)
    val sleepDetail = if (uiState.sleepQuality != "—" && uiState.sleepQuality.isNotBlank()) {
        stringResource(R.string.today_sleep_quality, uiState.sleepQuality)
    } else {
        stringResource(R.string.today_sleep_goal, String.format(ru, "%.1f", uiState.sleepTargetHours))
    }

    val waterValue = "${numbers.format(uiState.waterMl)} мл"
    val waterLeft = (uiState.waterTargetMl - uiState.waterMl).coerceAtLeast(0)
    val waterDetail = if (waterLeft == 0) {
        stringResource(R.string.today_water_done)
    } else {
        stringResource(R.string.today_water_left, waterLeft)
    }

    val stepsValue = pluralStringResource(R.plurals.today_steps_value, uiState.stepsToday, numbers.format(uiState.stepsToday))
    val stepsDetail = "Цель " + pluralStringResource(R.plurals.today_steps_value, uiState.stepsGoal, numbers.format(uiState.stepsGoal))

    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()
    // «Мягкий режим»: без калорий и полосы прогресса — только факт, что день отмечен
    val foodValue = if (gentle) {
        stringResource(if (uiState.caloriesToday > 0) R.string.gentle_food_logged else R.string.gentle_food_none)
    } else {
        "${numbers.format(uiState.caloriesToday)} ккал"
    }
    fun grams(value: Float?): String = value?.takeIf { it.isFinite() }?.let { numbers.format(it.roundToInt()) } ?: "—"
    val hasMacros = listOf(uiState.proteinToday, uiState.fatToday, uiState.carbsToday)
        .any { it != null && it.isFinite() && it > 0f }
    val foodDetail = if (gentle || !hasMacros) "" else {
        "Б:${grams(uiState.proteinToday)}  Ж:${grams(uiState.fatToday)}  У:${grams(uiState.carbsToday)} г"
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            TodayMetricTile(
                label = stringResource(R.string.today_tile_sleep),
                value = sleepValue,
                detail = sleepDetail,
                progress = share(uiState.sleepHours, uiState.sleepTargetHours),
                accent = areaSleepColor(),
                icon = Icons.Filled.Bedtime,
                onClick = onOpenSleep,
                modifier = Modifier.weight(1f),
            )
            TodayMetricTile(
                label = stringResource(R.string.today_tile_water),
                value = waterValue,
                detail = waterDetail,
                progress = share(uiState.waterMl.toFloat(), uiState.waterTargetMl.toFloat()),
                accent = areaWaterColor(),
                icon = Icons.Filled.WaterDrop,
                onClick = onOpenHydration,
                onAddWater = onAddWater,
                actionEnabled = !uiState.isQuickWaterSaving,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            TodayMetricTile(
                label = stringResource(R.string.today_tile_move),
                value = stepsValue,
                detail = stepsDetail,
                progress = share(uiState.stepsToday.toFloat(), uiState.stepsGoal.toFloat()),
                accent = areaMoveColor(),
                icon = Icons.AutoMirrored.Filled.DirectionsWalk,
                onClick = onOpenActivity,
                modifier = Modifier.weight(1f),
            )
            TodayMetricTile(
                label = stringResource(R.string.today_tile_food),
                value = foodValue,
                detail = foodDetail,
                progress = if (gentle) null else share(uiState.caloriesToday.toFloat(), uiState.caloriesTarget.toFloat()),
                accent = areaFoodColor(),
                icon = Icons.Filled.Restaurant,
                onClick = onOpenNutrition,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TodayMetricTile(
    label: String,
    value: String,
    detail: String,
    progress: Float?,
    accent: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    onAddWater: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxHeight(),
        onClick = onClick,
        shape = RoundedCornerShape(Dimens.RadiusL),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(Dimens.SpaceM), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Box(Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget)) {
                Surface(
                    modifier = Modifier.align(Alignment.CenterStart),
                    shape = RoundedCornerShape(Dimens.RadiusS),
                    color = accent.copy(alpha = 0.13f),
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp).padding(8.dp), tint = accent)
                }
                if (onAddWater != null) {
                    IconButton(onClick = onAddWater, enabled = actionEnabled, modifier = Modifier.align(Alignment.CenterEnd)) {
                        Icon(Icons.Filled.Add, contentDescription = "Добавить 250 мл воды")
                    }
                }
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f, fill = true))
            if (progress != null) {
                AnimatedProgressBar(
                    progress = progress,
                    color = accent,
                    height = 4.dp,
                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                minLines = 2,
            )
        }
    }
}
