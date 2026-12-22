package com.example.healtapp.wear

import android.content.Context
import android.net.Uri
import com.example.healtapp.data.preferences.WidgetSnapshot
import com.example.healtapp.data.preferences.WidgetSnapshotStore
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Отправляет на часы те же цифры, что видит виджет телефона.
 *
 * Раньше приложение на часах показывало зашитые «5 230 шагов» и «1250 мл».
 * Кнопка «+250 мл» работала, а сводка — нет. Теперь снимок пишется в Data Layer
 * каждый раз, когда обновляется дашборд.
 */
object WearSnapshotSync {
    const val PATH = "/health/snapshot"
    private val operationLock = Mutex()

    /** Clears only the snapshot originated by this device, not other nodes or paths. */
    suspend fun clear(context: Context) = operationLock.withLock { clearLocked(context) }

    private suspend fun clearLocked(context: Context) {
        try {
            withTimeoutOrNull(2_000L) {
                val appContext = context.applicationContext
                val nodeId = Wearable.getNodeClient(appContext).localNode.await().id
                val uri = Uri.Builder().scheme("wear").authority(nodeId).path(PATH).build()
                Wearable.getDataClient(appContext).deleteDataItems(uri, DataClient.FILTER_LITERAL).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Wear Data Layer is optional; some devices have no compatible Play services.
        }
    }

    suspend fun push(context: Context, snapshot: WidgetSnapshot, sessionMarker: String) = operationLock.withLock {
        val store = WidgetSnapshotStore(context)
        if (store.actionSessionMarker() != sessionMarker) return@withLock
        val request = PutDataMapRequest.create(PATH).apply {
            dataMap.putInt("steps", snapshot.stepsToday)
            dataMap.putInt("steps_goal", snapshot.stepsGoal)
            dataMap.putInt("water_ml", snapshot.waterMl)
            dataMap.putInt("water_goal", snapshot.waterGoalMl)
            dataMap.putInt("health_score", snapshot.healthScore)
            dataMap.putLong("updated_at", snapshot.updatedAtMillis)
            dataMap.putBoolean("steps_observed", snapshot.stepsObserved)
            dataMap.putBoolean("water_observed", snapshot.waterObserved)
            dataMap.putBoolean("health_score_observed", snapshot.healthScoreObserved)
            dataMap.putString("session_marker", sessionMarker)
        }.asPutDataRequest().setUrgent()
        withTimeoutOrNull(2_000L) { Wearable.getDataClient(context).putDataItem(request).await() }
        if (store.actionSessionMarker() != sessionMarker) clearLocked(context)
    }
}
