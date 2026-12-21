package com.example.healtapp.features.dashboard.presentation

import com.example.healtapp.data.network.dto.activity.ActivityCreateRequestDto
import com.example.healtapp.data.network.dto.activity.ActivityDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.meal.MealDto
import com.example.healtapp.data.network.dto.sleep.CreateSleepRequestDto
import com.example.healtapp.data.network.dto.sleep.SleepDto
import com.example.healtapp.features.activity.presentation.activityTitleFromApi
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneOffset

internal enum class Diary { SLEEP, WATER, ACTIVITY, MEAL }

internal data class CalendarRecord(
    val kind: Diary,
    val id: Int,
    val title: String,
    val fields: Map<String, String>,
    val editable: Boolean,
)

internal data class CalendarRecords(
    val date: LocalDate? = null,
    val rows: List<CalendarRecord> = emptyList(),
    val saving: Boolean = false,
    val message: String? = null,
)

// Match dashboard._utc_date for offset timestamps and keep naive diary times intact.
internal fun String.calendarDate(): String = runCatching {
    OffsetDateTime.parse(this).withOffsetSameInstant(ZoneOffset.UTC).toLocalDate().toString()
}.getOrElse { take(10) }

internal fun SleepDto.calendarRow() = CalendarRecord(
    Diary.SLEEP, id, "Сон · ${sleep_start.take(16).takeLast(5)} – ${sleep_end.take(16).takeLast(5)}",
    linkedMapOf("Засыпание" to sleep_start.drop(11).take(5), "Пробуждение" to sleep_end.drop(11).take(5),
        "Качество из 100" to quality_score?.toString().orEmpty(), "Заметка" to notes.orEmpty()),
    source == "manual" && !notes.orEmpty().contains("Health Connect", true),
)

internal fun SleepDto.edited(values: List<String>): CreateSleepRequestDto {
    val format = java.time.format.DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(java.time.format.ResolverStyle.STRICT)
    val start = LocalTime.parse(values[0].trim(), format)
    val end = LocalTime.parse(values[1].trim(), format)
    require(start != end)
    val wake = LocalDate.parse(sleep_end.take(10))
    val bed = if (start > end) wake.minusDays(1) else wake
    val quality = values[2].takeIf { it.isNotBlank() }?.toInt()
    require(quality == null || quality in 0..100)
    val unchanged = values[0] == sleep_start.drop(11).take(5) && values[1] == sleep_end.drop(11).take(5)
    return CreateSleepRequestDto(
        sleep_start = if (unchanged) sleep_start else "${bed}T${start}:00${sleep_start.offsetSuffix()}",
        sleep_end = if (unchanged) sleep_end else "${wake}T${end}:00${sleep_end.offsetSuffix()}",
        quality_score = quality, notes = values[3].ifBlank { null },
        deep_sleep_minutes = deep_sleep_minutes,
        rem_sleep_minutes = rem_sleep_minutes,
        awakenings_count = awakenings_count,
        sleep_latency_minutes = sleep_latency_minutes,
        awake_time_minutes = awake_time_minutes,
        time_in_bed_minutes = time_in_bed_minutes,
        day_type = day_type,
    )
}

private fun String.offsetSuffix() = runCatching { OffsetDateTime.parse(this).offset.id }.getOrDefault("")

internal fun ActivityDto.calendarRow() = CalendarRecord(
    Diary.ACTIVITY, id, "${activityTitleFromApi(activity_type)} · ${start_time.drop(11).take(5)} · $duration_minutes мин",
    linkedMapOf("Шаги" to steps?.toString().orEmpty(), "Заметка" to notes.orEmpty()),
    source == "manual" && !notes.orEmpty().contains("Health Connect", true),
)

internal fun ActivityDto.edited(values: List<String>) = ActivityCreateRequestDto(
    activity_type = activity_type, start_time = start_time, end_time = end_time,
    duration_minutes = duration_minutes, steps = values[0].takeIf { it.isNotBlank() }?.toInt()?.also { require(it >= 0) },
    distance_km = distance_km, calories_burned = calories_burned, avg_heart_rate = avg_heart_rate,
    avg_power_w = avg_power_w, avg_speed_m_s = avg_speed_m_s, intensity = intensity,
    activity_category = activity_category, perceived_exertion = perceived_exertion,
    minutes_before_sleep = minutes_before_sleep, is_evening_activity = is_evening_activity,
    notes = values[1].ifBlank { null }, source = source,
)

internal fun MealDto.calendarRow() = CalendarRecord(
    Diary.MEAL, id, "${meal_time.drop(11).take(5)} · $name",
    linkedMapOf("Название" to name, "Ккал" to calories?.toString().orEmpty(), "Заметка" to notes.orEmpty()),
    source == "manual",
)

internal fun MealDto.edited(values: List<String>) = MealCreateRequestDto(
    meal_type = meal_type, name = values[0].trim().also { require(it.isNotBlank()) },
    calories = values[1].takeIf { it.isNotBlank() }?.replace(',', '.')?.toFloat()?.also { require(it.isFinite() && it >= 0) },
    protein_g = protein_g, fat_g = fat_g, carbs_g = carbs_g, fiber_g = fiber_g, sugar_g = sugar_g,
    caffeine_mg = caffeine_mg, water_ml = water_ml, portion_g = portion_g, glycemic_load = glycemic_load,
    meal_category = meal_category, minutes_before_sleep = minutes_before_sleep, is_late_meal = is_late_meal,
    meal_time = meal_time, notes = values[2].ifBlank { null }, source = source,
)
