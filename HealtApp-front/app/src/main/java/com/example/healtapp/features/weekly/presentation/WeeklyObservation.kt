package com.example.healtapp.features.weekly.presentation

import com.example.healtapp.data.network.dto.wellness.AnalyticsCoverageDto
import com.example.healtapp.data.network.dto.wellness.AnalyticsResponseDto
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

enum class DiaryMetric(val wireName: String, val label: String, val unit: String, val decimals: Int = 0) {
    Sleep("sleep_hours", "Сон", "ч", 1),
    Water("water_ml", "Вода", "мл"),
    Activity("activity_minutes", "Тренировки", "мин"),
    Steps("steps", "Шаги", "шаг."),
    Calories("calories", "Записано с едой", "ккал"),
}

data class ObservedMetric(
    val metric: DiaryMetric,
    val currentAverage: Double?,
    val currentDays: Int? = null,
    val previousAverage: Double? = null,
    val previousDays: Int? = null,
    val delta: Double? = null,
)

data class WeeklyObservationUi(
    val currentWindow: String?,
    val previousWindow: String? = null,
    val periodDays: Int? = null,
    val minimumDays: Int? = null,
    val metrics: List<ObservedMetric>,
) {
    val hasCoverage: Boolean get() = previousWindow != null && periodDays != null && minimumDays != null
}

private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("ru-RU"))

private fun date(value: String?): LocalDate? = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
private fun datesLabel(start: LocalDate?, end: LocalDate?): String? =
    if (start == null || end == null || end < start) null else "${start.format(dateFormat)} — ${end.format(dateFormat)}"

internal fun AnalyticsResponseDto.toWeeklyObservation(): WeeklyObservationUi =
    trends?.coverage?.toWeeklyObservation() ?: WeeklyObservationUi(
        currentWindow = datesLabel(date(meta.startDate), date(meta.endDate)),
        metrics = listOf(
            ObservedMetric(DiaryMetric.Sleep, trends?.avgSleepHours?.toDouble()?.validAverage()),
            ObservedMetric(DiaryMetric.Water, trends?.avgWaterMl?.toDouble()?.validAverage()),
            ObservedMetric(DiaryMetric.Steps, trends?.avgSteps?.toDouble()?.validAverage()),
            ObservedMetric(DiaryMetric.Calories, trends?.avgCalories?.toDouble()?.validAverage()),
        ),
    )

internal fun AnalyticsCoverageDto.toWeeklyObservation(): WeeklyObservationUi? {
    val days = periodDays?.takeIf { it > 0 } ?: return null
    val minimum = minRecordedDays?.takeIf { it in 1..days } ?: return null
    val currentStart = date(currentStartDate) ?: return null
    val currentEnd = date(currentEndDate) ?: return null
    val previousStart = date(previousStartDate) ?: return null
    val previousEnd = date(previousEndDate) ?: return null
    if (ChronoUnit.DAYS.between(currentStart, currentEnd) + 1 != days.toLong() ||
        ChronoUnit.DAYS.between(previousStart, previousEnd) + 1 != days.toLong() ||
        ChronoUnit.DAYS.between(previousEnd, currentStart) != 1L
    ) return null
    val byKey = metrics.orEmpty().associateBy { it.metric }
    return WeeklyObservationUi(
        currentWindow = datesLabel(currentStart, currentEnd),
        previousWindow = datesLabel(previousStart, previousEnd),
        periodDays = days,
        minimumDays = minimum,
        metrics = DiaryMetric.entries.map { key ->
            val item = byKey[key.wireName]
            val currentDays = item?.currentRecordedDays?.takeIf { it in 0..days }
            val previousDays = item?.previousRecordedDays?.takeIf { it in 0..days }
            val current = item?.currentAverage?.validAverage()?.takeIf { currentDays != null && currentDays > 0 }
            val previous = item?.previousAverage?.validAverage()?.takeIf { previousDays != null && previousDays > 0 }
            val canCompare = current != null && previous != null &&
                currentDays != null && previousDays != null && currentDays >= minimum && previousDays >= minimum
            ObservedMetric(
                metric = key,
                currentAverage = current,
                currentDays = currentDays,
                previousAverage = previous,
                previousDays = previousDays,
                delta = item?.delta?.takeIf { canCompare && it.isFinite() },
            )
        },
    )
}

private fun Double.validAverage(): Double? = takeIf { it.isFinite() && it >= 0.0 }

internal fun metricValueLabel(value: Double?, metric: DiaryMetric): String =
    value?.validAverage()?.let {
        val formatted = formatMetric(it, metric)
        val shown = if (it > 0.0 && formatted == "0") "<${metricDisplayUnit(metric)}" else formatted
        "$shown ${metric.unit}"
    } ?: "—"

internal fun metricDeltaLabel(delta: Double?, metric: DiaryMetric): String {
    if (delta == null || !delta.isFinite()) return "Недостаточно данных для сравнения"
    val rounded = formatMetric(abs(delta), metric)
    if (delta == 0.0) return "Без изменения ($rounded ${metric.unit})"
    val sign = if (delta > 0) "+" else "−"
    val change = if (rounded == "0") "<${metricDisplayUnit(metric)}" else rounded
    return "$sign$change ${metric.unit}"
}

internal fun coverageLabel(recorded: Int?, periodDays: Int?): String =
    if (recorded == null || periodDays == null) "Число дней с записями неизвестно"
    else "$recorded из $periodDays дн. с записями"

private fun metricDisplayUnit(metric: DiaryMetric): String = if (metric.decimals == 1) "0,1" else "1"

private fun formatMetric(value: Double, metric: DiaryMetric): String =
    NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU")).apply {
        maximumFractionDigits = metric.decimals
    }.format(if (value == 0.0) 0.0 else value)
