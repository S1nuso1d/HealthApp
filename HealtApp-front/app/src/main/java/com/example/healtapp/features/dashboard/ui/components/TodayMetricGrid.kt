package com.example.healtapp.features.dashboard.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.data.preferences.GentleMode
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.healtapp.R
import com.example.healtapp.core.ui.components.AppCard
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

    val waterValue = stringResource(
        R.string.today_water_value,
        String.format(ru, "%.1f", uiState.waterMl / 1000f),
        String.format(ru, "%.1f", uiState.waterTargetMl / 1000f),
    )
    val waterLeft = (uiState.waterTargetMl - uiState.waterMl).coerceAtLeast(0)
    val waterDetail = if (waterLeft == 0) {
        stringResource(R.string.today_water_done)
    } else {
        stringResource(R.string.today_water_left, waterLeft)
    }

    val stepsValue = stringResource(R.string.today_steps_value, numbers.format(uiState.stepsToday))
    val stepsDetail = "Цель ${numbers.format(uiState.stepsGoal)} шагов"

    val gentle by GentleMode.enabled.collectAsStateWithLifecycle()
    // «Мягкий режим»: без калорий и полосы прогресса — только факт, что день отмечен
    val foodValue = if (gentle) {
        stringResource(if (uiState.caloriesToday > 0) R.string.gentle_food_logged else R.string.gentle_food_none)
    } else {
        "${numbers.format(uiState.caloriesToday)} / ${numbers.format(uiState.caloriesTarget)} ккал"
    }
    fun grams(value: Float?): String = value?.takeIf { it.isFinite() }?.let { numbers.format(it.roundToInt()) } ?: "—"
    val foodDetail = if (gentle) "" else "Б: ${grams(uiState.proteinToday)}  Ж: ${grams(uiState.fatToday)}  У: ${grams(uiState.carbsToday)} г"

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            TodayMetricTile(
                label = stringResource(R.string.today_tile_sleep),
                value = sleepValue,
                detail = sleepDetail,
                progress = share(uiState.sleepHours, uiState.sleepTargetHours),
                accent = areaSleepColor(),
                onClick = onOpenSleep,
                delayMillis = 0,
                modifier = Modifier.weight(1f),
            )
            TodayMetricTile(
                label = stringResource(R.string.today_tile_water),
                value = waterValue,
                detail = waterDetail,
                progress = share(uiState.waterMl.toFloat(), uiState.waterTargetMl.toFloat()),
                accent = areaWaterColor(),
                onClick = onOpenHydration,
                onAddWater = onAddWater,
                actionEnabled = !uiState.isQuickWaterSaving,
                delayMillis = 60,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
            TodayMetricTile(
                label = stringResource(R.string.today_tile_move),
                value = stepsValue,
                detail = stepsDetail,
                progress = share(uiState.stepsToday.toFloat(), uiState.stepsGoal.toFloat()),
                accent = areaMoveColor(),
                onClick = onOpenActivity,
                delayMillis = 120,
                modifier = Modifier.weight(1f),
            )
            TodayMetricTile(
                label = stringResource(R.string.today_tile_food),
                value = foodValue,
                detail = foodDetail,
                progress = if (gentle) null else share(uiState.caloriesToday.toFloat(), uiState.caloriesTarget.toFloat()),
                accent = areaFoodColor(),
                onClick = onOpenNutrition,
                delayMillis = 180,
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
    onClick: () -> Unit,
    delayMillis: Int,
    onAddWater: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    AppCard(
        modifier = modifier,
        onClick = onClick,
        enterDelayMillis = delayMillis,
    ) {
        if (onAddWater != null) {
            androidx.compose.material3.TextButton(onClick = onAddWater, enabled = actionEnabled) { Text("+250 мл") }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (progress != null) {
            AnimatedProgressBar(progress = progress, color = accent)
        } else {
            // Чтобы плитки в ряду оставались одной высоты, резервируем место под полосу
            Spacer(modifier = Modifier.height(6.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            // Пробел вместо пустой строки: сохраняет высоту строки подписи
            text = detail.ifEmpty { " " },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
