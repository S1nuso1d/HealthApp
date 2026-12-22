package com.example.healtapp.features.activity.presentation

import com.example.healtapp.core.common.LocaleRu
import com.example.healtapp.data.network.dto.activity.ActivityDto
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class DaySteps(
    val dateKey: String,
    val label: String,
    val steps: Int,
    val recorded: Boolean = steps > 0,
)

object ActivityStepsHelper {

    private val dayLabelFormatter = DateTimeFormatter.ofPattern("EE", LocaleRu)
    private val zone: ZoneId get() = ZoneId.systemDefault()

    /** Локальная календарная дата записи (не UTC-префикс строки). */
    fun activityDateKey(raw: String): String {
        val trimmed = raw.trim()
        return runCatching {
            OffsetDateTime.parse(trimmed.replace("Z", "+00:00"))
                .atZoneSameInstant(zone)
                .toLocalDate()
                .toString()
        }.getOrElse {
            runCatching {
                LocalDateTime.parse(trimmed.take(19)).toLocalDate().toString()
            }.getOrElse {
                trimmed.take(10)
            }
        }
    }

    /**
     * Шаги за день из сохранённых записей: для «ходьбы» берём максимум (не сумму —
     * иначе дубли после каждого импорта Health Connect раздувают число).
     */
    fun sumStepsForDate(activities: List<ActivityDto>, dateKey: String): Int {
        val dayActivities = activities.filter { activityDateKey(it.start_time) == dateKey }
        val walkSteps = dayActivities
            .filter { isWalkLikeApi(it.activity_type) }
            .maxOfOrNull { it.steps ?: 0 }
        if (walkSteps != null && walkSteps > 0) return walkSteps
        return dayActivities.maxOfOrNull { it.steps ?: 0 } ?: 0
    }

    internal fun chartDays(legacy: Map<String, DaySteps>, resolvedDays: List<DaySteps>): Map<String, DaySteps> =
        (legacy + resolvedDays.associateBy { it.dateKey }).filterValues { it.recorded || it.steps > 0 }

    fun stepsToday(activities: List<ActivityDto>): Int =
        sumStepsForDate(activities, LocalDate.now().toString())

    fun weeklySteps(activities: List<ActivityDto>, days: Int = 7): List<DaySteps> {
        val today = LocalDate.now()
        val recordedDates = activities.filter { it.steps != null }.map { activityDateKey(it.start_time) }.toSet()
        return (days - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val key = date.toString()
            val label = if (offset == 0) {
                "Сегодня"
            } else {
                date.format(dayLabelFormatter).replaceFirstChar { it.uppercase() }
            }
            DaySteps(
                dateKey = key,
                label = label,
                steps = sumStepsForDate(activities, key),
                recorded = key in recordedDates,
            )
        }
    }

    // HealthConnectReader uses this interval for the daily step snapshot.
    fun isDailySteps(row: ActivityDto): Boolean =
        isWalkLikeApi(row.activity_type) && isHealthConnectSource(row) &&
            row.start_time.drop(11).startsWith("00:01") && row.end_time.drop(11).startsWith("23:59") &&
            row.start_time.take(10) == row.end_time.take(10) && row.steps != null

    fun trainingHistory(activities: List<ActivityDto>): List<ActivityDto> =
        activities.filter { !isWalkLikeApi(it.activity_type) }

    /** Все сессии из Health Connect (включая бег, силовую и т.д.), кроме агрегата «ходьба за день». */
    fun syncedFromHealthConnect(activities: List<ActivityDto>): List<ActivityDto> =
        activities
            .filter { isHealthConnectSource(it) }
            .filter { act ->
                val stepsOnlyWalk = isWalkLikeApi(act.activity_type) &&
                    (act.steps ?: 0) > 0 &&
                    (act.calories_burned ?: 0f) <= 0f &&
                    act.duration_minutes >= 60
                !stepsOnlyWalk
            }
            .sortedByDescending { it.start_time }

    fun isHealthConnectSource(activity: ActivityDto): Boolean {
        val src = activity.source.trim()
        if (src.equals("health_connect", ignoreCase = true)) return true
        if (src.contains("health", ignoreCase = true) && src.contains("connect", ignoreCase = true)) {
            return true
        }
        return activity.notes.orEmpty().contains("Health Connect", ignoreCase = true)
    }

    fun findTodayWalkRecord(activities: List<ActivityDto>): ActivityDto? {
        val today = LocalDate.now().toString()
        return activities
            .filter { isWalkLikeApi(it.activity_type) && activityDateKey(it.start_time) == today }
            .maxByOrNull { it.steps ?: 0 }
    }

    fun parseStartTime(raw: String): LocalDateTime {
        return try {
            OffsetDateTime.parse(raw).toLocalDateTime()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(raw.take(19))
            } catch (_: Exception) {
                LocalDateTime.now()
            }
        }
    }
}
