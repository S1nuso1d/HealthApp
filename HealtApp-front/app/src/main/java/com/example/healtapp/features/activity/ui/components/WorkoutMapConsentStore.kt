package com.example.healtapp.features.activity.ui.components

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.preferences.TokenStorage
import java.io.IOException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.workoutMapStore by preferencesDataStore(name = "workout_map_consent")
private val originKey = stringPreferencesKey("origin")
private val ownerKey = intPreferencesKey("owner")
private val sessionKey = stringPreferencesKey("login_generation")
private val enabledKey = booleanPreferencesKey("openfreemap_enabled")

internal data class WorkoutMapConsentScope(val origin: String, val ownerId: Int, val generation: String)
internal data class WorkoutMapDecision(val scope: WorkoutMapConsentScope, val enabled: Boolean)
internal data class WorkoutMapConsentState(
    val ready: Boolean = false,
    val scope: WorkoutMapConsentScope? = null,
    val enabled: Boolean? = null,
)

internal fun workoutMapDecision(
    current: WorkoutMapConsentScope?,
    saved: WorkoutMapDecision?,
    revoked: WorkoutMapConsentScope? = null,
): Boolean? = when {
    current == null -> null
    revoked == current -> false
    saved?.scope == current -> saved.enabled
    else -> null
}

internal class WorkoutMapConsentStore(context: Context, private val tokens: TokenStorage, private val api: ApiServerConfig) {
    private val store = context.applicationContext.workoutMapStore

    private suspend fun currentScope(): WorkoutMapConsentScope? =
        scopeOf(tokens.healthConnectConsent().account)

    private suspend fun scopeOf(account: com.example.healtapp.data.healthconnect.HealthConnectAccount?): WorkoutMapConsentScope? {
        // Only reuse the existing login-generation identity; the Health Connect grant is unrelated.
        account ?: return null
        val generation = account.sessionId?.takeIf(String::isNotBlank) ?: return null
        val origin = api.networkBaseUrl()
        if (account.scope.origin != origin || account.scope.userId <= 0) return null
        return WorkoutMapConsentScope(origin, account.scope.userId, generation)
    }

    val state = combine(
        tokens.healthConnectConsentFlow().map { scopeOf(it.account) }.distinctUntilChanged(),
        store.data.map { prefs ->
            val origin = prefs[originKey] ?: return@map null
            val owner = prefs[ownerKey] ?: return@map null
            val session = prefs[sessionKey] ?: return@map null
            val enabled = prefs[enabledKey] ?: return@map null
            WorkoutMapDecision(WorkoutMapConsentScope(origin, owner, session), enabled)
        },
        revokedInProcess,
    ) { scope, saved, revoked ->
        WorkoutMapConsentState(true, scope, workoutMapDecision(scope, saved, revoked))
    }.catch { error ->
        if (error !is IOException) throw error
        emit(WorkoutMapConsentState(ready = true))
    }.distinctUntilChanged()

    fun suppressRevokedDecision(scope: WorkoutMapConsentScope?) {
        if (scope != null) revokedInProcess.value = scope
    }

    suspend fun save(scope: WorkoutMapConsentScope, enabled: Boolean): Boolean = withContext(NonCancellable) {
        try {
            api.withSessionLock {
                if (currentScope() != scope) return@withSessionLock false
                store.edit { prefs ->
                    prefs[originKey] = scope.origin
                    prefs[ownerKey] = scope.ownerId
                    prefs[sessionKey] = scope.generation
                    prefs[enabledKey] = enabled
                }
                if (enabled && revokedInProcess.value == scope) revokedInProcess.value = null
                true
            }
        } catch (_: IOException) {
            false
        }
    }

    private companion object {
        // Failed disk writes remain safely off for this login in the live process.
        private val revokedInProcess = MutableStateFlow<WorkoutMapConsentScope?>(null)
    }
}
