package com.pulsevault.app.domain.ai

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ByokOpenAiProviderTest {

    private val samplePayload = AnonymizedBiometricPayload(
        recoveryScore = 78,
        sleepScore = 84,
        strainScore = 10.2,
        derivedRestingHrBpm = 54.0,
        baselineRestingHrBpm = 56.0,
        sleepDurationMinutes = 435L,
        stepsCount = 7800L,
        spo2Percentage = 98.0,
        baselineStatus = "READY",
        daysAvailable = 10
    )

    @Test
    fun optInDisabled_blocksNetworkCall() = runTest {
        var calls = 0
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                calls++
                return HttpResponse(200, "{}")
            }
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = false,
            baseUrl = ByokOpenAiProvider.GEMINI_BASE_URL,
            modelName = ByokOpenAiProvider.GEMINI_DEFAULT_MODEL,
            apiKey = "AIzaSecretTestKey123456"
        )

        val result = ByokOpenAiProvider(config, transport).generateInsight(samplePayload)

        assertTrue(result.isFailure)
        assertEquals(0, calls)
    }

    @Test
    fun validResponse_parsesAssistantContentAndSendsAnonymizedJson() = runTest {
        var capturedUrl = ""
        var capturedAuth = ""
        var capturedBody = ""
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                capturedUrl = url
                capturedAuth = headers["Authorization"].orEmpty()
                capturedBody = body
                return HttpResponse(
                    200,
                    """{"choices":[{"message":{"role":"assistant","content":"Recovery is strong at 78/100."}}]}"""
                )
            }
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = ByokOpenAiProvider.GEMINI_BASE_URL,
            modelName = "gemini-2.5-flash",
            apiKey = "AIzaSecretTestKey123456"
        )

        val result = ByokOpenAiProvider(config, transport).generateInsight(samplePayload)

        assertTrue(result.isSuccess)
        assertEquals("Recovery is strong at 78/100.", result.getOrNull())
        assertEquals("${ByokOpenAiProvider.GEMINI_BASE_URL}/chat/completions", capturedUrl)
        assertEquals("Bearer AIzaSecretTestKey123456", capturedAuth)
        assertTrue(capturedBody.contains("recovery_score"))
        assertTrue(capturedBody.contains("NOT a medical device"))
        assertTrue(capturedBody.contains("general wellness"))
    }

    @Test
    fun http401_failsGracefullyWithoutLeakingApiKey() = runTest {
        val secretKey = "sk-super-secret-token-99999"
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse =
                HttpResponse(401, """{"error":"invalid api key"}""")
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = ByokOpenAiProvider.OPENROUTER_BASE_URL,
            modelName = "google/gemini-2.5-flash",
            apiKey = secretKey
        )

        val result = ByokOpenAiProvider(config, transport).generateInsight(samplePayload)

        assertTrue(result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue(msg.contains("401"))
        assertFalse(msg.contains(secretKey))
    }

    @Test
    fun offlineIoException_failsGracefully() = runTest {
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                throw IOException("Network unreachable")
            }
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = "http://127.0.0.1:11434/v1",
            modelName = "llama3.2:3b",
            apiKey = ""
        )

        val result = ByokOpenAiProvider(config, transport).generateInsight(samplePayload)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IOException)
    }

    @Test
    fun cleartextHttp_blockedForPublicAndLanHosts_allowedOnlyForLoopbackWhenEnabled() = runTest {
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse =
                HttpResponse(200, """{"choices":[{"message":{"content":"OK"}}]}""")
        }

        val publicHttp = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = "http://api.example.com/v1",
            modelName = "test",
            apiKey = "sk-1234567890"
        )
        assertTrue(ByokOpenAiProvider(publicHttp, transport).testConnection().isFailure)

        val lanHttp = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = "http://192.168.1.42:11434/v1",
            modelName = "llama3.2:3b",
            apiKey = ""
        )
        assertTrue(ByokOpenAiProvider(lanHttp, transport, allowLoopbackCleartext = true).testConnection().isFailure)

        val loopbackHttp = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = "http://127.0.0.1:11434/v1",
            modelName = "llama3.2:3b",
            apiKey = ""
        )
        val loopbackResult = ByokOpenAiProvider(loopbackHttp, transport, allowLoopbackCleartext = true).testConnection()
        assertTrue(loopbackResult.isSuccess)
        assertEquals("OK", loopbackResult.getOrNull())
        assertEquals(InsightModeBadge.LAN_OLLAMA, loopbackHttp.resolveBadge())

        // Play flavor enforces HTTPS-only even on loopback.
        assertTrue(ByokOpenAiProvider(loopbackHttp, transport, allowLoopbackCleartext = false).testConnection().isFailure)
    }

    @Test
    fun sendFollowUp_preservesGuardrailFrenchDirectiveAndDoesNotMutateAnonymizer() = runTest {
        var capturedBody = ""
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                capturedBody = body
                return HttpResponse(
                    200,
                    """{"choices":[{"message":{"role":"assistant","content":"Votre récupération est bonne."}}]}"""
                )
            }
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = ByokOpenAiProvider.GEMINI_BASE_URL,
            modelName = "gemini-2.5-flash",
            apiKey = "AIzaSecretTestKey123456"
        )
        val beforeJson = PayloadAnonymizer.toCanonicalJson(samplePayload, pretty = false)
        val history = listOf(
            InsightChatMessage(InsightChatMessage.ROLE_ASSISTANT, "Récupération solide à 78/100.")
        )
        val freeText = "Puis-je courir 5 km ce soir ? Mon nom est Camille."

        val result = ByokOpenAiProvider(config, transport).sendFollowUp(
            context = samplePayload,
            history = history,
            userMessage = freeText,
            languageTag = "fr"
        )
        val afterJson = PayloadAnonymizer.toCanonicalJson(samplePayload, pretty = false)

        assertTrue(result.isSuccess)
        assertEquals("Votre récupération est bonne.", result.getOrNull())
        // EU MDR guardrail and French directive must remain present in system message.
        assertTrue(capturedBody.contains("NOT a medical device"))
        assertTrue(capturedBody.contains("Never diagnose"))
        assertTrue(capturedBody.contains("general wellness"))
        assertTrue(capturedBody.contains("French"))
        // Prior turn and follow-up reply are included as separate XML-delimited chat turns.
        assertTrue(capturedBody.contains("<minimized_daily_metrics>"))
        assertTrue(capturedBody.contains("<user_followup>"))
        assertTrue(capturedBody.contains("Récupération solide à 78/100."))
        assertTrue(capturedBody.contains("Puis-je courir 5 km ce soir ?"))
        // Hardened system prompt refusals must remain present.
        assertTrue(capturedBody.contains("laboratory result interpretation"))
        assertTrue(capturedBody.contains("medication or supplement dosing"))
        assertTrue(capturedBody.contains("pro-eating-disorder"))
        assertTrue(capturedBody.contains("112 EU / 911 US"))
        // Canonical data-minimized JSON must be completely unchanged and free of user free-text.
        assertEquals(beforeJson, afterJson)
        assertFalse(afterJson.contains("Camille"))
        assertFalse(afterJson.contains("courir"))
    }

    @Test
    fun sendFollowUp_blockedWhenOptInDisabled() = runTest {
        var calls = 0
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                calls++
                return HttpResponse(200, "{}")
            }
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = false,
            baseUrl = ByokOpenAiProvider.GEMINI_BASE_URL,
            modelName = ByokOpenAiProvider.GEMINI_DEFAULT_MODEL,
            apiKey = "AIzaSecretTestKey123456"
        )

        val result = ByokOpenAiProvider(config, transport).sendFollowUp(
            context = samplePayload,
            history = emptyList(),
            userMessage = "How should I pace today?",
            languageTag = "en"
        )

        assertTrue(result.isFailure)
        assertEquals(0, calls)
    }

    @Test
    fun generateInsight_emitsSpanishAndGermanLanguageDirectivesWithGuardrail() = runTest {
        var lastBody = ""
        val transport = object : HttpTransport {
            override suspend fun postJson(url: String, headers: Map<String, String>, body: String): HttpResponse {
                lastBody = body
                return HttpResponse(200, """{"choices":[{"message":{"content":"OK"}}]}""")
            }
        }
        val config = AiConfig(
            backendMode = AiBackendMode.BYOK_OPENAI,
            byokOptInEnabled = true,
            baseUrl = ByokOpenAiProvider.GEMINI_BASE_URL,
            modelName = "gemini-2.5-flash",
            apiKey = "AIzaSecretTestKey123456"
        )
        val provider = ByokOpenAiProvider(config, transport)

        assertTrue(provider.generateInsight(samplePayload, languageTag = "es").isSuccess)
        assertTrue(lastBody.contains("Spanish"))
        assertTrue(lastBody.contains("NOT a medical device"))

        assertTrue(provider.generateInsight(samplePayload, languageTag = "de").isSuccess)
        assertTrue(lastBody.contains("German"))
        assertTrue(lastBody.contains("NOT a medical device"))
    }
}
