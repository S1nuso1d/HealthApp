package com.example.healtapp.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UserFacingMessagesTest {

    @Test
    fun parseFastApiDetail_stringDetail() {
        val body =
            """{"detail":"Этот email уже зарегистрирован. Открой экран входа и войди с этим email и паролем."}"""
        assertEquals(
            "Этот email уже зарегистрирован. Открой экран входа и войди с этим email и паролем.",
            UserFacingMessages.parseFastApiDetail(body),
        )
    }

    @Test
    fun parseFastApiDetail_validationArray() {
        val body =
            """{"detail":[{"loc":["body","email"],"msg":"value is not a valid email address","type":"value_error"}]}"""
        assertEquals(
            "value is not a valid email address",
            UserFacingMessages.parseFastApiDetail(body),
        )
    }

    @Test
    fun parseFastApiDetail_invalidJson_returnsNull() {
        assertNull(UserFacingMessages.parseFastApiDetail("not-json"))
    }

    @Test
    fun fromHttpCode_400_usesServerDetail() {
        val msg = UserFacingMessages.fromHttpCode(
            400,
            "Этот email уже зарегистрирован. Открой экран входа.",
        )
        assertEquals("Этот email уже зарегистрирован. Открой экран входа.", msg)
    }

    @Test
    fun fromHttpCode_400_hidesGenericBadRequest() {
        val msg = UserFacingMessages.fromHttpCode(400, "HTTP 400 Bad Request")
        assertEquals("Не удалось выполнить запрос. Проверьте введённые данные.", msg)
    }
}
