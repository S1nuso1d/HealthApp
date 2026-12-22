package com.example.healtapp.data.network.offline

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
        val actions = offlineActionQueue.getActions().filter {
            it.rejectedHttpStatus == null && canReplayOffline(it.scope, active)
        }
        if (actions.isEmpty()) return Result.success()

        val jsonMediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val base = active.origin.trimEnd('/')

        for (action in actions) {
            val url = "$base/${action.path.removePrefix("/")}"
            
            // Один и тот же ключ при повторной отправке: сервер не создаст запись второй раз,
            // даже если первый ответ потерялся по пути
            val requestBuilder = Request.Builder().url(url).header("Idempotency-Key", action.id)
            
            when (action.method.uppercase()) {
                "POST" -> requestBuilder.post(action.body.toRequestBody(jsonMediaType))
                "PUT" -> requestBuilder.put(action.body.toRequestBody(jsonMediaType))
                "DELETE" -> requestBuilder.delete()
                "PATCH" -> requestBuilder.patch(action.body.toRequestBody(jsonMediaType))
            }
            
            val request = requestBuilder.build()
            
            try {
                val response = okHttpClient.newCall(request).execute()
                val code = response.code
                response.close()
                when {
                    response.isSuccessful -> offlineActionQueue.removeAction(action.id)
                    code in PERMANENT_CLIENT_ERRORS -> offlineActionQueue.markRejected(action.id, code)
                    // Transient network/API responses keep the entry for retry.
                    else -> return Result.retry()
                }
            } catch (e: Exception) {
                // Network error, stop processing and retry later
                return Result.retry()
            }
        }
        
        return Result.success()
    }
}