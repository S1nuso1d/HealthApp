package com.example.healtapp.widget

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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import com.example.healtapp.features.hydration.widget.currentWidgetWaterState
import com.example.healtapp.features.hydration.widget.widgetWaterAction
import com.example.healtapp.notifications.HealthNotificationHelper

class QuickActionsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val water = currentWidgetWaterState(context)
        provideContent {
            GlanceTheme {
                QuickActionsWidgetContent(
                    quickWater = water?.let { widgetWaterAction(250, it.session) },
                    openDashboard = openRoute(context, "dashboard"),
                    openNutrition = openRoute(context, "nutrition"),
                    openActivity = openRoute(context, "activity"),
                )
            }
        }
    }
}

private fun openRoute(context: Context, route: String): Action =
    actionStartActivity(Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        data = Uri.parse("healthapp-widget://quick/$route")
        putExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE, route)
    })

@Composable
private fun QuickActionsWidgetContent(
    quickWater: Action?,
    openDashboard: Action,
    openNutrition: Action,
    openActivity: Action,
) {
    val size = LocalSize.current
    val narrow = size.width < 245.dp
    val short = size.height < 60.dp
    WidgetSurface {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            if (!short || quickWater == null) {
                Text(
                    text = if (quickWater == null) "Откройте HealthApp" else "Быстрые действия",
                    modifier = GlanceModifier.clickable(openDashboard),
                    style = WidgetTextStyles.title,
                    maxLines = 1,
                )
                Spacer(GlanceModifier.height(3.dp))
            }
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                quickWater?.let {
                    QuickRouteChip("Вода", it, GlanceModifier.defaultWeight().padding(end = 3.dp), "+250 мл")
                }
                QuickRouteChip(if (narrow) "Еда" else "Питание", openNutrition,
                    GlanceModifier.defaultWeight().padding(horizontal = 2.dp))
                QuickRouteChip(if (narrow) "Шаги" else "Движение", openActivity,
                    GlanceModifier.defaultWeight().padding(horizontal = 2.dp))
                QuickRouteChip("Главная", openDashboard, GlanceModifier.defaultWeight().padding(start = 3.dp))
            }
        }
    }
}

@Composable
private fun QuickRouteChip(label: String, onClick: Action, modifier: GlanceModifier, detail: String? = null) {
    Column(
        modifier = modifier.height(36.dp).background(if (detail == null) WidgetColors.ChipBg else WidgetColors.WaterTint)
            .clickable(onClick).padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(label, style = WidgetTextStyles.chip, maxLines = 1)
        if (detail != null) Text(detail, style = WidgetTextStyles.metricSub, maxLines = 1)
    }
}

class QuickActionsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickActionsWidget()
}
