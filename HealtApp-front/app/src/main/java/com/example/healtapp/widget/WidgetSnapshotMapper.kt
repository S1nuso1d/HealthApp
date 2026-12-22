package com.example.healtapp.widget

import com.example.healtapp.data.network.dto.hydration.HydrationSummaryDto
import com.example.healtapp.data.preferences.WidgetSnapshot

internal fun WidgetSnapshot.withObservedSteps(value: Int?): WidgetSnapshot =
    copy(stepsToday = value?.takeIf { it >= 0 } ?: 0, stepsObserved = value != null && value >= 0)

internal fun WidgetSnapshot.withObservedWater(value: Int?): WidgetSnapshot =
    copy(waterMl = value?.takeIf { it >= 0 } ?: 0, waterObserved = value != null && value >= 0)

// The legacy /today response carries no date outside its rows. An empty response cannot establish
// a local-day total, because the server may already be on an adjacent calendar day.
internal fun HydrationSummaryDto.observedWaterFor(ownerId: Int, date: String): Int? =
    total_ml.takeIf { total -> total >= 0 && records.isNotEmpty() &&
        records.all { it.user_id == ownerId && it.record_time.take(10) == date }
    }

internal fun WidgetSnapshot.withObservedSleep(value: Float?): WidgetSnapshot =
    copy(sleepHours = value?.takeIf { it.isFinite() && it > 0 } ?: 0f,
         sleepObserved = value != null && value.isFinite() && value > 0)

internal fun WidgetSnapshot.withObservedCalories(values: List<Float?>): WidgetSnapshot {
    val total = values.takeIf { entries ->
        entries.isNotEmpty() && entries.all { it != null && it.isFinite() && it >= 0 }
    }?.sumOf { it!!.toDouble() }?.takeIf { it <= Int.MAX_VALUE }?.toInt()
    return copy(caloriesToday = total ?: 0, caloriesObserved = total != null)
}
