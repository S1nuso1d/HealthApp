package com.example.healtapp.data.network.interceptor

import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.dto.auth.RefreshTokenRequestDto
import com.example.healtapp.data.network.dto.auth.TokenResponseDto
import com.example.healtapp.data.network.auth.TokenProvider
import com.example.healtapp.data.preferences.TokenStorage
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class TokenAuthenticator @Inject constructor(
    private val tokenProvider: TokenProvider,
    private val tokenStorage: TokenStorage,
) : Authenticator {

    // Refresh must not use the main client's Authenticator/dispatcher. Otherwise
    // concurrent 401 responses can occupy all dispatcher threads and deadlock.
    private val refreshClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        // Never refresh a refresh request, and never retry indefinitely.
        if (response.request.url.encodedPath.endsWith("/auth/refresh")) return null
        if (responseCount(response) >= 2) return null

        val currentToken = tokenProvider.getToken()
        if (currentToken.isNullOrBlank()) return null

        val requestToken = response.request.header("Authorization")
            ?.removePrefix("Bearer ")

        // Another request may already have completed refresh while this one waited.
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
            // Use the host/scheme of the request that actually failed. This respects
            // the active debug server override without routing refresh through Retrofit.
            val refreshUrl = response.request.url.newBuilder()
                .encodedPath("/auth/refresh")
                .query(null)
                .build()

            val body = gson.toJson(
                RefreshTokenRequestDto(refresh_token = refreshToken)
            ).toRequestBody("application/json; charset=utf-8".toMediaType())

            val refreshRequest = Request.Builder()
                .url(refreshUrl)
                .post(body)
                .build()

            val tokenResponse = refreshClient.newCall(refreshRequest).execute().use { refreshResponse ->
                if (refreshResponse.code == 401) {
                    notifySessionExpired()
                    return null
                }
                if (!refreshResponse.isSuccessful) {
                    // Network/server/transient HTTP errors must not erase the session.
                    return null
                }
                val responseBody = refreshResponse.body?.string() ?: return null
                gson.fromJson(responseBody, TokenResponseDto::class.java)
            }

            if (tokenResponse.access_token.isBlank()) return null

            // Some backends may omit refresh_token when it has not rotated.
            // In that case retain the current refresh token instead of losing the session.
            val nextRefreshToken = tokenResponse.refresh_token
                ?.takeIf { it.isNotBlank() }
                ?: refreshToken

            runBlocking(Dispatchers.IO) {
                tokenStorage.saveTokens(tokenResponse.access_token, nextRefreshToken)
            }
            // Invalidate both cached values only after the new pair is persisted.
            // The next read falls back to DataStore and cannot reuse stale credentials.
            tokenProvider.clearCachedToken()

            response.request.newBuilder()
                .header("Authorization", "Bearer ${tokenResponse.access_token}")
                .build()
        } catch (e: Exception) {
            // Timeouts, offline state, parsing errors and 5xx must not log the user out.
            null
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

    private fun notifySessionExpired() {
        tokenProvider.clearCachedToken()
        runBlocking(Dispatchers.IO) {
            tokenStorage.clearToken()
        }
        AppRefreshBus.notifySessionExpired()
    }
}
