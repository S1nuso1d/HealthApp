package com.example.healtapp.data.healthconnect

import androidx.health.connect.client.records.*
import androidx.health.connect.client.records.Record
import com.example.healtapp.data.network.dto.activity.ActivityCreateRequestDto
import com.example.healtapp.data.network.dto.dataimport.HealthSampleCreateDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordChangeDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.sleep.CreateSleepRequestDto
import com.google.gson.Gson
import java.time.Duration
import java.time.Instant
import kotlin.reflect.KClass

internal object HealthConnectMapping {
    private val gson = Gson()

    // Stable wire names must survive release minification.
    val types: Map<KClass<out Record>, String> = mapOf(
        SleepSessionRecord::class to "SleepSessionRecord",
        ExerciseSessionRecord::class to "ExerciseSessionRecord",
        HeartRateRecord::class to "HeartRateRecord",
        RestingHeartRateRecord::class to "RestingHeartRateRecord",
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
        "ExerciseSessionRecord" -> "activities"
        "NutritionRecord" -> "meals"
        else -> "health_samples"
    }

    fun upsert(r: Record, ownPackage: String): HealthConnectRecordChangeDto? {
        val metadata = r.metadata
        if (metadata.dataOrigin.packageName == ownPackage) return null

        val name = types.getValue(r::class)
        val data = payload(r) ?: return null
        return healthConnectUpsert(metadata.dataOrigin.packageName, metadata.id,
            metadata.lastModifiedTime, name, entity(name), gson.toJsonTree(data).asJsonObject)
    }
    private fun sample(metric: String, value: Double, time: Instant, end: Instant? = null, second: Double? = null, label: String? = null) =
        value.takeIf { it.isFinite() }?.let {
            HealthSampleCreateDto(recorded_at = time.toString(), period_end = end?.toString(),
                metric = metric, value1 = it, value2 = second, text_value = label, source = "health_connect")
        }

    private fun payload(r: Record): Any? = when (r) {
        is HeartRateRecord -> sample("heart_rate_bpm",
            r.samples.map { it.beatsPerMinute.toDouble() }.average(), r.startTime, r.endTime, label = "Среднее за интервал Health Connect")
        is RestingHeartRateRecord -> sample("resting_heart_rate_bpm", r.beatsPerMinute.toDouble(), r.time)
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
            deep_sleep_minutes = stageMinutes(r, SleepSessionRecord.STAGE_TYPE_DEEP),
            rem_sleep_minutes = stageMinutes(r, SleepSessionRecord.STAGE_TYPE_REM),
            awake_time_minutes = stageMinutes(r, SleepSessionRecord.STAGE_TYPE_AWAKE,
                SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED, SleepSessionRecord.STAGE_TYPE_OUT_OF_BED),
        )
        is NutritionRecord -> {
            val mealType = when (r.mealType) {
                MealType.MEAL_TYPE_BREAKFAST -> "breakfast"
                MealType.MEAL_TYPE_LUNCH -> "lunch"
                MealType.MEAL_TYPE_DINNER -> "dinner"
                MealType.MEAL_TYPE_SNACK -> "snack"
                else -> "unknown"
            }
            MealCreateRequestDto(
                meal_type = mealType, name = r.name?.takeIf { it.isNotBlank() } ?: "Запись питания Health Connect",
                calories = r.energy?.inKilocalories?.toFloat(), protein_g = r.protein?.inGrams?.toFloat(),
                fat_g = r.totalFat?.inGrams?.toFloat(), carbs_g = r.totalCarbohydrate?.inGrams?.toFloat(),
                meal_time = r.startTime.toString(), source = "health_connect",
            )
        }
        // Distance and energy have their own identities. Assigning every overlapping
        // series to every workout would multiply totals and retain stale values.
        is ExerciseSessionRecord -> ActivityCreateRequestDto(
            activity_type = exerciseSlug(r.exerciseType), start_time = r.startTime.toString(),
            end_time = r.endTime.toString(), source = "health_connect",
            duration_minutes = Duration.between(r.startTime, r.endTime).toMinutes().coerceAtLeast(1).toInt(),
        )
        else -> error("Unsupported Health Connect record")
    }

    private fun stageMinutes(record: SleepSessionRecord, vararg stages: Int): Int? =
        record.stages.filter { it.stage in stages }.takeIf { it.isNotEmpty() }
            ?.sumOf { Duration.between(it.startTime, it.endTime).seconds }?.div(60)?.toInt()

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

private val hcPackagePattern = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)*$")

internal fun healthConnectUpsert(
    sourceApplication: String,
    id: String,
    modified: Instant,
    type: String,
    entity: String,
    data: com.google.gson.JsonObject,
): HealthConnectRecordChangeDto? {
    if (sourceApplication.length > 255 || !hcPackagePattern.matches(sourceApplication) ||
        id.isBlank() || id.length > 512 || id.any(Char::isWhitespace)
    ) return null
    return HealthConnectRecordChangeDto(id, modified.toString(), type, entity, sourceApplication, data)
}
