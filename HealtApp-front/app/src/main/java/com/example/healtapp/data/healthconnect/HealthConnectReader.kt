package com.example.healtapp.data.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordChangeDto
import com.example.healtapp.data.network.dto.dataimport.HealthConnectRecordsSnapshot
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlin.reflect.KClass

@Singleton
class HealthConnectReader @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    companion object {
        /** Минимум для импорта сна и шагов. */
        fun coreReadPermissions(): Set<String> = setOf(
            HealthPermission.getReadPermission(SleepSessionRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class),
        )

        /** Все типы, которые мы пытаемся прочитать при полной выдаче прав. */
        fun extendedReadPermissions(): Set<String> = buildSet {
            add(HealthPermission.getReadPermission(ExerciseSessionRecord::class))
            add(HealthPermission.getReadPermission(HeartRateRecord::class))
            add(HealthPermission.getReadPermission(RestingHeartRateRecord::class))
            add(HealthPermission.getReadPermission(BloodPressureRecord::class))
            add(HealthPermission.getReadPermission(OxygenSaturationRecord::class))
            add(HealthPermission.getReadPermission(BloodGlucoseRecord::class))
            add(HealthPermission.getReadPermission(WeightRecord::class))
            add(HealthPermission.getReadPermission(HeightRecord::class))
            add(HealthPermission.getReadPermission(BodyFatRecord::class))
            add(HealthPermission.getReadPermission(BasalMetabolicRateRecord::class))
            add(HealthPermission.getReadPermission(Vo2MaxRecord::class))
            add(HealthPermission.getReadPermission(PowerRecord::class))
            add(HealthPermission.getReadPermission(SpeedRecord::class))
            add(HealthPermission.getReadPermission(DistanceRecord::class))
            add(HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class))
            add(HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class))
            add(HealthPermission.getReadPermission(NutritionRecord::class))
        }

        fun importReadPermissions(): Set<String> = coreReadPermissions() + extendedReadPermissions()

        fun requiredReadPermissions(): Set<String> = importReadPermissions()

        internal fun stepsReadPermission(): String = HealthPermission.getReadPermission(StepsRecord::class)
    }

    suspend fun areReadPermissionsGranted(): Boolean {
        val client = getClient() ?: return false
        val granted = client.permissionController.getGrantedPermissions()
        return importReadPermissions().any { it in granted }
    }

    suspend fun canReadSteps(): Boolean {
        val client = getClient() ?: return false
        return stepsReadPermission() in client.permissionController.getGrantedPermissions()
    }

    fun sdkStatus(): Int = try {
        HealthConnectClient.getSdkStatus(context)
    } catch (_: Throwable) {
        HealthConnectClient.SDK_UNAVAILABLE
    }

    fun isHealthConnectUsable(): Boolean {
        return when (sdkStatus()) {
            HealthConnectClient.SDK_AVAILABLE,
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED,
            -> true
            else -> false
        }
    }

    fun needsProviderUpdate(): Boolean =
        sdkStatus() == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

    fun canRequestPermissions(): Boolean =
        sdkStatus() == HealthConnectClient.SDK_AVAILABLE

    fun isSupported(): Boolean = isHealthConnectUsable()

    fun getClient(): HealthConnectClient? {
        if (!canRequestPermissions()) return null
        return try {
            HealthConnectClient.getOrCreate(context)
        } catch (_: Throwable) {
            null
        }
    }

    internal suspend fun readRecordSnapshot(days: Int, recordType: String? = null): HealthConnectRecordsSnapshot {
        require(days in 1..30)
        val client = getClient() ?: error("Health Connect недоступен")
        val end = Instant.now()
        val start = end.minus(days.toLong(), ChronoUnit.DAYS)
        val granted = client.permissionController.getGrantedPermissions()
        val warnings = mutableListOf<String>()
        val changes = mutableListOf<HealthConnectRecordChangeDto>()
        val readable = HealthConnectMapping.types.filter { (type, name) ->
            (recordType == null || name == recordType) && HealthPermission.getReadPermission(type) in granted
        }
        if (recordType != null && readable.isEmpty()) {
            throw SecurityException("Нет разрешения на чтение этого показателя в Health Connect")
        }
        for ((type, name) in readable) {

            try {
                for (record in readRecordPages(client, type, start, end)) {
                    HealthConnectMapping.upsert(record, context.packageName)?.let(changes::add)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                warnings += "Не удалось прочитать $name из Health Connect"
            }
        }
        return HealthConnectRecordsSnapshot(changes, warnings)
    }

    private suspend fun <T : Record> readRecordPages(
        client: HealthConnectClient,
        clazz: KClass<T>,
        start: Instant,
        end: Instant,
    ): List<T> = buildList {
        val seen = mutableSetOf<String>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = clazz,
                    timeRangeFilter = TimeRangeFilter.between(start, end),
                    pageToken = pageToken,
                ),
            )
            addAll(response.records)
            pageToken = response.pageToken?.takeIf(String::isNotBlank)
            check(pageToken == null || seen.add(pageToken)) { "Повтор страницы Health Connect" }
        } while (pageToken != null)
    }

    suspend fun readTodayStepsResult(): Result<Int?> = try {
        val today = LocalDate.now()
        Result.success(readStepsForDates(today, today)[today.toString()])
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun readTodaySteps(): Int? = readTodayStepsResult().getOrNull()

    suspend fun readStepsAggregatedForLastDays(days: Int = 7): Map<String, Int> {
        require(days > 0)
        val today = LocalDate.now()
        return readStepsForDates(today.minusDays(days.toLong() - 1), today)
    }

    internal suspend fun observedStepWriters(): StepSourceDiagnostics {
        val client = getClient() ?: return StepSourceDiagnostics.Unsupported
        if (stepsReadPermission() !in client.permissionController.getGrantedPermissions()) {
            return StepSourceDiagnostics.PermissionRequired
        }
        val now = LocalDateTime.now()
        val (start, end) = stepHistoryRange(now.toLocalDate().minusDays(6), now.toLocalDate(), now)
        if (!start.isBefore(end)) return StepSourceDiagnostics.Empty
        val aggregate = client.aggregate(
            AggregateRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
            ),
        )
        return classifyStepSourceWriters(aggregate.dataOrigins.map { it.packageName })
    }

    internal suspend fun readStepsForDates(firstDay: LocalDate, lastDay: LocalDate): Map<String, Int> {
        require(!lastDay.isBefore(firstDay))
        val client = getClient() ?: error("Health Connect недоступен")
        if (stepsReadPermission() !in client.permissionController.getGrantedPermissions()) {
            throw SecurityException("Health Connect: нет разрешения на чтение шагов")
        }
        val (start, end) = stepHistoryRange(firstDay, lastDay, LocalDateTime.now())
        if (!start.isBefore(end)) return emptyMap()
        val grouped = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            ),
        )
        return buildMap {
            for (bucket in grouped) {
                val total = normalizeDailySteps(bucket.result[StepsRecord.COUNT_TOTAL]) ?: continue
                put(bucket.startTime.toLocalDate().toString(), total)
            }
        }
    }
}
