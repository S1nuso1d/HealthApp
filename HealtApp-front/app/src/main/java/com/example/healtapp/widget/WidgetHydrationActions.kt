package com.example.healtapp.widget

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.healtapp.data.network.offline.OfflineReplayGate
import com.example.healtapp.data.preferences.PendingSyncStore
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.features.hydration.widget.SyncWaterWorker
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import java.time.LocalDateTime

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetOfflineReplayEntryPoint {
    fun offlineReplayGate(): OfflineReplayGate
}

internal fun isWidgetWaterPreset(amountMl: Int): Boolean = amountMl in setOf(100, 200, 250, 500)

object WidgetHydrationActions {
    /** True means the operation is durably queued, not remotely applied. */
    suspend fun addWater(context: Context, amountMl: Int, expectedSessionMarker: String? = null): Boolean {
        if (!isWidgetWaterPreset(amountMl)) return false
        val application = context.applicationContext
        val store = WidgetSnapshotStore(application)
        val captured = store.captureScope() ?: return false
        if (expectedSessionMarker != null && expectedSessionMarker != captured.actionMarker) return false
        val gate = EntryPointAccessors.fromApplication(application, WidgetOfflineReplayEntryPoint::class.java)
            .offlineReplayGate()
        val accepted = try {
            gate.withScope { active ->
                if (active != captured.account || store.captureScope() != captured) return@withScope false
                val at = LocalDateTime.now()
                if (at.toLocalDate() != captured.date) return@withScope false
                PendingSyncStore(application).enqueueHydration(amountMl, active, at.toString())
                true
            } == true
        } catch (_: IOException) {
            false
        } catch (_: IllegalStateException) {
            false
        }
        if (!accepted) return false

        val workRequest = OneTimeWorkRequestBuilder<SyncWaterWorker>().build()
        runCatching {
            WorkManager.getInstance(application).enqueueUniqueWork(
                "SyncWaterWork",
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                workRequest,
            )
        }
        refreshAllWidgets(application)
        return true
    }
}
