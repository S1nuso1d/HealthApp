package com.example.healtapp.data.sync

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.core.common.AppPendingSyncBus
import com.example.healtapp.core.security.SecureText
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

private val Context.offlineOperationsDataStore by preferencesDataStore(name = "offline_operations")

/**
 * Одна операция, ожидающая отправки на сервер.
 *
 * body хранится в исходном виде, чтобы повторная отправка использовала тот же payload
 * и тот же idempotency key (id).
 */
data class PendingOperation(
    val id: String = UUID.randomUUID().toString(),
    val entity: String,
    val method: String,
    val path: String,
    val body: String,
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0L,
    val status: String = STATUS_PENDING,
    val lastError: String? = null,
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_RETRY = "RETRY"
        const val STATUS_NEEDS_ATTENTION = "NEEDS_ATTENTION"
    }
}

private data class PendingOperationSnapshot(
    val version: Int = 1,
    val operations: List<PendingOperation> = emptyList(),
)

/**
 * Единое персистентное хранилище офлайн-операций.
 *
 * Все read-modify-write операции выполняются внутри одного DataStore.edit:
 * параллельные enqueue/remove/update не перезаписывают изменения друг друга.
 * При ошибке расшифровки или JSON хранилище не трактуется как пустое и не затирается.
 */
@Singleton
class PendingOperationStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val gson: Gson,
) {
    private val key = stringPreferencesKey("operations_json")

    suspend fun enqueue(operation: PendingOperation): PendingOperation {
        context.offlineOperationsDataStore.edit { preferences ->
            val current = readSnapshot(preferences[key])
            if (current.operations.none { it.id == operation.id }) {
                preferences[key] = encode(current.copy(operations = current.operations + operation))
            }
        }
        AppPendingSyncBus.notifyQueueChanged()
        return operation
    }

    suspend fun getAll(): List<PendingOperation> {
        val stored = context.offlineOperationsDataStore.data.first()[key]
        return readSnapshot(stored).operations
    }

    suspend fun getReady(now: Long = System.currentTimeMillis()): List<PendingOperation> =
        getAll().filter {
            (it.status == PendingOperation.STATUS_PENDING ||
                it.status == PendingOperation.STATUS_RETRY) &&
                it.nextAttemptAt <= now
        }

    suspend fun remove(id: String): Boolean {
        var removed = false
        context.offlineOperationsDataStore.edit { preferences ->
            val current = readSnapshot(preferences[key])
            val next = current.operations.filterNot { it.id == id }
            removed = next.size != current.operations.size
            if (removed) writeSnapshot(preferences, current.copy(operations = next))
        }
        if (removed) AppPendingSyncBus.notifyQueueChanged()
        return removed
    }

    suspend fun markRetry(
        id: String,
        error: String,
        nextAttemptAt: Long,
    ): Boolean = update(id) {
        it.copy(
            attempts = it.attempts + 1,
            nextAttemptAt = nextAttemptAt,
            status = PendingOperation.STATUS_RETRY,
            lastError = error,
        )
    }

    suspend fun markNeedsAttention(id: String, error: String): Boolean = update(id) {
        it.copy(
            attempts = it.attempts + 1,
            status = PendingOperation.STATUS_NEEDS_ATTENTION,
            lastError = error,
        )
    }

    suspend fun pendingCount(): Int = getAll().count {
        it.status != PendingOperation.STATUS_NEEDS_ATTENTION
    }

    private suspend fun update(
        id: String,
        transform: (PendingOperation) -> PendingOperation,
    ): Boolean {
        var changed = false
        context.offlineOperationsDataStore.edit { preferences ->
            val current = readSnapshot(preferences[key])
            val next = current.operations.map { operation ->
                if (operation.id == id) {
                    changed = true
                    transform(operation)
                } else {
                    operation
                }
            }
            if (changed) writeSnapshot(preferences, current.copy(operations = next))
        }
        if (changed) AppPendingSyncBus.notifyQueueChanged()
        return changed
    }

    private fun readSnapshot(stored: String?): PendingOperationSnapshot {
        if (stored == null) return PendingOperationSnapshot()
        val json = SecureText.decryptStrict(stored)
        val snapshot: PendingOperationSnapshot = gson.fromJson(
            json,
            PendingOperationSnapshot::class.java,
        ) ?: throw IllegalStateException("Очередь офлайн-операций пуста или повреждена")
        require(snapshot.version == 1) { "Неподдерживаемая версия очереди: ${snapshot.version}" }
        return snapshot
    }

    private fun encode(snapshot: PendingOperationSnapshot): String =
        SecureText.encryptStrict(gson.toJson(snapshot))

    private fun writeSnapshot(
        preferences: androidx.datastore.preferences.core.MutablePreferences,
        snapshot: PendingOperationSnapshot,
    ) {
        if (snapshot.operations.isEmpty()) {
            preferences.remove(key)
        } else {
            preferences[key] = encode(snapshot)
        }
    }
}
