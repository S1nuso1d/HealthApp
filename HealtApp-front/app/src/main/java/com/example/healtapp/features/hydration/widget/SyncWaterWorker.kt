package com.example.healtapp.features.hydration.widget

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.example.healtapp.data.sync.PendingSyncFlusher
import com.example.healtapp.domain.repository.HydrationRepository
import com.example.healtapp.widget.refreshAllWidgets
import com.example.healtapp.widget.withObservedWater
import com.example.healtapp.widget.observedWaterFor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@HiltWorker
class SyncWaterWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val pendingSyncFlusher: PendingSyncFlusher,
    private val hydrationRepository: HydrationRepository,
    private val widgetSnapshotStore: WidgetSnapshotStore,
) : CoroutineWorker(context, workerParams) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val scope = widgetSnapshotStore.captureScope() ?: return@withContext Result.success()
            val changed = pendingSyncFlusher.flush()
            if (changed && widgetSnapshotStore.captureScope() == scope) {
                val water = hydrationRepository.getTodayHydrationSummary().getOrNull()
                    ?.observedWaterFor(scope.account.userId, scope.date.toString())
                // A server write succeeded; an unverified response cannot supply a replacement total.
                widgetSnapshotStore.update(scope) { it.withObservedWater(water) }
            }
            refreshAllWidgets(applicationContext)
            if (widgetSnapshotStore.captureScope() == scope &&
                (widgetSnapshotStore.load()?.waterPendingMl ?: 0) > 0 && runAttemptCount < 3
            ) Result.retry() else Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
