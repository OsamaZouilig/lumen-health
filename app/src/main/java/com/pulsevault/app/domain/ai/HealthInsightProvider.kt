package com.pulsevault.app.domain.ai

enum class InsightModeBadge(val label: String) {
    LOCAL_RULE("LOCAL RULE"),
    BYOK_CLOUD("BYOK CLOUD"),
    LAN_OLLAMA("LOCAL OLLAMA"),
    LOCAL_LLM("LOCAL LLM")
}

enum class AiBackendMode {
    OFFLINE_RULE_BASED,
    BYOK_OPENAI
}

data class AiConfig(
    val backendMode: AiBackendMode = AiBackendMode.OFFLINE_RULE_BASED,
    val byokOptInEnabled: Boolean = false,
    val baseUrl: String = "",
    val modelName: String = "",
    val apiKey: String = ""
) {
    fun resolveBadge(): InsightModeBadge = when (backendMode) {
        AiBackendMode.OFFLINE_RULE_BASED -> InsightModeBadge.LOCAL_RULE
        AiBackendMode.BYOK_OPENAI -> if (ByokOpenAiProvider.isLoopbackEndpoint(baseUrl)) {
            InsightModeBadge.LAN_OLLAMA
        } else {
            InsightModeBadge.BYOK_CLOUD
        }
    }
}

data class InsightChatMessage(
    val role: String,
    val content: String
) {
    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}

/**
 * Decoupled AI insight provider contract.
 * UI and ViewModel depend solely on this interface so local rule-based, BYOK cloud,
 * loopback Ollama, or future on-device LLM backends remain cleanly interchangeable.
 */
interface HealthInsightProvider {
    val id: String
    val displayName: String
    val isLocal: Boolean

    suspend fun generateInsight(
        context: AnonymizedBiometricPayload,
        languageTag: String = "en"
    ): Result<String>

    suspend fun sendFollowUp(
        context: AnonymizedBiometricPayload,
        history: List<InsightChatMessage>,
        userMessage: String,
        languageTag: String = "en"
    ): Result<String>
}
