package com.petpulse.tracker

import com.petpulse.tracker.core.network.api.AccountSession
import com.petpulse.tracker.core.network.api.ApiErrorCodes
import com.petpulse.tracker.core.network.api.ApiErrorParser
import com.petpulse.tracker.core.network.api.ServerUrlNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorParserTest {

    @Test
    fun `parses PREMIUM_REQUIRED error payload`() {
        val err = ApiErrorParser.parse(
            403,
            """{"code":"PREMIUM_REQUIRED","message":"Функция доступна в Premium-подписке"}"""
        )
        assertEquals(403, err.httpCode)
        assertEquals(ApiErrorCodes.PREMIUM_REQUIRED, err.errorCode)
        assertEquals("Функция доступна в Premium-подписке", err.message)
        assertTrue(err.isPremiumRequired)
    }

    @Test
    fun `parses AI_QUOTA_EXCEEDED error payload`() {
        val err = ApiErrorParser.parse(
            429,
            """{"code":"AI_QUOTA_EXCEEDED","message":"Лимит исчерпан"}"""
        )
        assertEquals(429, err.httpCode)
        assertEquals(ApiErrorCodes.AI_QUOTA_EXCEEDED, err.errorCode)
        assertTrue(err.isAiQuotaExceeded)
    }

    @Test
    fun `parses AI_NOT_CONFIGURED error payload`() {
        val err = ApiErrorParser.parse(
            503,
            """{"code":"AI_NOT_CONFIGURED","message":"Нет ключа"}"""
        )
        assertEquals(503, err.httpCode)
        assertEquals(ApiErrorCodes.AI_NOT_CONFIGURED, err.errorCode)
        assertTrue(err.isAiNotConfigured)
    }

    @Test
    fun `parses TOKEN_REVOKED error payload`() {
        val err = ApiErrorParser.parse(
            401,
            """{"code":"TOKEN_REVOKED","message":"Токен отозван"}"""
        )
        assertEquals(401, err.httpCode)
        assertEquals(ApiErrorCodes.TOKEN_REVOKED, err.errorCode)
        assertTrue(err.isTokenRevoked)
    }

    @Test
    fun `falls back gracefully when error body is not JSON`() {
        val err = ApiErrorParser.parse(403, "<html>Forbidden</html>")
        assertEquals(ApiErrorCodes.PREMIUM_REQUIRED, err.errorCode)
        assertTrue(err.isPremiumRequired)
    }

    @Test
    fun `normalizes valid URLs and rejects invalid ones`() {
        assertEquals("https://petpulse.example.com", ServerUrlNormalizer.normalize("  https://petpulse.example.com///  "))
        assertEquals("http://192.168.1.10:8085", ServerUrlNormalizer.normalize("http://192.168.1.10:8085/"))
        assertEquals(
            "https://rvha-home.duckdns.org:8443/petpulse",
            ServerUrlNormalizer.normalize("  https://rvha-home.duckdns.org:8443/petpulse///  ")
        )
        assertNull(ServerUrlNormalizer.normalize(""))
        assertNull(ServerUrlNormalizer.normalize("petpulse.example.com"))
        assertNull(ServerUrlNormalizer.normalize("ftp://petpulse.example.com"))
        assertNull(ServerUrlNormalizer.normalize("https://"))
    }

    @Test
    fun `distinguishes AI_PROVIDER_OVERLOADED from AI_NOT_CONFIGURED on 503`() {
        val overloaded = ApiErrorParser.parse(
            503,
            """{"code":"AI_PROVIDER_OVERLOADED","message":"ИИ-сервис временно перегружен"}"""
        )
        assertEquals(ApiErrorCodes.AI_PROVIDER_OVERLOADED, overloaded.errorCode)
        assertEquals(false, overloaded.isAiNotConfigured)

        val fallback503 = ApiErrorParser.parse(503, "Service Unavailable")
        assertEquals(ApiErrorCodes.AI_PROVIDER_OVERLOADED, fallback503.errorCode)
        assertTrue(fallback503.message.contains("перегружен", ignoreCase = true))

        val notConfigured = ApiErrorParser.parse(
            503,
            """{"code":"AI_NOT_CONFIGURED","message":"Нет ключа"}"""
        )
        assertTrue(notConfigured.isAiNotConfigured)
    }

    @Test
    fun `default account session uses preset server URL with port and path`() {
        val defaultSession = AccountSession()
        assertEquals("https://rvha-home.duckdns.org:8443/petpulse", defaultSession.serverBaseUrl)
        assertEquals(BuildConfig.DEFAULT_API_BASE_URL, defaultSession.serverBaseUrl)
        assertTrue(defaultSession.hasValidServerUrl)
        assertEquals(
            "https://rvha-home.duckdns.org:8443/petpulse",
            ServerUrlNormalizer.normalize(defaultSession.serverBaseUrl)
        )
    }

    @Test
    fun `distinguishes permanently invalid refresh errors from transient 401`() {
        val generic401 = ApiErrorParser.parse(401, "Unauthorized")
        assertEquals(false, generic401.isPermanentlyInvalidRefresh)

        val revoked = ApiErrorParser.parse(401, """{"code":"TOKEN_REVOKED","message":"Отозван"}""")
        assertTrue(revoked.isPermanentlyInvalidRefresh)

        val invalidRefresh = ApiErrorParser.parse(401, """{"code":"INVALID_REFRESH_TOKEN","message":"Не найден"}""")
        assertTrue(invalidRefresh.isPermanentlyInvalidRefresh)

        val userNotFound = ApiErrorParser.parse(401, """{"code":"USER_NOT_FOUND","message":"Не найден"}""")
        assertTrue(userNotFound.isPermanentlyInvalidRefresh)

        val blocked = ApiErrorParser.parse(403, """{"code":"USER_BLOCKED","message":"Заблокирован"}""")
        assertTrue(blocked.isPermanentlyInvalidRefresh)

        val expired = ApiErrorParser.parse(401, """{"code":"TOKEN_EXPIRED","message":"Истёк"}""")
        assertTrue(expired.isPermanentlyInvalidRefresh)
    }
}
