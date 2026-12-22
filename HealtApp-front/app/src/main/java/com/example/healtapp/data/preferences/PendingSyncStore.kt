package com.example.healtapp.data.preferences

import com.example.healtapp.core.security.SecureText
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.core.common.AppPendingSyncBus
import com.google.gson.Gson
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import java.util.UUID
import kotlinx.coroutines.flow.first

private val Context.pendingSyncStore by preferencesDataStore(name = "pending_sync")

data class PendingHydrationOp(
    val amountMl: Int,
    val recordTime: String? = java.time.LocalDateTime.now().toString(),
    val scope: OfflineScope? = null,
    val id: String? = UUID.randomUUID().toString(),
)

data class PendingMealOp(
    val mealType: String,
    val name: String,
    val calories: Float?,
    val proteinG: Float?,
    val fatG: Float?,
    val carbsG: Float?,
    val caffeineMg: Float? = null,
    val mealTime: String,
    val scope: OfflineScope? = null,
    val id: String? = UUID.randomUUID().toString(),
    val originalRequest: MealCreateRequestDto? = null,
)

data class PendingSyncQueue(
    val hydration: List<PendingHydrationOp> = emptyList(),
    val meals: List<PendingMealOp> = emptyList(),
)

class PendingSyncStore(
    private val context: Context,
    private val gson: Gson = Gson(),
) {
    private val key = stringPreferencesKey("queue_json")

    private fun decode(raw: String?, strict: Boolean = false): PendingSyncQueue {
        if (raw == null) return PendingSyncQueue()
        val decoded = runCatching {
            val json = checkNotNull(SecureText.decrypt(raw))
            checkNotNull(gson.fromJson(json, PendingSyncQueue::class.java))
        }.getOrNull()
        if (decoded != null) return decoded
        check(!strict) { "Не удалось прочитать сохранённую очередь. Записи не изменены." }
        return PendingSyncQueue()
    }

    suspend fun load(): PendingSyncQueue = decode(context.pendingSyncStore.data.first()[key])

    private suspend fun update(transform: (PendingSyncQueue) -> PendingSyncQueue) {
        context.pendingSyncStore.edit { prefs ->
            val queue = transform(decode(prefs[key], strict = true))
            if (queue.hydration.isEmpty() && queue.meals.isEmpty()) prefs.remove(key)
            else prefs[key] = SecureText.encrypt(gson.toJson(queue))
        }
        AppPendingSyncBus.notifyQueueChanged()
    }

    suspend fun enqueueHydration(amountMl: Int, scope: OfflineScope? = null) =
        update { it.copy(hydration = it.hydration + PendingHydrationOp(amountMl, scope = scope)) }

    suspend fun enqueueMeal(op: PendingMealOp) =
        update { it.copy(meals = it.meals + op) }

    suspend fun removeHydration(id: String) = update {
        it.copy(hydration = it.hydration.filterNot { op -> op.id == id })
    }

    suspend fun removeMeal(id: String) = update {
        it.copy(meals = it.meals.filterNot { op -> op.id == id })
    }

    suspend fun pendingCount(): Int {
        val q = load()
        return q.hydration.size + q.meals.size
    }
}
