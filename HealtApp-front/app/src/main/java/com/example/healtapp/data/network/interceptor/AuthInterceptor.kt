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
        val token = tokenProvider.getToken()

        val request = chain.request().newBuilder().apply {
            // Сервер по этой версии решает, не пора ли требовать обновление (ответ 426)
            addHeader("X-App-Version-Code", BuildConfig.VERSION_CODE.toString())
            addHeader("X-App-Platform", "android")
            if (!token.isNullOrBlank()) {
                addHeader("Authorization", "Bearer $token")
            }
        }.build()

        val response = chain.proceed(request)
        if (response.code == 426) {
            AppRefreshBus.notifyUpdateRequired()
        }
        return response
    }
}