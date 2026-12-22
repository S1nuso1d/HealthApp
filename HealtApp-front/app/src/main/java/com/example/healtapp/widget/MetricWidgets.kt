package com.example.healtapp.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import com.example.healtapp.MainActivity
import com.example.healtapp.R
import com.example.healtapp.core.navigation.NavRoutes
import com.example.healtapp.data.preferences.WidgetSnapshot
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.notifications.HealthNotificationHelper
import java.io.IOException
import java.util.Locale
import kotlin.math.roundToInt

class SleepMetricWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideMetricWidget(context, WidgetMetric.Sleep)
}

class StepsMetricWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideMetricWidget(context, WidgetMetric.Steps)
}

class NutritionMetricWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) =
        provideMetricWidget(context, WidgetMetric.Nutrition)
}

class SleepMetricWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SleepMetricWidget()
}

class StepsMetricWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StepsMetricWidget()
}

class NutritionMetricWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NutritionMetricWidget()
}

private enum class WidgetMetric(val title: String, val route: String, val icon: Int) {
    Sleep("Сон", NavRoutes.Sleep.route, R.drawable.ic_widget_sleep),
    Steps("Шаги", NavRoutes.Activity.route, R.drawable.ic_widget_steps),
    Nutrition("Питание", NavRoutes.Nutrition.route, R.drawable.ic_widget_nutrition),
}

private data class MetricReading(
    val value: String,
    val goal: String?,
    val progress: Float?,
)

private suspend fun GlanceAppWidget.provideMetricWidget(context: Context, metric: WidgetMetric) {
    val snapshot = try {
        WidgetSnapshotStore(context).load()
    } catch (_: IOException) {
        null
    }
    val reading = snapshot?.reading(metric)
    val open = actionStartActivity(Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        // Intent identity must differ: extras alone don't distinguish PendingIntents.
        data = Uri.parse("healthapp-widget://metric/${metric.route}")
        putExtra(HealthNotificationHelper.EXTRA_NAV_ROUTE, metric.route)
    })
    provideContent { MetricWidgetCard(metric, reading, open) }
}

private fun WidgetSnapshot.reading(metric: WidgetMetric): MetricReading? {
    fun steps(value: Int) = formatSteps(value)
    fun kcal(value: Int) = "${formatSteps(value)} ккал"
    fun hours(value: Float): String {
        val totalMinutes = (value * 60f).roundToInt()
        return when {
            totalMinutes < 60 -> "$totalMinutes мин"
            totalMinutes % 60 == 0 -> "${totalMinutes / 60} ч"
            else -> String.format(Locale.ROOT, "%d ч %02d мин", totalMinutes / 60, totalMinutes % 60)
        }
    }

    return when (metric) {
        WidgetMetric.Sleep -> {
            if (!sleepObserved || !sleepHours.isFinite() || sleepHours < 0f) return null
            val target = sleepTargetHours.takeIf { it.isFinite() && it > 0f }
            MetricReading(hours(sleepHours), target?.let(::hours), target?.let { progress(sleepHours, it) })
        }
        WidgetMetric.Steps -> {
            if (!stepsObserved || stepsToday < 0) return null
            val target = stepsGoal.takeIf { it > 0 }
            MetricReading(steps(stepsToday), target?.let(::steps), target?.let { progress(stepsToday.toFloat(), it.toFloat()) })
        }
        WidgetMetric.Nutrition -> {
            if (!caloriesObserved || caloriesToday < 0) return null
            val target = caloriesTarget.takeIf { it > 0 }
            MetricReading(kcal(caloriesToday), target?.let(::kcal), target?.let { progress(caloriesToday.toFloat(), it.toFloat()) })
        }
    }
}

private fun progress(value: Float, goal: Float) = (value / goal).coerceIn(0f, 1f)

@Composable
private fun MetricWidgetCard(metric: WidgetMetric, reading: MetricReading?, open: Action) {
    val accent = when (metric) {
        WidgetMetric.Sleep -> WidgetColors.Sleep
        WidgetMetric.Steps -> WidgetColors.Steps
        WidgetMetric.Nutrition -> WidgetColors.Nutrition
    }
    val tint = when (metric) {
        WidgetMetric.Sleep -> WidgetColors.SleepTint
        WidgetMetric.Steps -> WidgetColors.StepsTint
        WidgetMetric.Nutrition -> WidgetColors.NutritionTint
    }
    WidgetSurface(modifier = GlanceModifier.clickable(open)) {
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
                Box(
                    modifier = GlanceModifier.size(20.dp).background(tint),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        provider = ImageProvider(metric.icon),
                        contentDescription = null,
                        modifier = GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(accent),
                    )
                }
                Spacer(GlanceModifier.width(6.dp))
                Text(metric.title, style = WidgetTextStyles.sectionLabel, maxLines = 1)
            }
            Spacer(GlanceModifier.height(3.dp))
            if (reading == null) {
                Text("Нет данных", style = WidgetTextStyles.metricValue, maxLines = 1)
                Text("Открыть HealthApp", style = WidgetTextStyles.metricSub, maxLines = 1)
            } else {
                Text(reading.value, style = WidgetTextStyles.metricValue, maxLines = 1)
                if (reading.goal != null && reading.progress != null) {
                    Text("Цель: ${reading.goal}", style = WidgetTextStyles.metricSub, maxLines = 1)
                    Spacer(GlanceModifier.height(3.dp))
                    WidgetProgressBar(reading.progress, modifier = GlanceModifier.fillMaxWidth(), accent = accent)
                }
            }
        }
    }
}
