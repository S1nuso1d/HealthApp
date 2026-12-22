package com.example.healtapp.data.network

import com.example.healtapp.data.network.interceptor.sameServerOrigin
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiServerConfigNormalizeTest {

    @Test
    fun addsTrailingSlash() {
        val url = ApiServerConfig.normalizeBaseUrl("https://api.example.com")
        assertEquals("https://api.example.com/", url)
    }

    @Test
    fun keepsExistingSlash() {
        val url = ApiServerConfig.normalizeBaseUrl("https://api.example.com/")
        assertEquals("https://api.example.com/", url)
    }

    @Test
    fun trimsWhitespace() {
        val url = ApiServerConfig.normalizeBaseUrl("  https://api.example.com  ")
        assertEquals("https://api.example.com/", url)
    }

    @Test
    fun rejectsBlankByFallingBackToBuildConfig() {
        val url = ApiServerConfig.normalizeBaseUrl("   ")
        assertTrue(url.endsWith("/"))
        assertTrue(url.startsWith("http"))
    }
    @Test
    fun acceptsPrivateLanAndUsb() {
        assertEquals("http://192.168.1.10:8001/", ApiServerConfig.normalizeBaseUrl("192.168.1.10:8001"))
        assertEquals("http://127.0.0.1:8001/", ApiServerConfig.normalizeBaseUrl("http://127.0.0.1:8001/"))
    }

    @Test
    fun rejectsPublicHttpAndUnsupportedBaseComponents() {
        for (invalid in listOf(
            "http://example.com/",
            "https://user:pass@example.com/",
            "https://example.com/api",
            "https://example.com/?token=x",
            "https://example.com/#fragment",
        )) {
            assertTrue("Should reject: $invalid", runCatching { ApiServerConfig.normalizeBaseUrl(invalid) }.isFailure)
        }
    }

    @Test
    fun usesHttpsByDefaultForNonLanHosts() {
        assertEquals("https://example.com/", ApiServerConfig.normalizeBaseUrl("example.com"))
    }

    @Test
    fun credentialsMustStayOnTheExactOrigin() {
        val configured = "https://api.example.com/".toHttpUrl()
        assertTrue(sameServerOrigin("https://api.example.com:443/avatar/1".toHttpUrl(), configured))
        assertFalse(sameServerOrigin("http://api.example.com/".toHttpUrl(), configured))
        assertFalse(sameServerOrigin("https://api.example.com:8443/".toHttpUrl(), configured))
        assertFalse(sameServerOrigin("https://api.example.com.invalid/".toHttpUrl(), configured))
        assertFalse(sameServerOrigin("https://world.openfoodfacts.org/".toHttpUrl(), configured))
    }
}
