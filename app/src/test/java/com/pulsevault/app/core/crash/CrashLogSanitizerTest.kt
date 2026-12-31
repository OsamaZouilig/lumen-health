package com.pulsevault.app.core.crash

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogSanitizerTest {

    @Test
    fun sanitize_redactsSecretsAndPreservesStackTrace() {
        val raw = """
            Android SDK: 37 (17)
            java.lang.IllegalStateException: Request failed
            Authorization: Bearer sk-abc123456789xyz
            Key leaked: AIzaSyDummyTestKey1234567890
            	at com.pulsevault.app.MainActivity.onCreate(MainActivity.kt:20)
        """.trimIndent()

        val sanitized = CrashLogSanitizer.sanitize(raw)

        assertFalse(sanitized.contains("sk-abc123456789xyz"))
        assertFalse(sanitized.contains("AIzaSyDummyTestKey1234567890"))
        assertTrue(sanitized.contains("[REDACTED]"))
        assertTrue(sanitized.contains("Android SDK: 37 (17)"))
        assertTrue(sanitized.contains("MainActivity.onCreate(MainActivity.kt:20)"))
    }

    @Test
    fun sanitize_redactsEmailsUrlsJsonApiKeysAndNumbers() {
        val raw = """
            Error for alice@example.com at https://api.example.com/v1/chat?api_key=secret999
            Payload: {"hr": 72, "steps": 4500} bpm=62.5
            	at com.pulsevault.app.domain.ai.ByokOpenAiProvider.send(ByokOpenAiProvider.kt:42)
        """.trimIndent()

        val sanitized = CrashLogSanitizer.sanitize(raw)

        assertFalse(sanitized.contains("alice@example.com"))
        assertFalse(sanitized.contains("https://api.example.com"))
        assertFalse(sanitized.contains("secret999"))
        assertFalse(sanitized.contains("\"hr\": 72"))
        assertFalse(sanitized.contains("62.5"))
        assertTrue(sanitized.contains("[EMAIL_REDACTED]"))
        assertTrue(sanitized.contains("[URL_REDACTED]"))
        assertTrue(sanitized.contains("[JSON_REDACTED]"))
        assertTrue(sanitized.contains("[NUM]"))
        assertTrue(sanitized.contains("ByokOpenAiProvider.kt:42"))
    }

    @Test
    fun formatSanitizedTrace_preservesClassAndFramesWhileScrubbingMessage() {
        val cause = IllegalArgumentException("User bob@example.org had value 98.4 from https://host.local/test")
        val top = IllegalStateException("Wrapped {\"spo2\": 97}", cause)

        val formatted = CrashLogSanitizer.formatSanitizedTrace(top)

        assertTrue(formatted.contains("java.lang.IllegalStateException"))
        assertTrue(formatted.contains("Caused by: java.lang.IllegalArgumentException"))
        assertTrue(formatted.contains("\tat "))
        assertFalse(formatted.contains("bob@example.org"))
        assertFalse(formatted.contains("98.4"))
        assertFalse(formatted.contains("https://host.local/test"))
        assertFalse(formatted.contains("\"spo2\": 97"))
        assertTrue(formatted.contains("[EMAIL_REDACTED]"))
        assertTrue(formatted.contains("[URL_REDACTED]"))
        assertTrue(formatted.contains("[JSON_REDACTED]"))
        assertTrue(formatted.contains("[NUM]"))
    }
}
