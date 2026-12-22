package com.example.healtapp.features.hydration.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.Text
import com.example.healtapp.MainActivity
import com.example.healtapp.data.preferences.WidgetSnapshot
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.notifications.HealthNotificationHelper
import com.example.healtapp.widget.WidgetColors
import com.example.healtapp.widget.WidgetHydrationActions
import com.example.healtapp.widget.WidgetProgressBar
import com.example.healtapp.widget.WidgetQuickChip
import com.example.healtapp.widget.WidgetSurface
import com.example.healtapp.widget.WidgetTextStyles
import com.example.healtapp.widget.widgetProgressFraction
import kotlin.math.roundToInt

val WaterAmountKey = ActionParameters.Key<Int>("water_amount_ml")
private val WaterSessionKey = ActionParameters.Key<String>("water_widget_session")
private val waterPresets = listOf(200, 250, 500)

internal data class WidgetWaterState(val snapshot: WidgetSnapshot, val session: String)

internal suspend fun currentWidgetWaterState(context: Context): WidgetWaterState? {
    val store = WidgetSnapshotStore(context)
    val marker = store.actionSessionMarker() ?: return null
    val snapshot = store.load() ?: WidgetSnapshot()
    if (store.actionSessionMarker() != marker) return null
    return WidgetWaterState(snapshot, marker)
}

internal fun widgetWaterAction(amount: Int, session: String): Action =
    actionRunCallback<AddWaterAction>(
        actionParametersOf(WaterAmountKey to amount, WaterSessionKey to session),
    )

class WaterWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val water = currentWidgetWaterState(context)
        val openHydration = actionStartActivity(Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("healthapp-widget://water/hydration")
            putExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE, "hydration")
        })
        provideContent {
            GlanceTheme { WaterWidgetContent(water, openHydration) }
        }
    }
}

@Composable
private fun WaterWidgetContent(water: WidgetWaterState?, openHydration: Action) {
    val size = LocalSize.current
    val compact = size.height < 132.dp
    val horizontalPad = if (size.width < 190.dp) 8.dp else 12.dp
    val short = size.height < 108.dp
    val amount = water?.snapshot?.takeIf { it.waterObserved && it.waterMl >= 0 }?.waterMl
    val goal = water?.snapshot?.waterGoalMl?.takeIf { it > 0 }
    val pending = water?.snapshot?.waterPendingMl?.takeIf { it > 0 }
    val percent = if (amount != null && goal != null) {
        (amount.toDouble() / goal * 100).roundToInt()
    } else null

    WidgetSurface {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = horizontalPad, vertical = if (compact) 6.dp else 10.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.fillMaxWidth().clickable(openHydration)) {
                if (!short || water == null) Text("Вода сегодня", style = WidgetTextStyles.title, maxLines = 1)
                if (water == null || amount == null) {
                    Text(if (water == null) "Откройте HealthApp" else "Нет данных", style = WidgetTextStyles.metricValue, maxLines = 1)
                } else {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                        Text("$amount мл", style = if (short) WidgetTextStyles.metricValue else WidgetTextStyles.waterHero,
                            modifier = GlanceModifier.defaultWeight(), maxLines = 1)
                        if (percent != null) Text("$percent%", style = WidgetTextStyles.metricValue, maxLines = 1)
                    }
                    Text(
                        goal?.let { "Цель: $it мл" } ?: "Цель не задана",
                        style = WidgetTextStyles.metricSub,
                        maxLines = 1,
                    )
                }
            }
            if (pending != null) {
                Text("+$pending мл в очереди", style = WidgetTextStyles.metricSub, maxLines = 1)
            }
            if (water != null) {
                if (amount != null && goal != null) {
                    Spacer(GlanceModifier.height(4.dp))
                    WidgetProgressBar(widgetProgressFraction(amount, goal), accent = WidgetColors.Water)
                }
                Spacer(GlanceModifier.height(if (compact) 4.dp else 8.dp))
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    val presets = if (size.width < 168.dp) listOf(250) else waterPresets
                    presets.forEach { preset ->
                        WidgetQuickChip(
                            label = "+$preset",
                            onClick = widgetWaterAction(preset, water.session),
                            modifier = GlanceModifier.defaultWeight().padding(horizontal = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

class AddWaterAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val amount = parameters[WaterAmountKey]?.takeIf { it in waterPresets } ?: return
        val expectedSession = parameters[WaterSessionKey] ?: return
        val water = currentWidgetWaterState(context) ?: return
        if (water.session != expectedSession) return
        WidgetHydrationActions.addWater(context, amount, expectedSessionMarker = expectedSession)
    }
}
