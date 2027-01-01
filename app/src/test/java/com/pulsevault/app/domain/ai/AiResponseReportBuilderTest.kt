package com.pulsevault.app.domain.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiResponseReportBuilderTest {

    @Test
    fun buildSanitizedReport_scrubsSecretsEmailsUrlsJsonAndNumbers() {
        val rawAssistant = """
            Your HR was 62.5 bpm and SpO2 98%. Contact alice@example.com or visit https://example.com/health
            Token sk-secretkey1234567890 AIzaSyDummyKey1234567890 ghp_1234567890abcdef1234567890
            {"recovery_score": 84}
        """.trimIndent()

        val report = AiResponseReportBuilder.buildSanitizedReport(
            appVersion = "1.4.0",
            modeLabel = "BYOK CLOUD",
            category = AiReportCategory.MEDICAL_PHRASING,
            assistantResponse = rawAssistant
        )

        assertTrue(report.contains("App Version: 1.4.0"))
        assertTrue(report.contains("AI Mode: BYOK CLOUD"))
        assertTrue(report.contains("Category: Medical phrasing"))
        assertTrue(report.contains("No health metrics, no API keys, no personal free text."))

        assertFalse(report.contains("62.5"))
        assertFalse(report.contains("98%"))
        assertFalse(report.contains("alice@example.com"))
        assertFalse(report.contains("https://example.com"))
        assertFalse(report.contains("sk-secretkey1234567890"))
        assertFalse(report.contains("AIzaSyDummyKey1234567890"))
        assertFalse(report.contains("ghp_1234567890abcdef1234567890"))
        assertFalse(report.contains("\"recovery_score\": 84"))
    }
}
