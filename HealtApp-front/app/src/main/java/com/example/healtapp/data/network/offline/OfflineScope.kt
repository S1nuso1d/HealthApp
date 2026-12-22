package com.example.healtapp.data.network.offline

import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.preferences.TokenStorage
import javax.inject.Inject
import javax.inject.Singleton

data class OfflineScope(val origin: String, val userId: Int)

internal fun canReplayOffline(record: OfflineScope?, session: OfflineScope?): Boolean =
    record != null && session != null && record == session

@Singleton
class OfflineReplayGate @Inject constructor(
    private val endpoint: ApiServerConfig,
    private val tokens: TokenStorage,
) {
    suspend fun currentScope(): OfflineScope? {
        val origin = try { endpoint.networkBaseUrl() } catch (_: java.io.IOException) { return null }
        return tokens.offlineScope()?.takeIf { it.origin == origin }
    }

    suspend fun <T> withScope(block: suspend (OfflineScope) -> T): T? =
        endpoint.withSessionLock {
            currentScope()?.let { block(it) }
        }
}
