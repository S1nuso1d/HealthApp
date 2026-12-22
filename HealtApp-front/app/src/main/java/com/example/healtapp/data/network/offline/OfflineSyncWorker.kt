package com.example.healtapp.data.network.offline

import android.content.Context
import com.example.healtapp.core.common.AppPendingSyncBus
import com.example.healtapp.core.common.AppRefreshBus
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val PERMANENT_CLIENT_ERRORS = setOf(400, 403, 404, 405, 409, 410, 413, 415, 422)

@HiltWorker
class OfflineSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val offlineActionQueue: OfflineActionQueue,
    private val okHttpClient: OkHttpClient,
    private val replayGate: OfflineReplayGate,
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        replayGate.withScope { active -> replay(active) } ?: Result.success()
    }

    private fun replay(active: OfflineScope): Result {
        val actions = try {
            offlineActionQueue.quarantineStale().filter {
                !it.ageReviewRequired && it.rejectedHttpStatus == null && canReplayOffline(it.scope, active)
            }
        } catch (_: IllegalStateException) {
            return Result.retry()
        }
        if (actions.isEmpty()) return Result.success()

        var changed = false
        try {
            for (action in actions) {
                val now = System.currentTimeMillis()
                if (requiresOfflineAgeReview(action.timestamp, action.ageReviewRequired, now)) {
                    try {
                        offlineActionQueue.quarantineStale(now)
                    } catch (_: IllegalStateException) {
                        return Result.retry()
                    }
                    continue
                }
                val request = buildOfflineReplayRequest(active, action)
                try {
                    okHttpClient.newCall(request).execute().use { response ->
                        when {
                            response.isSuccessful -> {
                                offlineActionQueue.removeAction(action.id)
                                changed = true
                            }
                            response.code in PERMANENT_CLIENT_ERRORS -> {
                                offlineActionQueue.markRejected(action.id, response.code)
                                changed = true
                            }
                            else -> return Result.retry()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return Result.retry()
                }
            }
        } finally {
            if (changed) {
                AppPendingSyncBus.notifyQueueChanged()
                AppRefreshBus.notifyDataChanged()
            }
        }
        return Result.success()
    }
}

internal fun buildOfflineReplayRequest(active: OfflineScope, action: OfflineAction): Request {
    val url = "${active.origin.trimEnd('/')}/${action.path.removePrefix("/")}"
    val json = "application/json; charset=utf-8".toMediaTypeOrNull()
    // Reuse the same key and payload on every retry, even after a lost response.
    val builder = Request.Builder().url(url).header("Idempotency-Key", action.id)
    when (action.method.uppercase()) {
        "POST" -> builder.post(action.body.toRequestBody(json))
        "PUT" -> builder.put(action.body.toRequestBody(json))
        "DELETE" -> builder.delete()
        "PATCH" -> builder.patch(action.body.toRequestBody(json))
    }
    return builder.build()
}
