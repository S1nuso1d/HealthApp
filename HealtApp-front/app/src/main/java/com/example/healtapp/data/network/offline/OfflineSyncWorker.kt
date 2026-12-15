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
                    // Ошибки, которые повтор не исправит (неверные данные, запись уже удалена, дубликат):
                    // убираем, чтобы очередь не застряла
                    code in PERMANENT_CLIENT_ERRORS -> offlineActionQueue.removeAction(action.id)
                    // 401 (нужно войти заново), 408, 425, 429 и все 5xx — временные: запись НЕ теряем,
                    // останавливаемся и пробуем позже. Раньше любая ошибка 4xx молча удаляла запись.
                    else -> return@withContext Result.retry()
                }
            } catch (e: Exception) {
                // Network error, stop processing and retry later
                return@withContext Result.retry()
            }
        }
        
        Result.success()
    }
}