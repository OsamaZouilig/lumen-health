package com.pulsevault.app.domain.ai

/**
 * Phase 3b placeholder for an on-device quantized 1B–3B LLM runtime
 * (LiteRT / MediaPipe or llama.cpp loaded externally so the base APK stays compact).
 */
class LocalLlmProvider : HealthInsightProvider {
    override val id: String = "local_llm_stub"
    override val displayName: String = "On-Device LLM (Phase 3b)"
    override val isLocal: Boolean = true

    override suspend fun generateInsight(
        context: AnonymizedBiometricPayload,
        languageTag: String
    ): Result<String> {
        return Result.failure(
            UnsupportedOperationException(
                "On-device LLM runtime is reserved for Phase 3b (external quantized model download)."
            )
        )
    }

    override suspend fun sendFollowUp(
        context: AnonymizedBiometricPayload,
        history: List<InsightChatMessage>,
        userMessage: String,
        languageTag: String
    ): Result<String> {
        return Result.failure(
            UnsupportedOperationException(
                "On-device LLM follow-up chat is reserved for Phase 3b."
            )
        )
    }
}
