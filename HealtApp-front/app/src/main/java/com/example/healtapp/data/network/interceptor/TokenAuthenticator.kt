package com.example.healtapp.data.network.interceptor

import com.example.healtapp.core.common.AppRefreshBus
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
import retrofit2.HttpException
import javax.inject.Inject

class TokenAuthenticator @Inject constructor(
    private val tokenProvider: TokenProvider,
    private val tokenStorage: TokenStorage,
    private val authApiProvider: Lazy<AuthApi>
) : Authenticator {

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        // Never try to refresh a refresh request. Otherwise a 401 from /auth/refresh
        // can recursively invoke this authenticator.
        if (response.request.url.encodedPath.endsWith("/auth/refresh")) {
            return null
        }

        val currentToken = tokenProvider.getToken()
        if (currentToken.isNullOrBlank()) {
            return null
        }

        val requestToken = response.request.header("Authorization")
            ?.removePrefix("Bearer ")

        // Another request may already have refreshed the access token.
        if (requestToken != currentToken) {
            return response.request.newBuilder()
                .header("Authorization", "Bearer $currentToken")
                .build()
        }

        val refreshToken = tokenProvider.getRefreshToken()
        if (refreshToken.isNullOrBlank()) {
            notifySessionExpired()
            return null
        }

        return try {
            val tokenResponse = runBlocking(Dispatchers.IO) {
                authApiProvider.get().refreshToken(
                    RefreshTokenRequestDto(refresh_token = refreshToken)
                )
            }

            val newRefreshToken = tokenResponse.refresh_token
                ?: run {
                    notifySessionExpired()
                    return null
                }

            runBlocking(Dispatchers.IO) {
                tokenStorage.saveTokens(tokenResponse.access_token, newRefreshToken)
            }

            response.request.newBuilder()
                .header("Authorization", "Bearer ${tokenResponse.access_token}")
                .build()
        } catch (e: HttpException) {
            // A rejected refresh token means the session is no longer valid.
            // Other HTTP errors (rate limit/server errors) must not erase local tokens.
            if (e.code() == 401) {
                notifySessionExpired()
            }
            null
        } catch (e: Exception) {
            // Network, timeout, parsing and other transient failures must not log
            // the user out or destroy the refresh token.
            null
        }
    }

    private fun notifySessionExpired() {
        tokenProvider.clearCachedToken()
        runBlocking(Dispatchers.IO) {
            tokenStorage.clearToken()
        }
        AppRefreshBus.notifySessionExpired()
    }
}
