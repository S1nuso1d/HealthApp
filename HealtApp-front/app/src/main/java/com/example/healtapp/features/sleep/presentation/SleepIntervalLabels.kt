package com.example.healtapp.features.sleep.presentation

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal data class SleepIntervalLabels(val start: String, val wake: String)

internal fun sleepIntervalLabels(
    startTime: String,
    wakeTime: String,
    startDay: String,
    wakeDay: String,
): SleepIntervalLabels {
    val onset = runCatching { LocalDate.parse(startDay) }.getOrNull()
    val end = runCatching { LocalDate.parse(wakeDay) }.getOrNull()
    if (onset == null || end == null || !end.isAfter(onset)) return SleepIntervalLabels(startTime, wakeTime)
    val formatter = DateTimeFormatter.ofPattern(if (onset.year == end.year) "dd.MM" else "dd.MM.uuuu")
    return SleepIntervalLabels(
        "${onset.format(formatter)} · $startTime",
        "${end.format(formatter)} · $wakeTime",
    )
}

internal fun SleepRecordUi.intervalLabels(): SleepIntervalLabels = sleepIntervalLabels(
    startTime, endTime, SleepHelper.bedtimeDateKey(sleepStartIso), SleepHelper.wakeDateKey(sleepEndIso),
)

internal fun sleepDurationLabel(minutes: Int): String = when {
    minutes <= 0 -> "—"
    minutes < 60 -> "${minutes} мин"
    minutes % 60 == 0 -> "${minutes / 60} ч"
    else -> "${minutes / 60} ч ${minutes % 60} мин"
}

internal fun SleepRecordUi.durationLabel(): String =
    sleepDurationLabel((SleepHelper.effectiveDurationHours(this) * 60f).roundToInt())

internal fun SleepRecordUi.qualityLabel(): String? =
    if (hasQuality) "$qualityScore%" else null
