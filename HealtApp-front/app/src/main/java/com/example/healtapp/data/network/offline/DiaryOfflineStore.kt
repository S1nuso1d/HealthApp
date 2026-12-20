package com.example.healtapp.data.network.offline

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.healtapp.core.common.AppPendingSyncBus
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.preferences.TokenStorage
import com.google.gson.Gson
import com.google.gson.JsonObject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Singleton
class DiaryOfflineStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokens: TokenStorage,
    private val remote: DiaryRemote,
    private val gson: Gson,
) {
    private val db = DiaryDatabase(context, gson)
    private val replay = Mutex()
    private val writes = Mutex()
    private val generations = mutableMapOf<Pair<Int, String>, Long>()
    private var sequence = 0L

    private suspend fun owner() = tokens.getUserId()?.takeIf { it > 0 }

    private suspend fun <T> scoped(block: suspend (Int) -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            val user = checkNotNull(owner()) { "Account required" }
            val result = block(user)
            check(user == owner()) { "Account changed" }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun status(): DiarySyncStatus = scoped { db.status(it) }
        .getOrElse { if (owner() == null) DiarySyncStatus(0, 0) else throw it }

    suspend fun conflicts(): List<DiaryConflict> = scoped { db.conflicts(it) }
        .getOrElse { if (owner() == null) emptyList() else throw it }

    suspend fun discardConflict(key: String): Boolean = scoped { user ->
        writes.withLock {
            check(user == owner())
            db.discard(user, key).also {
                if (it) {
                    invalidate(user)
                    notifyChanged()
                }
            }
        }
    }.getOrThrow()

    suspend fun clearAccount(userId: Int) = withContext(Dispatchers.IO) {
        writes.withLock {
            db.clear(userId)
            invalidate(userId)
            notifyChanged()
        }
    }

    private fun invalidate(user: Int) {
        generations.keys.removeAll { it.first == user }
    }

    private fun notifyChanged() {
        AppPendingSyncBus.notifyQueueChanged()
        AppRefreshBus.notifyDataChanged()
    }

    internal suspend fun <T> history(diary: String, type: Class<T>): Result<List<T>> = scoped { user ->
        val scope = user to diary
        val ticket = writes.withLock { (++sequence).also { generations[scope] = it } }
        var failure: Exception? = null
        val response = try {
            remote.history(user, diary)
        } catch (e: IOException) {
            failure = e
            null
        } catch (e: HttpException) {
            if (!retryDiary(e.code())) throw e
            failure = e
            null
        }
        val records = writes.withLock {
            check(user == owner())
            // A response started before an acknowledgement must not resurrect stale data.
            db.history(user, diary, response.takeIf { generations[scope] == ticket })
        } ?: throw (failure ?: IllegalStateException("History superseded"))
        val time = when (diary) {
            "sleep" -> "sleep_start"
            "activity" -> "start_time"
            "meal" -> "meal_time"
            else -> "record_time"
        }
        records.mapNotNull { it.project(user) }
            .sortedByDescending { it.get(time).asString }
            .map { gson.fromJson(it, type) }
    }

    private fun DiaryRecord.project(user: Int): JsonObject? = row.value?.deepCopy()?.apply {
        addProperty("id", id)
        addProperty("user_id", user)
        row.revision?.let { addProperty("revision", it) }
        if (diary == "sleep" && !has("duration_hours")) {
            addProperty("duration_hours", sleepHours(this))
        }
    }

    internal suspend fun <T> save(diary: String, id: Int?, request: Any, type: Class<T>): Result<T> =
        scoped { user ->
            val body = gson.toJsonTree(request).asJsonObject
            if (diary == "sleep") sleepHours(body)
            val record = checkNotNull(stage(user, diary, id, body))
            gson.fromJson(record.project(user), type)
        }

    internal suspend fun delete(diary: String, id: Int): Result<Unit> = scoped { user ->
        stage(user, diary, id, null)
        Unit
    }

    private suspend fun stage(user: Int, diary: String, id: Int?, body: JsonObject?): DiaryRecord? {
        val record = writes.withLock {
            check(user == owner())
            db.stage(user, diary, id, body)
        }
        AppPendingSyncBus.notifyQueueChanged()
        schedule()
        return record
    }

    fun schedule() {
        val request = OneTimeWorkRequestBuilder<OfflineSyncWorker>()
            .setInputData(workDataOf(DIARY_ONLY to true))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // The periodic worker and reconnect callback also drain the durable outbox.
        try {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "DiaryReplay", ExistingWorkPolicy.APPEND_OR_REPLACE, request,
            )
        } catch (_: IllegalStateException) {
            // A committed write must never be resubmitted by the legacy UI fallback.
        }
    }

    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        replay.withLock {
            val user = owner() ?: return@withLock true
            var changed = false
            try {
                while (user == owner()) {
                    val record = writes.withLock { db.next(user) } ?: return@withLock true
                    if (user != owner()) return@withLock false
                    var code: Int? = null
                    val response = try {
                        remote.send(user, record)
                    } catch (e: HttpException) {
                        if (retryDiary(e.code())) return@withLock false
                        code = e.code()
                        null
                    }
                    writes.withLock {
                        if (user != owner()) return@withContext false
                        db.finish(user, record, response, code)
                        generations.remove(user to record.diary)
                        changed = true
                    }
                }
                false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                if (changed) notifyChanged()
            }
        }
    }

    internal companion object {
        const val DIARY_ONLY = "diary_only"
    }
}

private fun sleepHours(body: JsonObject): Float {
    val format = DateTimeFormatter.ISO_DATE_TIME
    val start = LocalDateTime.parse(body.get("sleep_start").asString, format)
    val end = LocalDateTime.parse(body.get("sleep_end").asString, format)
    require(end > start)
    return Duration.between(start, end).seconds / 3600f
}
