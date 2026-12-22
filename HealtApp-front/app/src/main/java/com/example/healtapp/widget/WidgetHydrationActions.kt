package com.example.healtapp.widget

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.healtapp.data.preferences.PendingSyncStore
import com.example.healtapp.data.network.offline.OfflineReplayGate
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.example.healtapp.data.preferences.WidgetSnapshot
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.features.hydration.widget.SyncWaterWorker

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetOfflineReplayEntryPoint {
    fun offlineReplayGate(): OfflineReplayGate
}

object WidgetHydrationActions {

    suspend fun addWater(context: Context, amountMl: Int) {
        if (amountMl <= 0) return

        val snapshotStore = WidgetSnapshotStore(context)
        val current = snapshotStore.load() ?: WidgetSnapshot()
        snapshotStore.save(current.copy(waterMl = current.waterMl + amountMl))

        val scope = EntryPointAccessors.fromApplication(context, WidgetOfflineReplayEntryPoint::class.java)
            .offlineReplayGate().currentScope()
        PendingSyncStore(context).enqueueHydration(amountMl, scope)

        val workRequest = OneTimeWorkRequestBuilder<SyncWaterWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "SyncWaterWork",
            ExistingWorkPolicy.REPLACE,
            workRequest,
        )

        refreshAllWidgets(context)
    }
}
