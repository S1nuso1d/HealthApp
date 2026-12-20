package com.example.healtapp.data.healthconnect

import java.time.Duration
import java.time.Instant

/** Pure policy for the bounded incremental fallback window. */
object HealthConnectImportWindow {
    fun start(
        now: Instant,
        lastSuccessfulSyncAt: Instant?,
        maxDays: Int,
        overlap: Duration,
    ): Instant {
        val lowerBound = now.minus(Duration.ofDays(maxDays.coerceAtLeast(1).toLong()))
        val checkpoint = lastSuccessfulSyncAt?.takeUnless { it > now }?.minus(overlap)
        return if (checkpoint != null && checkpoint.isAfter(lowerBound)) checkpoint else lowerBound
    }
}
