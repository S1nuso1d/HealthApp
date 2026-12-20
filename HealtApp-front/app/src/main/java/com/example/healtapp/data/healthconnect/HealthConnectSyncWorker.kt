package com.example.healtapp.data.healthconnect

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
@HiltWorker
class HealthConnectSyncWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val sync: HealthConnectForegroundSync,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        if (!sync.linked()) return Result.success()
        val error = sync.backgroundSync().exceptionOrNull()
        return if (error is java.io.IOException && runAttemptCount < 4) Result.retry() else Result.success()
    }
}
