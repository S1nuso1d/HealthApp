package com.example.healtapp.data.preferences

import com.example.healtapp.core.security.SecureText
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.example.healtapp.data.healthconnect.HealthConnectAccount
import com.example.healtapp.data.healthconnect.HealthConnectConsentState
import java.util.UUID
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.healtapp.core.common.JwtUserId
import com.example.healtapp.data.network.offline.OfflineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "auth_prefs")

class TokenStorage(
    private val context: Context
) {
    companion object {
        private val TOKEN_KEY = stringPreferencesKey("token")
        private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
        private val USER_ID_KEY = stringPreferencesKey("user_id")
        private val SESSION_ORIGIN_KEY = stringPreferencesKey("session_origin")
        private val HEALTH_SESSION_KEY = stringPreferencesKey("health_connect_session_v1")
        private val HEALTH_GRANT_KEY = stringPreferencesKey("health_connect_opt_in_v1")
    }

    suspend fun saveTokens(accessToken: String, refreshToken: String?, origin: String) {
        context.dataStore.edit { prefs ->
            prefs[TOKEN_KEY] = SecureText.encrypt(accessToken)
            prefs[SESSION_ORIGIN_KEY] = origin
            prefs[HEALTH_SESSION_KEY] = UUID.randomUUID().toString()
            prefs.remove(HEALTH_GRANT_KEY)
            if (refreshToken != null) {
                prefs[REFRESH_TOKEN_KEY] = SecureText.encrypt(refreshToken)
            } else {
                prefs.remove(REFRESH_TOKEN_KEY)
            }
            JwtUserId.fromAccessToken(accessToken)?.let { id ->
                prefs[USER_ID_KEY] = id.toString()
            }
        }
    }

    suspend fun replaceTokensIfCurrent(expectedRefresh: String, access: String, refresh: String?): Boolean {
        var replaced = false
        context.dataStore.edit { prefs ->
            val current = prefs[REFRESH_TOKEN_KEY]?.let { SecureText.decrypt(it) }
            if (current != expectedRefresh) return@edit
            val previousOwner = JwtUserId.fromAccessToken(prefs[TOKEN_KEY]?.let { SecureText.decrypt(it) })
            if (previousOwner != JwtUserId.fromAccessToken(access)) {
                prefs[HEALTH_SESSION_KEY] = UUID.randomUUID().toString()
                prefs.remove(HEALTH_GRANT_KEY)
            }
            prefs[TOKEN_KEY] = SecureText.encrypt(access)
            if (refresh == null) prefs.remove(REFRESH_TOKEN_KEY)
            else prefs[REFRESH_TOKEN_KEY] = SecureText.encrypt(refresh)
            replaced = true
        }
        return replaced
    }

    suspend fun offlineScope(): OfflineScope? {
        val prefs = context.dataStore.data.first()
        val origin = prefs[SESSION_ORIGIN_KEY] ?: return null
        val token = prefs[TOKEN_KEY]?.let { SecureText.decrypt(it) } ?: return null
        val owner = JwtUserId.fromAccessToken(token) ?: return null
        return OfflineScope(origin, owner)
    }

    suspend fun readSessionTokens(expectedOrigin: String): Pair<String?, String?> {
        val prefs = context.dataStore.data.first()
        // Preserve pre-upgrade online sessions on the existing configured endpoint.
        // An explicitly recorded origin, however, can never follow a changed default.
        if (prefs[SESSION_ORIGIN_KEY]?.let { it != expectedOrigin } == true) return null to null
        return prefs[TOKEN_KEY]?.let { SecureText.decrypt(it) } to
            prefs[REFRESH_TOKEN_KEY]?.let { SecureText.decrypt(it) }
    }

    suspend fun clearTokensIfCurrent(access: String, refresh: String?): Boolean {
        var cleared = false
        context.dataStore.edit { prefs ->
            if (prefs[TOKEN_KEY]?.let { SecureText.decrypt(it) } != access ||
                prefs[REFRESH_TOKEN_KEY]?.let { SecureText.decrypt(it) } != refresh) return@edit
            prefs.remove(TOKEN_KEY)
            prefs.remove(REFRESH_TOKEN_KEY)
            prefs.remove(USER_ID_KEY)
            prefs.remove(SESSION_ORIGIN_KEY)
            prefs.remove(HEALTH_SESSION_KEY)
            prefs.remove(HEALTH_GRANT_KEY)
            cleared = true
        }
        return cleared
    }

    private fun consentFrom(prefs: Preferences): HealthConnectConsentState {
        val origin = prefs[SESSION_ORIGIN_KEY] ?: return HealthConnectConsentState(null)
        val token = prefs[TOKEN_KEY]?.let { SecureText.decrypt(it) }
        val owner = JwtUserId.fromAccessToken(token) ?: return HealthConnectConsentState(null)
        return HealthConnectConsentState(
            HealthConnectAccount(OfflineScope(origin, owner), prefs[HEALTH_SESSION_KEY]),
            prefs[HEALTH_GRANT_KEY],
        )
    }

    internal fun healthConnectConsentFlow(): Flow<HealthConnectConsentState> =
        context.dataStore.data.map(::consentFrom)

    internal suspend fun healthConnectConsent(): HealthConnectConsentState =
        consentFrom(context.dataStore.data.first())

    internal suspend fun setHealthConnectConsent(
        expected: HealthConnectAccount,
        origin: String,
        enabled: Boolean,
    ): Boolean {
        var changed = false
        context.dataStore.edit { prefs ->
            if (!consentFrom(prefs).canChange(expected, origin)) return@edit
            if (enabled) prefs[HEALTH_GRANT_KEY] = UUID.randomUUID().toString()
            else prefs.remove(HEALTH_GRANT_KEY)
            changed = true
        }
        return changed
    }

    suspend fun saveToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[HEALTH_SESSION_KEY] = UUID.randomUUID().toString()
            prefs.remove(HEALTH_GRANT_KEY)
            prefs[TOKEN_KEY] = SecureText.encrypt(token)
            JwtUserId.fromAccessToken(token)?.let { id ->
                prefs[USER_ID_KEY] = id.toString()
            }
        }
    }

    fun tokenFlow(): Flow<String?> {
        return context.dataStore.data.map { prefs -> prefs[TOKEN_KEY]?.let { SecureText.decrypt(it) }?.takeIf { it.isNotEmpty() } }
    }

    fun refreshTokenFlow(): Flow<String?> {
        return context.dataStore.data.map { prefs -> prefs[REFRESH_TOKEN_KEY]?.let { SecureText.decrypt(it) }?.takeIf { it.isNotEmpty() } }
    }

    suspend fun getToken(): String? {
        return tokenFlow().first()
    }

    suspend fun getRefreshToken(): String? {
        return refreshTokenFlow().first()
    }

    suspend fun getUserId(): Int? =
        context.dataStore.data.first()[USER_ID_KEY]?.toIntOrNull()
            ?: JwtUserId.fromAccessToken(getToken())

    suspend fun setUserId(userId: Int) {
        context.dataStore.edit { prefs ->
            prefs[USER_ID_KEY] = userId.toString()
        }
    }

    suspend fun clearToken() {
        context.dataStore.edit { prefs ->
            prefs.remove(TOKEN_KEY)
            prefs.remove(REFRESH_TOKEN_KEY)
            prefs.remove(USER_ID_KEY)
            prefs.remove(SESSION_ORIGIN_KEY)
            prefs.remove(HEALTH_SESSION_KEY)
            prefs.remove(HEALTH_GRANT_KEY)
        }
    }
}
