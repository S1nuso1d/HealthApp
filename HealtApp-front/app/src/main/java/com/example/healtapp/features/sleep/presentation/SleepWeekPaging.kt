package com.example.healtapp.features.sleep.presentation

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Keep the last 30 days navigable even before the first recorded night. */
internal fun sleepHistoryStart(today: LocalDate, earliestRecorded: LocalDate?, earliestSelected: LocalDate?): LocalDate =
    minOf(today.minusDays(29), earliestRecorded ?: today, earliestSelected ?: today)

internal fun sleepWeekPage(today: LocalDate, day: LocalDate): Int =
    (ChronoUnit.DAYS.between(day, today).coerceAtLeast(0L) / 7).toInt()

internal fun sleepWeekPageCount(today: LocalDate, earliest: LocalDate): Int =
    sleepWeekPage(today, earliest) + 1
