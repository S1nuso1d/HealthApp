package com.example.healtapp.data.network.offline

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@HiltWorker
class OfflineSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val offlineActionQueue: OfflineActionQueue,
    private val okHttpClient: OkHttpClient,
    private val serverConfig: com.example.healtapp.data.network.ApiServerConfig,
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val actions = offlineActionQueue.getActions()
        if (actions.isEmpty()) {
            return@withContext Result.success()
        }

        val jsonMediaType = "application/json; charset=utf-8".toMediaTypeOrNull()
        val base = serverConfig.baseUrl().trimEnd('/')

        for (action in actions) {
            val url = "$base/${action.path.removePrefix("/")}"
            val requestBuilder = Request.Builder().url(url)

            when (action.method.uppercase()) {
                "POST" -> requestBuilder.post(action.body.toRequestBody(jsonMediaType))
                "PUT" -> requestBuilder.put(action.body.toRequestBody(jsonMediaType))
                "DELETE" -> requestBuilder.delete()
                "PATCH" -> requestBuilder.patch(action.body.toRequestBody(jsonMediaType))
                else -> return@withContext Result.failure()
            }

            try {
                val statusCode = okHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (response.isSuccessful) {
                        offlineActionQueue.removeAction(action.id)
                    }
                    response.code
                }

                when (statusCode) {
                    in 200..299 -> Unit
                    401 -> {
                        // Keep the queued action. WorkManager retries with backoff;
                        // after the user restores the session the action can be sent.
                        return@withContext Result.retry()
                    }
                    in 500..599 -> return@withContext Result.retry()
                    else -> {
                        // Do not silently discard data on 403 or other 4xx responses.
                        // Keep the item for inspection or a later retry.
                        return@withContext Result.failure()
                    }
                }
            } catch (e: Exception) {
                return@withContext Result.retry()
            }
        }

        Result.success()
    }
}
