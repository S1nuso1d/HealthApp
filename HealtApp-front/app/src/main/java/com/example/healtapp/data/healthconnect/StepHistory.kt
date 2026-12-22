package com.example.healtapp.data.healthconnect

import java.time.LocalDate
import java.time.LocalDateTime

internal fun stepHistoryRange(
    firstDay: LocalDate,
    lastDay: LocalDate,
    now: LocalDateTime,
): Pair<LocalDateTime, LocalDateTime> =
    firstDay.atStartOfDay() to minOf(lastDay.plusDays(1).atStartOfDay(), now)

internal fun normalizeDailySteps(total: Long?): Int? =
    total?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt()

internal fun resolveObservedSteps(observed: Int?, fallback: Int): Int = observed ?: fallback

internal fun com.example.healtapp.data.network.dto.dataimport.ImportBatchRequestDto.hasImportableRecords(): Boolean =
    hydration.isNotEmpty() || meals.isNotEmpty() || sleeps.isNotEmpty() ||
        activities.isNotEmpty() || health_samples.isNotEmpty()
