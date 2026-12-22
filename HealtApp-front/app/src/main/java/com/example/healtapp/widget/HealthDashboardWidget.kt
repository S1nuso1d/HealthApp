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
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import com.example.healtapp.MainActivity
import com.example.healtapp.data.preferences.WidgetSnapshot
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.notifications.HealthNotificationHelper
import java.text.NumberFormat
import java.util.Locale

class HealthDashboardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetSnapshotStore(context).load()
        val openDashboard = openDashboardWidgetRoute(context, "dashboard")
        val openSleep = openDashboardWidgetRoute(context, "sleep")
        val openActivity = openDashboardWidgetRoute(context, "activity")
        val openHydration = openDashboardWidgetRoute(context, "hydration")
        val openNutrition = openDashboardWidgetRoute(context, "nutrition")

        provideContent {
            GlanceTheme {
                HealthDashboardWidgetContent(
                    snapshot, openDashboard, openSleep, openActivity, openHydration, openNutrition,
                )
            }
        }
    }
}

private fun openDashboardWidgetRoute(context: Context, route: String): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("healthapp-widget://open/$route")
            putExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE, route)
        },
    )

private data class DashboardWidgetMetric(
    val label: String,
    val value: String?,
    val progress: Float?,
    val accent: ColorProvider,
    val tint: ColorProvider,
    val open: Action,
)

@Composable
private fun HealthDashboardWidgetContent(
    snapshot: WidgetSnapshot?,
    openDashboard: Action,
    openSleep: Action,
    openActivity: Action,
    openHydration: Action,
    openNutrition: Action,
) {
    val size = LocalSize.current
    WidgetSurface {
        if (snapshot == null || size.width < 136.dp || size.height < 95.dp) {
            Column(
                modifier = GlanceModifier.fillMaxSize().clickable(openDashboard).padding(10.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
            ) {
                Text("HealthApp", style = WidgetTextStyles.title, maxLines = 1)
                Spacer(GlanceModifier.height(4.dp))
                Text("Откройте HealthApp", style = WidgetTextStyles.chip, maxLines = 2)
            }
        } else {
            val sleep = snapshot.sleepHours.takeIf { snapshot.sleepObserved && it.isFinite() && it >= 0f }
            val water = snapshot.waterMl.takeIf { snapshot.waterObserved && it >= 0 }
            val steps = snapshot.stepsToday.takeIf { snapshot.stepsObserved && it >= 0 }
            val calories = snapshot.caloriesToday.takeIf { snapshot.caloriesObserved && it >= 0 }
            val metrics = listOf(
                DashboardWidgetMetric(
                    "Сон", sleep?.let { "${formatWidgetHours(it)} ч" },
                    sleep?.let { value -> snapshot.sleepTargetHours.takeIf { it.isFinite() && it > 0f }?.let { value / it } },
                    WidgetColors.Sleep, WidgetColors.SleepTint, openSleep,
                ),
                DashboardWidgetMetric(
                    "Вода", water?.let { "${formatSteps(it)} мл" },
                    water?.let { value -> snapshot.waterGoalMl.takeIf { it > 0 }?.let { value.toFloat() / it } },
                    WidgetColors.Water, WidgetColors.WaterTint, openHydration,
                ),
                DashboardWidgetMetric(
                    "Шаги", steps?.let(::formatSteps),
                    steps?.let { value -> snapshot.stepsGoal.takeIf { it > 0 }?.let { value.toFloat() / it } },
                    WidgetColors.Steps, WidgetColors.StepsTint, openActivity,
                ),
                DashboardWidgetMetric(
                    "Питание", calories?.let { "${formatSteps(it)} ккал" },
                    calories?.let { value -> snapshot.caloriesTarget.takeIf { it > 0 }?.let { value.toFloat() / it } },
                    WidgetColors.Nutrition, WidgetColors.NutritionTint, openNutrition,
                ),
            )
            val singleRow = size.width >= 320.dp && size.height < 155.dp
            val showHeader = size.height >= (if (singleRow) 112.dp else 128.dp)
            val showProgress = size.height >= (if (singleRow) 115.dp else 145.dp)
            Column(GlanceModifier.fillMaxSize().padding(if (showHeader) 9.dp else 6.dp)) {
                if (showHeader) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().clickable(openDashboard).padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Vertical.CenterVertically,
                    ) {
                        Text(
                            if (size.width >= 232.dp) "Сегодня · HealthApp" else "Сегодня",
                            style = WidgetTextStyles.title,
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1,
                        )
                        snapshot.healthScore.takeIf { snapshot.healthScoreObserved && it in 0..100 && size.width >= 205.dp }
                            ?.let { Text("Баланс $it", style = WidgetTextStyles.chip, maxLines = 1) }
                    }
                    Spacer(GlanceModifier.height(5.dp))
                }
                val rows = if (singleRow) listOf(metrics) else metrics.chunked(2)
                rows.forEachIndexed { index, row ->
                    if (index > 0) Spacer(GlanceModifier.height(5.dp))
                    Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                        row.forEachIndexed { column, metric ->
                            if (column > 0) Spacer(GlanceModifier.width(5.dp))
                            DashboardWidgetTile(
                                metric = metric,
                                showProgress = showProgress,
                                compact = !showHeader,
                                modifier = GlanceModifier.defaultWeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardWidgetTile(
    metric: DashboardWidgetMetric,
    showProgress: Boolean,
    compact: Boolean,
    modifier: GlanceModifier,
) {
    Column(
        modifier = modifier.fillMaxHeight()
            .background(metric.tint).cornerRadius(12.dp).clickable(metric.open)
            .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 3.dp else 5.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(metric.label, style = WidgetTextStyles.sectionLabel.copy(color = metric.accent), maxLines = 1)
        Text(metric.value ?: "—", style = WidgetTextStyles.metricValue, maxLines = 1)
        if (showProgress && metric.progress != null) {
            Spacer(GlanceModifier.height(4.dp))
            WidgetProgressBar(metric.progress, accent = metric.accent)
        }
    }
}

private fun formatWidgetHours(hours: Float): String = NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU")).apply {
    maximumFractionDigits = 1
    isGroupingUsed = false
}.format(hours)

class HealthDashboardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HealthDashboardWidget()
}
