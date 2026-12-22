package com.example.healtapp.features.nutrition.presentation

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun nutritionRecordDate(value: String, zone: ZoneId = ZoneId.systemDefault()): LocalDate? =
    runCatching { OffsetDateTime.parse(value).atZoneSameInstant(zone).toLocalDate() }.getOrNull()
        ?: runCatching { LocalDate.parse(value.take(10)) }.getOrNull()

internal fun nutritionRecordTime(value: String, zone: ZoneId = ZoneId.systemDefault()): LocalTime? =
    runCatching { OffsetDateTime.parse(value).atZoneSameInstant(zone).toLocalTime() }.getOrNull()
        ?: runCatching { LocalDateTime.parse(value).toLocalTime() }.getOrNull()

internal fun nutritionWriteTime(
    date: LocalDate,
    now: LocalDateTime = LocalDateTime.now(),
    priorDayTime: LocalTime = now.toLocalTime(),
): String? {
    if (date.isAfter(now.toLocalDate())) return null
    val time = if (date == now.toLocalDate()) now.toLocalTime() else priorDayTime
    return date.atTime(time).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
}

internal fun nutritionMealSlotTime(slot: String): LocalTime = when (slot.lowercase()) {
    "breakfast" -> LocalTime.of(8, 0)
    "lunch" -> LocalTime.of(13, 0)
    "dinner" -> LocalTime.of(19, 0)
    else -> LocalTime.of(16, 0)
}

internal fun nutritionMetricTotal(values: List<Float?>): Float? {
    if (values.isEmpty() || values.any { it == null }) return null
    return values.filterNotNull().sumOf { it.toDouble() }.toFloat()
}

// The existing history endpoints use a newest-first default page of 1,000.
internal fun nutritionHistoryMayBeIncomplete(
    date: LocalDate,
    timestamps: List<String>,
    limit: Int = 1000,
): Boolean {
    if (timestamps.size < limit) return false
    val oldest = timestamps.mapNotNull { nutritionRecordDate(it) }.minOrNull() ?: return true
    return !date.isAfter(oldest)
}

internal fun nutritionSummaryMetric(values: List<Float?>, completeHistory: Boolean): Float? =
    if (completeHistory) nutritionMetricTotal(values) else null

internal fun nutritionSummaryWaterMl(amounts: List<Int>?, completeHistory: Boolean): Long? =
    if (completeHistory) amounts?.sumOf { it.toLong() } else null
