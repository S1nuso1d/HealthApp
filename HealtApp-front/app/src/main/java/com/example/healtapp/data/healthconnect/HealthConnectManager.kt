package com.example.healtapp.data.healthconnect

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HealthConnectManager @Inject constructor(
    private val reader: HealthConnectReader,
) {
    val permissions = setOf(HealthConnectReader.stepsReadPermission())

    fun isSupported(): Boolean = reader.canRequestPermissions()

    suspend fun hasAllPermissions(): Boolean = reader.canReadSteps()

    /** Older profile entry point: refresh measured steps without writing diary activity. */
    suspend fun syncTodaySteps(): Result<Unit> =
        reader.readTodayStepsResult().mapCatching { steps ->
            checkNotNull(steps) { "В Health Connect нет данных о шагах за сегодня" }
            Unit
        }
}
