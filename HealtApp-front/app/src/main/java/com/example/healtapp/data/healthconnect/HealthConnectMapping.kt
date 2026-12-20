package com.example.healtapp.data.healthconnect

import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.Record
import com.example.healtapp.data.network.dto.activity.ActivityCreateRequestDto
import com.example.healtapp.data.network.dto.dataimport.HealthSampleCreateDto
import com.example.healtapp.data.network.dto.dataimport.ImportChangeDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.sleep.CreateSleepRequestDto
import com.google.gson.Gson
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlin.reflect.KClass

internal object HealthConnectMapping {
    private val gson = Gson()

    // Stable wire names must survive release minification.
    val types: Map<KClass<out Record>, String> = mapOf(
        SleepSessionRecord::class to "SleepSessionRecord",
        StepsRecord::class to "StepsDaily",
        ExerciseSessionRecord::class to "ExerciseSessionRecord",
        HeartRateRecord::class to "HeartRateRecord",
        RestingHeartRateRecord::class to "RestingHeartRateRecord",
        HeartRateVariabilityRmssdRecord::class to "HeartRateVariabilityRmssdRecord",
        BodyTemperatureRecord::class to "BodyTemperatureRecord",
        HydrationRecord::class to "HydrationRecord",
        BloodPressureRecord::class to "BloodPressureRecord",
        OxygenSaturationRecord::class to "OxygenSaturationRecord",
        BloodGlucoseRecord::class to "BloodGlucoseRecord",
        WeightRecord::class to "WeightRecord",
        HeightRecord::class to "HeightRecord",
        BodyFatRecord::class to "BodyFatRecord",
        BasalMetabolicRateRecord::class to "BasalMetabolicRateRecord",
        Vo2MaxRecord::class to "Vo2MaxRecord",
        PowerRecord::class to "PowerRecord",
        SpeedRecord::class to "SpeedRecord",
        DistanceRecord::class to "DistanceRecord",
        ActiveCaloriesBurnedRecord::class to "ActiveCaloriesBurnedRecord",
        TotalCaloriesBurnedRecord::class to "TotalCaloriesBurnedRecord",
        NutritionRecord::class to "NutritionRecord",
    )

    private fun entity(name: String) = when (name) {
        "SleepSessionRecord" -> "sleeps"
        "StepsDaily", "ExerciseSessionRecord" -> "activities"
        "NutritionRecord" -> "meals"
        else -> "health_samples"
    }

    fun delete(name: String, id: String, observed: Instant) =
        ImportChangeDto("delete", name, id, observed.toString(), entity(name))

    fun steps(day: LocalDate, count: Long, observed: Instant): ImportChangeDto {
        require(count in 1..Int.MAX_VALUE.toLong())
        val data = ActivityCreateRequestDto(
            activity_type = "walk", start_time = day.atStartOfDay().toString() + ":00",
            end_time = day.atTime(23, 59, 59).toString(), duration_minutes = 1,
            steps = count.toInt(), source = "health_connect",
        )
        return ImportChangeDto("upsert", "StepsDaily", day.toString(), observed.toString(),
            "activities", data = gson.toJsonTree(data).asJsonObject)
    }

    fun upsert(r: Record, ownPackage: String): ImportChangeDto? {
        val metadata = r.metadata
        if (metadata.dataOrigin.packageName == ownPackage) return null
        require(metadata.id.isNotBlank())
        val name = types.getValue(r::class)
        val data = payload(r) ?: return null
        return ImportChangeDto(
            "upsert", name, metadata.id, metadata.lastModifiedTime.toString(), entity(name),
            metadata.dataOrigin.packageName.takeIf { it.isNotBlank() }, gson.toJsonTree(data).asJsonObject,
        )
    }

    private fun sample(metric: String, value: Double, time: Instant, end: Instant? = null, second: Double? = null) =
        value.takeIf { it.isFinite() }?.let {
            HealthSampleCreateDto(recorded_at = time.toString(), period_end = end?.toString(),
                metric = metric, value1 = it, value2 = second, source = "health_connect")
        }

