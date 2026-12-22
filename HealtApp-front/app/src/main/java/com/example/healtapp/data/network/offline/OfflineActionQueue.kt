package com.example.healtapp.data.network.offline

import com.example.healtapp.core.security.SecureText
import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class OfflineAction(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val method: String,
    val body: String,
    val timestamp: Long = System.currentTimeMillis(),
    val scope: OfflineScope? = null,
    val rejectedHttpStatus: Int? = null,
)

@Singleton
class OfflineActionQueue @Inject constructor(
    @ApplicationContext context: Context,
    private val gson: Gson
) {
    private val prefs: SharedPreferences = context.getSharedPreferences("offline_actions", Context.MODE_PRIVATE)

    @Synchronized
    fun enqueue(
        path: String,
        method: String,
        body: String,
        scope: OfflineScope? = null,
        id: String = UUID.randomUUID().toString(),
        requireDurableWrite: Boolean = false,
    ) {
        val actions = getActions().toMutableList()
        actions.add(OfflineAction(id = id, path = path, method = method, body = body, scope = scope))
        saveActions(actions, requireDurableWrite)
        com.example.healtapp.core.common.AppPendingSyncBus.notifyQueueChanged()
    }

    @Synchronized
    fun getActions(): List<OfflineAction> {
        val json = prefs.getString("actions", null)?.let { SecureText.decrypt(it) } ?: return emptyList()
        val type = object : TypeToken<List<OfflineAction>>() {}.type
        return try {
            gson.fromJson(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun markRejected(id: String, status: Int) {
        saveActions(getActions().map { if (it.id == id) it.copy(rejectedHttpStatus = status) else it })
        com.example.healtapp.core.common.AppPendingSyncBus.notifyQueueChanged()
    }

    @Synchronized
    fun removeAction(id: String) {
        val actions = getActions().filter { it.id != id }
        saveActions(actions)
    }

    @Synchronized
    fun clearAll() {
        prefs.edit().clear().apply()
    }

    private fun saveActions(actions: List<OfflineAction>, requireDurableWrite: Boolean = false) {
        val previous = if (requireDurableWrite) prefs.getString("actions", null) else null
        val edit = prefs.edit().putString("actions", SecureText.encrypt(gson.toJson(actions)))
        if (!requireDurableWrite) {
            edit.apply()
            return
        }
        if (!edit.commit()) {
            // commit() updates the in-process map before touching disk. Restore it
            // under the queue monitor before any worker is allowed to read it.
            val rollback = prefs.edit()
            if (previous == null) rollback.remove("actions") else rollback.putString("actions", previous)
            val restoredOnDisk = rollback.commit()
            error(
                if (restoredOnDisk) "Не удалось сохранить офлайн-запись на устройстве"
                else "Не удалось подтвердить сохранение. Проверьте очередь перед повтором.",
            )
        }
    }
}