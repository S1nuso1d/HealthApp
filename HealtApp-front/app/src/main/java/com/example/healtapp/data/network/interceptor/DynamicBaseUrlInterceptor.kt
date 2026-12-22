package com.example.healtapp.data.network.interceptor

import com.example.healtapp.BuildConfig
import com.example.healtapp.data.network.ApiServerConfig
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * Подменяет host/scheme/port запроса на актуальный [ApiServerConfig.baseUrl].
 * Retrofit собирается с фиктивным baseUrl — реальный адрес задаётся в настройках.
 */
data class RefreshOrigin(val baseUrl: String)

@Singleton
class DynamicBaseUrlInterceptor @Inject constructor(
    private val serverConfig: ApiServerConfig,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val original = request.url
        // Explicit URLs (avatars and catalog artwork) must never be silently rewritten.
        if (original.scheme != "http" || original.host != "127.0.0.1" || original.port != 80) {
            if (!original.isHttps && (!BuildConfig.ALLOW_CLEARTEXT ||
                    !ApiServerConfig.isCleartextDevelopmentHost(original.host))) {
                throw IOException("Unencrypted request blocked outside local development")
            }
            return chain.proceed(request)
        }
        val configured = runBlocking(Dispatchers.IO) { serverConfig.networkBaseUrl() }.toHttpUrl()
        val expected = request.tag(RefreshOrigin::class.java)
        if (expected != null && configured.toString() != expected.baseUrl) {
            throw IOException("The server changed before session refresh")
        }

        val newUrl = original.newBuilder()
            .scheme(configured.scheme)
            .host(configured.host)
            .port(configured.port)
            .build()

        return chain.proceed(
            request.newBuilder().url(newUrl).build(),
        )
    }
}
