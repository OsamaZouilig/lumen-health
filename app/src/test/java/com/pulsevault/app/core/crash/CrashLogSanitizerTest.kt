package com.pulsevault.app.core.crash

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class CrashLogSanitizerTest {

    @Test
    fun sanitize_stripsExceptionMessagesAndArbitraryLines_preservingClassAndFrames() {
        val raw = """
            Lumen Health Crash Report (Sanitized)
            Timestamp: 2027-01-01T00:00:00Z
            App Version: 1.3.3
            Android SDK: 37 (17)
            Thread: main
            ---
            java.lang.IllegalStateException: Request failed for sk-abc123456789xyz
            Authorization: Bearer sk-abc123456789xyz
            Key leaked: AIzaSyDummyTestKey1234567890
            Token leaked: ghp_1234567890abcdef1234567890
            Patient has a history of hypertension
            	at com.pulsevault.app.MainActivity.onCreate(MainActivity.kt:20)
            Caused by: java.lang.IllegalArgumentException: alice@example.com https://api.example.com {"hr":72}
            	at com.pulsevault.app.domain.ai.ByokOpenAiProvider.send(ByokOpenAiProvider.kt:42)
        """.trimIndent()

        val sanitized = CrashLogSanitizer.sanitize(raw)

        assertTrue(sanitized.contains("Android SDK: 37 (17)"))
        assertTrue(sanitized.contains("java.lang.IllegalStateException"))
        assertTrue(sanitized.contains("Caused by: java.lang.IllegalArgumentException"))
        assertTrue(sanitized.contains("MainActivity.onCreate(MainActivity.kt:20)"))
        assertTrue(sanitized.contains("ByokOpenAiProvider.send(ByokOpenAiProvider.kt:42)"))

        assertFalse(sanitized.contains("Request failed"))
        assertFalse(sanitized.contains("sk-abc123456789xyz"))
        assertFalse(sanitized.contains("AIzaSyDummyTestKey1234567890"))
        assertFalse(sanitized.contains("ghp_1234567890abcdef1234567890"))
        assertFalse(sanitized.contains("Patient has a history of hypertension"))
        assertFalse(sanitized.contains("alice@example.com"))
        assertFalse(sanitized.contains("https://api.example.com"))
        assertFalse(sanitized.contains("\"hr\":72"))
        assertFalse(sanitized.contains("Authorization:"))
    }

    @Test
    fun formatSanitizedTrace_neverIncludesExceptionOrCauseMessages() {
        val cause = IllegalArgumentException("Patient has a history of hypertension and SpO2 91%")
        val top = IllegalStateException("Wrapped secret sk-supersecret123456 bob@example.org", cause)

        val formatted = CrashLogSanitizer.formatSanitizedTrace(top)

        assertTrue(formatted.contains("java.lang.IllegalStateException"))
        assertTrue(formatted.contains("Caused by: java.lang.IllegalArgumentException"))
        assertTrue(formatted.contains("\tat "))
        assertFalse(formatted.contains("Patient has a history of hypertension"))
        assertFalse(formatted.contains("SpO2"))
        assertFalse(formatted.contains("91%"))
        assertFalse(formatted.contains("sk-supersecret123456"))
        assertFalse(formatted.contains("bob@example.org"))
        assertFalse(formatted.contains("Wrapped secret"))
    }

    @Test
    fun crashLogStore_persistedReportExcludesHealthFreeText_andDiscardAllRemovesDirectory() {
        val tempDir = Files.createTempDirectory("lumen-crash-test").toFile()
        try {
            val store = CrashLogStore(tempDir)
            val throwable = RuntimeException(
                "Patient has a history of hypertension",
                IllegalArgumentException("Resting HR 108 bpm after medication")
            )
            val body = buildString {
                appendLine("Lumen Health Crash Report (Sanitized)")
                appendLine("Timestamp: 2027-01-01T00:00:00Z")
                appendLine("App Version: 1.3.3")
                appendLine("Android SDK: 37 (17)")
                appendLine("Thread: main")
                appendLine("---")
                append(CrashLogSanitizer.formatSanitizedTrace(throwable))
                appendLine("Patient has a history of hypertension")
            }

            store.writeCrash("2027-01-01T00:00:00Z", body)
            val loaded = store.getLatestCrash()

            assertTrue(loaded != null)
            assertTrue(loaded!!.content.contains("java.lang.RuntimeException"))
            assertTrue(loaded.content.contains("Caused by: java.lang.IllegalArgumentException"))
            assertTrue(loaded.content.contains("\tat "))
            assertFalse(loaded.content.contains("hypertension"))
            assertFalse(loaded.content.contains("Patient"))
            assertFalse(loaded.content.contains("108"))
            assertFalse(loaded.content.contains("medication"))

            store.discardAll()
            assertNull(store.getLatestCrash())
            assertFalse(tempDir.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
