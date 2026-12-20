package com.example.healtapp.di

import com.example.healtapp.data.network.interceptor.AuthInterceptor
import com.example.healtapp.data.network.interceptor.DynamicBaseUrlInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ExternalNetworkModuleTest {

    @Test
    fun openFoodFacts_usesFixedBaseUrlWithoutHealthAppInterceptors() {
        val client = NetworkModule.provideExternalHttpClient()
        val retrofit = NetworkModule.provideOpenFoodFactsRetrofit(client)

        assertEquals("https://world.openfoodfacts.org/", retrofit.baseUrl().toString())
        assertFalse(client.interceptors.any { it is DynamicBaseUrlInterceptor })
        assertFalse(client.interceptors.any { it is AuthInterceptor })
    }
}
