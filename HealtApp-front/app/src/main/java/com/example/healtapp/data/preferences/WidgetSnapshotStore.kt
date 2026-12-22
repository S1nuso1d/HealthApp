package com.example.healtapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.data.network.offline.OfflineScope
import com.example.healtapp.widget.WidgetOfflineReplayEntryPoint
import com.google.gson.Gson
import com.google.gson.JsonParseException
import dagger.hilt.android.EntryPointAccessors
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first

private val Context.widgetSnapshotStore by preferencesDataStore(name = "widget_snapshot")

data class WidgetSnapshot(
    val stepsToday: Int = 0,
    val stepsGoal: Int = 0,
    val waterMl: Int = 0,
    val waterGoalMl: Int = 0,
    val healthScore: Int = 0,
    val sleepHours: Float = 0f,
    val sleepTargetHours: Float = 0f,
    val caloriesToday: Int = 0,
    val caloriesTarget: Int = 0,
    val briefTitle: String = "",
    val stepsObserved: Boolean = false,
    val waterObserved: Boolean = false,
    val sleepObserved: Boolean = false,
    val caloriesObserved: Boolean = false,
    val healthScoreObserved: Boolean = false,
    val updatedAtMillis: Long = 0,
    val waterPendingMl: Int = 0,
)

internal data class WidgetSnapshotScope(val account: OfflineScope, val sessionId: String, val date: LocalDate) {
    val actionMarker: String get() = "$sessionId:$date"
}

internal fun isCurrentWidgetSnapshot(
    stored: WidgetSnapshotScope, active: WidgetSnapshotScope?, timestamp: Long, now: Instant, zone: ZoneId,
): Boolean = active == stored && timestamp > 0 && timestamp <= now.toEpochMilli() &&
    Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate() == stored.date &&
    now.atZone(zone).toLocalDate() == stored.date

private data class SnapshotRecord(
    val origin: String,
    val userId: Int,
    val sessionId: String,
    val date: String,
    val snapshot: WidgetSnapshot,
)

class WidgetSnapshotStore(context: Context) {
    private val context = context.applicationContext
    private val key = stringPreferencesKey("current_snapshot_v2")
    private val gson = Gson()

    suspend fun clear() {
        context.widgetSnapshotStore.edit { it.clear() }
    }

    /** Capture before fetching metrics or queuing actions; never label late responses with a new session. */
    internal suspend fun captureScope(): WidgetSnapshotScope? {
        return try {
            val account = TokenStorage(context).healthConnectConsent().account ?: return null
            val nonce = account.sessionId ?: return null
            val serverScope = EntryPointAccessors.fromApplication(context, WidgetOfflineReplayEntryPoint::class.java)
                .offlineReplayGate().currentScope()
            if (serverScope != account.scope || TokenStorage(context).healthConnectConsent().account != account) return null
            WidgetSnapshotScope(account.scope, nonce, LocalDate.now())
        } catch (_: IOException) {
            null
        }
    }

    suspend fun isActionAvailable(): Boolean = captureScope() != null
    suspend fun actionSessionMarker(): String? = captureScope()?.actionMarker

    private fun getCurrent(raw: String?, scope: WidgetSnapshotScope): WidgetSnapshot? {
        return try {
            val row = raw?.let { gson.fromJson(it, SnapshotRecord::class.java) } ?: return null
            if (row.origin != scope.account.origin || row.userId != scope.account.userId ||
                row.sessionId != scope.sessionId || row.date != scope.date.toString()
            ) return null
            val value = row.snapshot ?: return null
            if (isCurrentWidgetSnapshot(scope, scope, value.updatedAtMillis, Instant.now(), ZoneId.systemDefault())) value
            else null
        } catch (_: JsonParseException) {
            null
        }
    }

    internal suspend fun update(
        scope: WidgetSnapshotScope,
        transform: (WidgetSnapshot) -> WidgetSnapshot,
    ): WidgetSnapshot? = try {
        var saved: WidgetSnapshot? = null
        context.widgetSnapshotStore.edit { prefs ->
            if (captureScope() != scope) return@edit
            val previous = getCurrent(prefs[key], scope) ?: WidgetSnapshot()
            val next = transform(previous).copy(updatedAtMillis = System.currentTimeMillis(), waterPendingMl = 0)
            if (!isCurrentWidgetSnapshot(scope, scope, next.updatedAtMillis, Instant.now(), ZoneId.systemDefault())) return@edit
            prefs.clear()
            prefs[key] = gson.toJson(SnapshotRecord(scope.account.origin, scope.account.userId, scope.sessionId,
                scope.date.toString(), next))
            saved = next
        }
        saved?.takeIf { captureScope() == scope }
    } catch (_: IOException) {
        null
    }

    suspend fun load(): WidgetSnapshot? {
        val scope = captureScope() ?: return null
        return try {
            val snapshot = getCurrent(context.widgetSnapshotStore.data.first()[key], scope)
            val pending = PendingSyncStore(context).load().hydration.asSequence().filter {
                it.scope == scope.account && !it.ageReviewRequired && it.id != null &&
                    it.recordTime?.substringBefore('T') == scope.date.toString() && it.amountMl > 0
            }.sumOf { it.amountMl.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            if (captureScope() != scope) return null
            snapshot?.copy(waterPendingMl = pending)
                ?: WidgetSnapshot(waterPendingMl = pending).takeIf { pending > 0 }
        } catch (_: IOException) {
            null
        }
    }
}
