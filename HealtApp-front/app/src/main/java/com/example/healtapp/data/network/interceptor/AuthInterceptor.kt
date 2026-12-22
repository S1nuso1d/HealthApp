package com.example.healtapp.data.network.interceptor

import com.example.healtapp.BuildConfig
import com.example.healtapp.data.network.ApiServerConfig
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.IOException
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.preferences.TokenStorage
import okhttp3.Interceptor
import okhttp3.Response

internal fun sameServerOrigin(url: HttpUrl, backend: HttpUrl): Boolean =
    url.scheme == backend.scheme && url.host == backend.host && url.port == backend.port

class AuthInterceptor(
    private val tokenStorage: TokenStorage,
    private val serverConfig: ApiServerConfig,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val url = chain.request().url
        val backend = try {
            runBlocking(Dispatchers.IO) { serverConfig.networkBaseUrl() }.toHttpUrl()
        } catch (_: IOException) {
            return chain.proceed(chain.request())
        }
        if (!sameServerOrigin(url, backend)) {
            return chain.proceed(chain.request())
        }
        val token = runBlocking(Dispatchers.IO) {
            val origin = backend.toString()
            if (tokenStorage.offlineScope()?.let { it.origin != origin } == true) {
                throw IOException("Сессия относится к другому серверу. Войдите заново.")
            }
            tokenStorage.readSessionTokens(origin).first
        }
            .takeIf { serverConfig.baseUrl() == backend.toString() }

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