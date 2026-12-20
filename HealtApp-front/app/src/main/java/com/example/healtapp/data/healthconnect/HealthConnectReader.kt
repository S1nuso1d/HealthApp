package com.example.healtapp.data.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.request.ChangesTokenRequest
import com.example.healtapp.data.preferences.TokenStorage
import java.time.Duration
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass

@Singleton
class HealthConnectReader @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    internal val store = HealthConnectSyncStateStore(context)
    internal val session = TokenStorage(context)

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
            add(HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class))
            add(HealthPermission.getReadPermission(BodyTemperatureRecord::class))
            add(HealthPermission.getReadPermission(HydrationRecord::class))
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
    }

    fun backgroundAvailable(): Boolean = getClient()?.features?.getFeatureStatus(
        HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND,
    ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    suspend fun backgroundGranted(): Boolean = backgroundAvailable() &&
        HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in grantedReadPermissions()

    suspend fun grantedReadPermissions(): Set<String> {
        val client = getClient() ?: return emptySet()
        return runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
    }

    fun sdkStatus(): Int = try {
        HealthConnectClient.getSdkStatus(context)
    } catch (_: Throwable) {
        HealthConnectClient.SDK_UNAVAILABLE
    }

    fun isHealthConnectUsable(): Boolean {
        return sdkStatus() == HealthConnectClient.SDK_AVAILABLE
    }

    fun needsProviderUpdate(): Boolean =
        sdkStatus() == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

    fun canRequestPermissions(): Boolean =
        sdkStatus() == HealthConnectClient.SDK_AVAILABLE

    fun isSupported(): Boolean = when (sdkStatus()) {
        HealthConnectClient.SDK_AVAILABLE,
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED,
        -> true
        else -> false
    }

    fun getClient(): HealthConnectClient? {
        if (!canRequestPermissions()) return null
        return try {
            HealthConnectClient.getOrCreate(context)
        } catch (_: Throwable) {
            null
        }
    }

    internal suspend fun page(
        client: HealthConnectClient,
        type: KClass<out Record>,
        cursor: FeedCursor,
    ): FeedPage? {
        val name = HealthConnectMapping.types.getValue(type)
        val end = cursor.scanEnd?.let(Instant::parse)
        if (end != null) {
            val next = FeedCursor(cursor.token)
            if (type == StepsRecord::class) return FeedPage(next, true, dailySteps(client))
            val start = HealthConnectImportWindow.start(end, null, 14, Duration.ZERO)
            val snapshot = client.readRecords(ReadRecordsRequest(
                recordType = type, timeRangeFilter = TimeRangeFilter.between(start, end),
                pageSize = 200, pageToken = cursor.page,
            ))
            val token = snapshot.pageToken?.takeIf { it.isNotBlank() }
            return FeedPage(if (token != null) cursor.copy(page = token) else next, true,
                snapshot.records.mapNotNull { HealthConnectMapping.upsert(it, context.packageName) })
        }

        val delta = client.getChanges(cursor.token)
        if (delta.changesTokenExpired) return null
        val now = Instant.now()
        val changes = if (type == StepsRecord::class) {
            if (delta.changes.isEmpty()) emptyList() else dailySteps(client)
        } else {
            delta.changes.mapNotNull { change ->
                when (change) {
                    is UpsertionChange -> {
                        check(change.record::class == type)
                        HealthConnectMapping.upsert(change.record, context.packageName)
                    }
                    is DeletionChange -> HealthConnectMapping.delete(name, change.recordId, now)
                    else -> error("Unknown change")
                }
            }
        }
        return FeedPage(FeedCursor(delta.nextChangesToken), delta.hasMore, changes)
    }

    internal suspend fun begin(client: HealthConnectClient, type: KClass<out Record>): FeedCursor {
        val token = client.getChangesToken(ChangesTokenRequest(recordTypes = setOf(type)))
        return FeedCursor(token, scanEnd = Instant.now().toString())
    }

    private suspend fun dailySteps(client: HealthConnectClient): List<com.example.healtapp.data.network.dto.dataimport.ImportChangeDto> {
        val zone = ZoneId.systemDefault()
        val end = Instant.now()
        val today = end.atZone(zone).toLocalDate()
        val start = today.minusDays(13).atStartOfDay(zone).toInstant()
        val totals = readStepsAggregatedByDay(client, start, end, zone)
        return (0L..13L).map { offset ->
            val day = today.minusDays(offset)
            totals[day.toString()]?.let { HealthConnectMapping.steps(day, it, end) }
                ?: HealthConnectMapping.delete("StepsDaily", day.toString(), end)
        }
    }

    suspend fun readTodaySteps(): Int? {
        val today = LocalDate.now(ZoneId.systemDefault()).toString()
        return readStepsAggregatedForLastDays(1)[today]
    }

    /** Дневные шаги из Health Connect за последние [days] календарных дней (локальное время). */
    suspend fun readStepsAggregatedForLastDays(days: Int = 7): Map<String, Int> {
        val client = getClient() ?: return emptyMap()
        val owner = session.getUserId() ?: return emptyMap()
        if (!store.linked(owner) || HealthPermission.getReadPermission(StepsRecord::class) !in grantedReadPermissions()) return emptyMap()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.minusDays((days - 1).coerceAtLeast(0).toLong()).atStartOfDay(zone).toInstant()
        val end = Instant.now()
        return readStepsAggregatedByDay(client, start, end, zone)
            .mapValues { it.value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
    }

    /**
     * Health Connect хранит много пересекающихся [StepsRecord] (телефон, часы, Mi Band).
     * Складывать их нельзя — только дневной агрегат [StepsRecord.COUNT_TOTAL].
     */
    private suspend fun readStepsAggregatedByDay(
        client: HealthConnectClient,
        start: Instant,
        end: Instant,
        zone: ZoneId,
    ): Map<String, Long> {
        val startLdt = LocalDateTime.ofInstant(start, zone)
        val endLdt = LocalDateTime.ofInstant(end, zone)
        val out = mutableMapOf<String, Long>()
        run {
            val grouped = client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startLdt, endLdt),
                    timeRangeSlicer = Period.ofDays(1),
                ),
            )
            for (row in grouped) {
                val total = row.result[StepsRecord.COUNT_TOTAL] ?: 0L
                if (total <= 0L) continue
                val day = row.startTime.atZone(zone).toLocalDate().toString()
                out[day] = total
            }
        }
        return out
    }
}
