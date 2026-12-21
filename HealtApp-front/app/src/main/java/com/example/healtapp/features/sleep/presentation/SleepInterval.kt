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
