package com.example.healtapp.data.network.interceptor

import com.example.healtapp.BuildConfig
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.auth.TokenProvider
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenProvider: TokenProvider,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val path = original.url.encodedPath

        // Login and refresh are public endpoints: never send an old access token.
        val isPublicAuthEndpoint =
            path.endsWith("/auth/login") || path.endsWith("/auth/refresh")

        val request = original.newBuilder().apply {
            // Keep v13 application-version headers on every API request.
            header("X-App-Version-Code", BuildConfig.VERSION_CODE.toString())
            header("X-App-Platform", "android")

            if (isPublicAuthEndpoint) {
                removeHeader("Authorization")
            } else {
                val token = tokenProvider.getToken()
                if (!token.isNullOrBlank()) {
                    header("Authorization", "Bearer $token")
                } else {
                    removeHeader("Authorization")
                }
            }
        }.build()

        val response = chain.proceed(request)
        if (response.code == 426) {
            AppRefreshBus.notifyUpdateRequired()
        }
        return response
    }
}
