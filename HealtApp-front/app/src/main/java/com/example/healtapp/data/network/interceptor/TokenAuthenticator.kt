package com.example.healtapp.data.network.interceptor

import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.api.AuthApi
import com.example.healtapp.data.network.auth.TokenProvider
import com.example.healtapp.data.network.dto.auth.RefreshTokenRequestDto
import com.example.healtapp.data.network.dto.auth.TokenResponseDto
import com.example.healtapp.data.preferences.TokenStorage
import com.google.gson.Gson
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject

class TokenAuthenticator @Inject constructor(
    private val tokenProvider: TokenProvider,
    private val tokenStorage: TokenStorage,
    @Suppress("UNUSED_PARAMETER") authApiProvider: Lazy<AuthApi>
) : Authenticator {

    // A separate client is essential: refresh must not pass through the normal
    // Authenticator/dispatcher, otherwise concurrent 401 responses can deadlock
    // while all normal OkHttp dispatcher threads wait for the refresh call.
    private val refreshClient = OkHttpClient.Builder()
        .connectTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .callTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private val gson = Gson()

    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        // Never try to refresh a refresh request.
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
                    return null
                }
                val responseBody = refreshResponse.body?.string()
                    ?: return null
                gson.fromJson(responseBody, TokenResponseDto::class.java)
            }

            val newRefreshToken = tokenResponse.refresh_token
            if (newRefreshToken.isNullOrBlank() || tokenResponse.access_token.isBlank()) {
                notifySessionExpired()
                return null
            }

            runBlocking(Dispatchers.IO) {
                tokenStorage.saveTokens(tokenResponse.access_token, newRefreshToken)
            }
            // Drop both cached values so the next request reads the newly persisted pair.
            tokenProvider.clearCachedToken()

            response.request.newBuilder()
                .header("Authorization", "Bearer ${tokenResponse.access_token}")
                .build()
        } catch (e: Exception) {
            // Network, timeout, parsing and server failures must not erase tokens.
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
