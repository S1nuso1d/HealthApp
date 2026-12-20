package com.example.healtapp.data.healthconnect

import javax.inject.Inject

/** Profile entry point uses the same identity and cursor as foreground and scheduled imports. */
class HealthConnectManager @Inject constructor(
    private val reader: HealthConnectReader,
    private val sync: HealthConnectForegroundSync,
) {
    val permissions = HealthConnectReader.coreReadPermissions()
    fun isSupported() = reader.isHealthConnectUsable()
    suspend fun hasAllPermissions() = permissions.all { it in reader.grantedReadPermissions() }
    suspend fun syncTodaySteps(): Result<Unit> = sync.connectAndSync().map { Unit }
}