    private fun payload(r: Record): Any? = when (r) {
        is HeartRateRecord -> sample("heart_rate_bpm",
            r.samples.map { it.beatsPerMinute.toDouble() }.average(), r.startTime, r.endTime)
        is RestingHeartRateRecord -> sample("resting_heart_rate_bpm",
            r.beatsPerMinute.toDouble(), r.time)
        is HeartRateVariabilityRmssdRecord -> sample("heart_rate_variability_ms",
            r.heartRateVariabilityMillis, r.time)
        is BodyTemperatureRecord -> sample("body_temperature_celsius",
            r.temperature.inCelsius, r.time)
        is HydrationRecord -> sample("hydration_liters",
            r.volume.inLiters, r.startTime, r.endTime)
        is BloodPressureRecord -> sample("blood_pressure_mmhg",
            r.systolic.inMillimetersOfMercury, r.time, second = r.diastolic.inMillimetersOfMercury)
        is OxygenSaturationRecord -> sample("spo2_percent",
            r.percentage.value, r.time)
        is BloodGlucoseRecord -> sample("blood_glucose_mmol_l",
            r.level.inMillimolesPerLiter, r.time)
        is WeightRecord -> sample("weight_kg",
            r.weight.inKilograms, r.time)
        is HeightRecord -> sample("height_cm",
            r.height.inMeters * 100.0, r.time)
        is BodyFatRecord -> sample("body_fat_percent",
            r.percentage.value, r.time)
        is BasalMetabolicRateRecord -> sample("bmr_kcal",
            r.basalMetabolicRate.inKilocaloriesPerDay, r.time)
        is Vo2MaxRecord -> sample("vo2_max",
            r.vo2MillilitersPerMinuteKilogram, r.time)
        is PowerRecord -> sample("power_w",
            r.samples.map { it.power.inWatts }.average(), r.startTime, r.endTime)
        is SpeedRecord -> sample("speed_m_s",
            r.samples.map { it.speed.inMetersPerSecond }.average(), r.startTime, r.endTime)
        is DistanceRecord -> sample("distance_m",
            r.distance.inMeters, r.startTime, r.endTime)
        is ActiveCaloriesBurnedRecord -> sample("active_calories_kcal",
            r.energy.inKilocalories, r.startTime, r.endTime)
        is TotalCaloriesBurnedRecord -> sample("total_calories_kcal",
            r.energy.inKilocalories, r.startTime, r.endTime)
        is SleepSessionRecord -> CreateSleepRequestDto(
            sleep_start = r.startTime.toString(), sleep_end = r.endTime.toString(), source = "health_connect",
        )
        is NutritionRecord -> MealCreateRequestDto(
            meal_type = "snack", name = r.name?.takeIf { it.isNotBlank() } ?: "Питание Health Connect",
            calories = r.energy?.inKilocalories?.toFloat(), protein_g = r.protein?.inGrams?.toFloat(),
            fat_g = r.totalFat?.inGrams?.toFloat(), carbs_g = r.totalCarbohydrate?.inGrams?.toFloat(),
            meal_time = r.startTime.toString(), source = "health_connect",
        )
        // Distance and energy have their own identities. Assigning every overlapping
        // series to every workout would multiply totals and retain stale values.
        is ExerciseSessionRecord -> ActivityCreateRequestDto(
            activity_type = exerciseSlug(r.exerciseType), start_time = r.startTime.toString(),
            end_time = r.endTime.toString(), source = "health_connect",
            duration_minutes = Duration.between(r.startTime, r.endTime).toMinutes().coerceAtLeast(1).toInt(),
        )
        else -> error("Unsupported Health Connect record")
    }

    private fun exerciseSlug(type: Int): String = when (type) {
        ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "walk"
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL,
        -> "run"
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
        ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY,
        -> "cycling"
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
        ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
        -> "swim"
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
        ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
        -> "gym"
        ExerciseSessionRecord.EXERCISE_TYPE_YOGA,
        ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING,
        -> "yoga"
        ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT -> "workout"
        else -> "workout"
    }
}
