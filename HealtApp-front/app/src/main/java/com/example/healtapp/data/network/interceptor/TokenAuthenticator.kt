package com.example.healtapp.data.network.interceptor

import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.ApiServerConfig
import com.example.healtapp.data.network.api.AuthApi
import com.example.healtapp.data.network.auth.TokenProvider
import com.example.healtapp.data.network.dto.auth.RefreshTokenRequestDto
import com.example.healtapp.data.preferences.TokenStorage
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject

class TokenAuthenticator @Inject constructor(
    private val tokenProvider: TokenProvider,
    private val tokenStorage: TokenStorage,
    private val authApiProvider: Lazy<AuthApi>,
    private val serverConfig: ApiServerConfig,
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // Уже пробовали обновить токен для этого запроса и снова 401 — не зацикливаемся
        if (responseCount(response) >= 2) return null

        // Check if the request already failed with the *same* token we currently have.
        // If it failed with a different token, another thread might have already refreshed it.
        val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ") ?: return null
        val origin = response.request.url.newBuilder()
            .encodedPath("/").query(null).fragment(null).build().toString()
        if (origin != serverConfig.baseUrl()) return null
        // No recursive refresh of the refresh call itself.
        if (response.request.tag(RefreshOrigin::class.java) != null) return null
        
        synchronized(this) {
            val (storedAccess, refreshToken) = runBlocking(Dispatchers.IO) { tokenStorage.readSessionTokens(origin) }
            val newToken = storedAccess?.takeIf(String::isNotBlank) ?: return null
            if (origin != serverConfig.baseUrl()) return null
            if (requestToken != newToken) {
                // Token was already refreshed by another thread
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
            }

            // Need to actually perform refresh
            if (refreshToken.isNullOrBlank()) {
                notifySessionExpiredOnce(newToken, refreshToken)
                return null
            }

            return try {
                val authApi = authApiProvider.get()
                val tokenResponse = runBlocking(Dispatchers.IO) {
                    authApi.refreshToken(RefreshTokenRequestDto(refresh_token = refreshToken), RefreshOrigin(origin))
                }

                val saved = runBlocking(Dispatchers.IO) {
                    if (origin != serverConfig.baseUrl()) false else tokenStorage.replaceTokensIfCurrent(
                        refreshToken, tokenResponse.access_token, tokenResponse.refresh_token,
                    )
                }
                if (!saved) return null
                
                // Clear cached token so it will be fetched from storage or updated
                // The DataStoreTokenProvider automatically updates its var token when storage changes,
                // but just to be sure
                
                response.request.newBuilder()
                    .header("Authorization", "Bearer ${tokenResponse.access_token}")
                    .build()
            } catch (e: retrofit2.HttpException) {
                // Сервер отверг refresh-токен — сессия действительно закончилась
                if ((e.code() == 400 || e.code() == 401) && origin == serverConfig.baseUrl()) {
                    notifySessionExpiredOnce(newToken, refreshToken)
                }
                null
            } catch (e: Exception) {
                // Нет сети, таймаут, 5xx: разлогинивать нельзя — это временный сбой,
                // запрос просто не будет повторён
                null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }

    private fun notifySessionExpiredOnce(access: String, refresh: String?) {
        val cleared = runBlocking(Dispatchers.IO) { tokenStorage.clearTokensIfCurrent(access, refresh) }
        if (cleared) {
            tokenProvider.clearCachedToken()
            AppRefreshBus.notifySessionExpired()
        }
    }
}
