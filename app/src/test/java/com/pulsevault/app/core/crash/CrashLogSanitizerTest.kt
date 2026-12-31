package com.pulsevault.app.core.crash

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogSanitizerTest {

    @Test
    fun sanitize_redactsSecretsAndPreservesStackTrace() {
        val raw = """
            java.lang.IllegalStateException: Request failed
            Authorization: Bearer sk-abc123456789xyz
            Key leaked: AIzaSyDummyTestKey1234567890
            	at com.pulsevault.app.MainActivity.onCreate(MainActivity.kt:20)
        """.trimIndent()

        val sanitized = CrashLogSanitizer.sanitize(raw)

        assertFalse(sanitized.contains("sk-abc123456789xyz"))
        assertFalse(sanitized.contains("AIzaSyDummyTestKey1234567890"))
        assertTrue(sanitized.contains("[REDACTED]"))
        assertTrue(sanitized.contains("MainActivity.onCreate(MainActivity.kt:20)"))
    }
}
