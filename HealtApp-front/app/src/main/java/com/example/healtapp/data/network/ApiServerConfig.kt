package com.example.healtapp.data.network

import com.example.healtapp.BuildConfig
import com.example.healtapp.data.network.auth.ApplicationScope
import com.example.healtapp.data.preferences.ApiServerPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.healtapp.data.network.auth.TokenProvider
import com.example.healtapp.data.preferences.TokenStorage
import com.example.healtapp.data.preferences.PendingSyncStore
import com.example.healtapp.data.network.offline.OfflineActionQueue
import com.example.healtapp.data.network.offline.PendingAiChatStore
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiServerConfig @Inject constructor(
    private val preferences: ApiServerPreferences,
    @ApplicationScope private val applicationScope: CoroutineScope,
    private val tokenStorage: TokenStorage,
    private val tokenProvider: TokenProvider,
    private val pendingSyncStore: PendingSyncStore,
    private val offlineActionQueue: OfflineActionQueue,
    private val pendingAiChatStore: PendingAiChatStore,
) {
    val buildTimeDefault: String = normalizeBaseUrl(BuildConfig.BASE_URL)

    private val activeUrl = AtomicReference(buildTimeDefault)

    private val initialized = CompletableDeferred<Unit>()
    @Volatile private var startupError: IOException? = null
    private val endpointLock = Mutex()

    init {
        applicationScope.launch {
            try {
                if (SERVER_OVERRIDE_ENABLED) {
                    preferences.getOverride()?.let { activeUrl.set(normalizeBaseUrl(it)) }
                }
                initialized.complete(Unit)
            } catch (e: CancellationException) {
                initialized.cancel(e)
                throw e
            } catch (e: Exception) {
                startupError = IOException("Не удалось загрузить сохранённый адрес сервера", e)
                initialized.complete(Unit)
            }
        }
    }

    suspend fun networkBaseUrl(): String {
        initialized.await()
        startupError?.let { throw it }
        return activeUrl.get()
    }

    suspend fun <T> withSessionLock(action: suspend () -> T): T = endpointLock.withLock { action() }

    suspend fun <T> withStableEndpoint(action: suspend () -> T): T = withSessionLock {
        networkBaseUrl()
        action()
    }

    fun baseUrl(): String = activeUrl.get()

    fun webSocketBase(): String = baseUrl()
        .trimEnd('/')
        .replaceFirst("https://", "wss://")
        .replaceFirst("http://", "ws://")

    fun avatarBase(): String = baseUrl().trimEnd('/')

    fun isServerOverrideEnabled(): Boolean = SERVER_OVERRIDE_ENABLED

    suspend fun applyOverride(raw: String?) = endpointLock.withLock {
        check(SERVER_OVERRIDE_ENABLED) { "Смена сервера доступна только в сборке разработки" }
        val override = raw?.trim()?.takeIf(String::isNotBlank)?.let(::normalizeBaseUrl)
        val candidate = override ?: buildTimeDefault
        val current = runCatching { networkBaseUrl() }.getOrElse {
            if (it is CancellationException) throw it
            null
        }
        if (candidate == current) return@withLock
        check(tokenStorage.getToken() == null && tokenStorage.getRefreshToken() == null) {
            "Выйдите из аккаунта перед сменой сервера"
        }
        check(pendingSyncStore.pendingCount() == 0 &&
            offlineActionQueue.getActions().isEmpty() && pendingAiChatStore.load().isEmpty()) {
            "Сначала отправьте накопленные офлайн-данные на прежний сервер"
        }
        tokenProvider.clearCachedToken()
        preferences.setOverride(override)
        activeUrl.set(candidate)
        startupError = null
    }

    suspend fun clearOverride() = applyOverride(null)

    companion object {
        val SERVER_OVERRIDE_ENABLED: Boolean = BuildConfig.SERVER_OVERRIDE_ENABLED

        internal fun isCleartextDevelopmentHost(host: String): Boolean {
            if (host in setOf("localhost", "::1")) return true
            val parts = host.split('.').map { it.toIntOrNull() }
            if (parts.size != 4 || parts.any { it == null || it !in 0..255 }) return false
            return when (parts[0]) {
                10, 127 -> true
                172 -> (parts[1] ?: -1) in 16..31
                192 -> parts[1] == 168
                else -> false
            }
        }

        fun normalizeBaseUrl(raw: String): String {
            val value = raw.trim().ifEmpty { BuildConfig.BASE_URL }
            val explicitScheme = "://" in value
            val parsed = (if (explicitScheme) value else "https://$value").toHttpUrlOrNull()
                ?: throw IllegalArgumentException("Некорректный URL сервера")
            require('\\' !in value && parsed.username.isEmpty() && parsed.password.isEmpty() &&
                '@' !in value.substringAfter("://", value).substringBefore('/') &&
                parsed.encodedPath == "/" && parsed.query == null && parsed.fragment == null) {
                "Укажите только схему, адрес и порт сервера"
            }
            val local = isCleartextDevelopmentHost(parsed.host)
            val url = if (!explicitScheme && BuildConfig.ALLOW_CLEARTEXT && local) {
                "http://$value".toHttpUrlOrNull() ?: error("Некорректный URL сервера")
            } else parsed
            require(url.isHttps || (BuildConfig.ALLOW_CLEARTEXT && local)) {
                "HTTP доступен только для локального адреса в сборке разработки"
            }
            return url.toString()
        }
    }
}
