package com.example.healtapp.data.healthconnect

import androidx.health.connect.client.permission.HealthPermission
import com.example.healtapp.data.network.dto.dataimport.ImportBatchRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.dto.dataimport.ImportBatchResponseDto
import com.example.healtapp.domain.repository.ImportRepository
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Тихий импорт из Health Connect, пока процесс приложения в состоянии «на экране»:
 * — короткая задержка после входа в foreground, затем импорт;
 * — затем повтор примерно каждые [PERIODIC_INTERVAL_MS], пока пользователь в приложении.
 *
 * [importOnUserRequest] — то же чтение + импорт по кнопке (например экран «Сон»).
 */
@Singleton
class HealthConnectForegroundSync @Inject constructor(
    private val healthConnectReader: HealthConnectReader,
    private val importRepository: ImportRepository,
) {

    private val started = AtomicBoolean(false)
    private val importMutex = Mutex()

    fun ensureStarted() {
        if (!started.compareAndSet(false, true)) return

        val owner = ProcessLifecycleOwner.get()
        owner.lifecycleScope.launch {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                delay(INITIAL_DELAY_MS)
                sync()
                while (isActive) {
                    delay(PERIODIC_INTERVAL_MS)
                    sync()
                }
            }
        }
    }

    private val store get() = healthConnectReader.store
    private val session get() = healthConnectReader.session

    suspend fun linked() = session.getUserId()?.let(store::linked) == true
    suspend fun lastSuccess() = session.getUserId()?.let(store::success)

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        session.getUserId()?.let(store::disconnect)
    }

    suspend fun forget(owner: Int) = withContext(Dispatchers.IO) {
        importMutex.withLock { store.forget(owner) }
    }

    suspend fun importOnUserRequest() = sync()
    suspend fun connectAndSync() = sync(connect = true)
    suspend fun backgroundSync() = sync(background = true)

    private suspend fun sync(
        connect: Boolean = false,
        background: Boolean = false,
    ): Result<ImportBatchResponseDto> = withContext(Dispatchers.IO) {
        val owner = session.getUserId()
            ?: return@withContext Result.failure(IllegalStateException("Войдите в аккаунт"))
        try {
            importMutex.withLock {
                check(owner == session.getUserId())
                if (connect) store.link(owner)
                check(store.linked(owner))
                Result.success(execute(owner, background))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Result.failure(IOException("Синхронизация прервана. Повторите при доступной сети."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Проверьте подключение и разрешения в разделе «Интеграции»."))
        }
    }

    private suspend fun execute(owner: Int, background: Boolean): ImportBatchResponseDto {
        val client = checkNotNull(healthConnectReader.getClient())
        if (background) check(healthConnectReader.backgroundGranted())
        val granted = client.permissionController.getGrantedPermissions()
        val allowed = HealthConnectMapping.types.filterKeys { HealthPermission.getReadPermission(it) in granted }
        check(allowed.isNotEmpty())
        var total = ImportBatchResponseDto(applied = 0)
        var partial = false
        try {
            for ((type, name) in allowed) {
                val key = "$owner.$name"
                suspend fun verify() {
                    check(store.linked(owner) && session.getUserId() == owner)
                    check(HealthPermission.getReadPermission(type) in client.permissionController.getGrantedPermissions())
                    if (background) check(healthConnectReader.backgroundGranted())
                }

                suspend fun deliver(page: FeedPage) {
                    for (chunk in page.changes.chunked(200)) {
                        verify()
                        val request = ImportBatchRequestDto(expected_user_id = owner, changes = chunk)
                        val ack = importRepository.importBatch(request).getOrElse {
                            if (it is retrofit2.HttpException && (it.code() == 429 || it.code() >= 500)) throw IOException()
                            throw it
                        }
                        check(ack.acknowledges(chunk.size))
                        total = total.copy(
                            applied = (total.applied ?: 0) + chunk.size,
                            sleeps_created = total.sleeps_created + ack.sleeps_created,
                            meals_created = total.meals_created + ack.meals_created,
                            activities_created = total.activities_created + ack.activities_created,
                            health_samples_created = total.health_samples_created + ack.health_samples_created,
                        )
                    }
                }

                try {
                    verify()
                    store.pending(key)?.let { pending ->
                        deliver(pending)
                        store.save(key, pending.next)
                    }
                    drainFeed(
                        saved = store.cursor(key),
                        begin = { healthConnectReader.begin(client, type) },
                        read = { cursor ->
                            verify()
                            try {
                                healthConnectReader.page(client, type, cursor)
                            } catch (e: IllegalArgumentException) {
                                if (cursor.scanEnd != null && cursor.page == null) throw e
                                null // invalid provider cursor, one bounded re-bootstrap
                            }
                        },
                        deliver = { page ->
                            if (page.changes.isNotEmpty()) {
                                store.stage(key, page)
                                deliver(page)
                            }
                        },
                        save = { store.save(key, it) },
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    throw e
                } catch (e: Exception) {
                    // A rejected record must not block other permitted types.
                    partial = true
                }
            }
            check(!partial && store.linked(owner) && session.getUserId() == owner)
            store.complete(owner)
            return total
        } finally {
            if ((total.applied ?: 0) > 0) AppRefreshBus.notifyDataChanged()
        }
    }

    private companion object {
        const val INITIAL_DELAY_MS = 3_000L
        const val PERIODIC_INTERVAL_MS = 300_000L
    }
}
