package com.example.healtapp.features.sleep.presentation

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val clockFormat = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

internal fun parseSleepTime(value: String): LocalTime? =
    runCatching { LocalTime.parse(value.trim(), clockFormat) }.getOrNull()

internal fun sleepInterval(day: String, start: String, end: String): Pair<String, String>? {
    val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return null
    val bed = parseSleepTime(start) ?: return null
    val wake = parseSleepTime(end) ?: return null
    if (bed == wake) return null
    val from = date.atTime(bed)
    val until = (if (wake < bed) date.plusDays(1) else date).atTime(wake)
    if (until > LocalDateTime.now()) return null
    val iso = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    return from.format(iso) to until.format(iso)
}

/** Calendar selection represents the wake day; persistence still uses the onset day. */
internal fun sleepWakeDate(day: String, start: String, end: String): String {
    val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return day
    val bed = parseSleepTime(start) ?: return day
    val wake = parseSleepTime(end) ?: return day
    return (if (wake < bed) date.plusDays(1) else date).toString()
}

internal data class SleepDraft(val day: String, val start: String, val end: String)

internal fun sleepDraftForWakeDay(
    day: LocalDate,
    start: String = "23:30",
    end: String = "07:30",
    now: LocalDateTime = LocalDateTime.now(),
): SleepDraft {
    val limit = now.toLocalTime().withSecond(0).withNano(0)
    var bed = parseSleepTime(start) ?: LocalTime.of(23, 30)
    var wake = parseSleepTime(end) ?: LocalTime.of(7, 30)
    if (day == now.toLocalDate() && wake > limit) wake = limit
    if (bed == wake) bed = wake.minusMinutes(1)
    val onset = if (wake < bed) day.minusDays(1) else day
    return SleepDraft(onset.toString(), bed.format(clockFormat), wake.format(clockFormat))
}
