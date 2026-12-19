package com.example.healtapp.data.network.interceptor

import com.example.healtapp.data.network.auth.TokenProvider
import okhttp3.Interceptor
import okhttp3.Response

class AuthInterceptor(
    private val tokenProvider: TokenProvider,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath

        // Public authentication endpoints must not receive a stale access token.
        if (path.endsWith("/auth/login") || path.endsWith("/auth/refresh")) {
            return chain.proceed(
                request.newBuilder()
                    .removeHeader("Authorization")
                    .build()
            )
        }

        val token = tokenProvider.getToken()
        val authenticatedRequest = request.newBuilder().apply {
            if (!token.isNullOrBlank()) {
                header("Authorization", "Bearer $token")
            } else {
                removeHeader("Authorization")
            }
        }.build()

        return chain.proceed(authenticatedRequest)
    }
}
