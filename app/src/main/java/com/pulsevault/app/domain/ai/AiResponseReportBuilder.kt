package com.pulsevault.app.domain.ai

/**
 * Pure-Kotlin builder for user-approved AI response reports.
 *
 * Strips emails, URLs, API key patterns, JSON blocks, and standalone numeric values from
 * the assistant excerpt, and NEVER includes user free-text prompts, biometric payloads,
 * or API keys. Nothing is transmitted automatically.
 */
enum class AiReportCategory(val label: String) {
    INACCURATE("Inaccurate"),
    MEDICAL_PHRASING("Medical phrasing"),
    LANGUAGE_OR_FORMAT("Language / format"),
    OTHER("Other")
}

object AiResponseReportBuilder {
    private val BEARER_REGEX = Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-+/=]+")
    private val API_KEY_PARAM_REGEX = Regex("(?i)(x-api-key|api[_-]?key|token|secret|password)\\s*[:=]\\s*[^\\s,&}\"']+")
    private val SK_TOKEN_REGEX = Regex("sk-[A-Za-z0-9_\\-]{8,}")
    private val AIZA_TOKEN_REGEX = Regex("AIza[A-Za-z0-9_\\-]{10,}")
    private val GHP_TOKEN_REGEX = Regex("gh[pousr]_[A-Za-z0-9]{16,}")
    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val URL_REGEX = Regex("https?://[^\\s\"'<>)]+")
    private val JSON_OBJECT_REGEX = Regex("\\{[^{}\\n]{2,}\\}")
    private val STANDALONE_NUMBER_REGEX = Regex("\\b\\d+(?:\\.\\d+)?\\b")

    private const val MAX_EXCERPT_LEN = 240

    fun sanitizeExcerpt(assistantResponse: String): String {
        val singleLine = assistantResponse.replace(Regex("\\s+"), " ").trim()
        val scrubbed = singleLine
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(API_KEY_PARAM_REGEX) { "${it.groupValues[1]}=[REDACTED]" }
            .replace(SK_TOKEN_REGEX, "sk-[REDACTED]")
            .replace(AIZA_TOKEN_REGEX, "AIza[REDACTED]")
            .replace(GHP_TOKEN_REGEX, "gh_[REDACTED]")
            .replace(EMAIL_REGEX, "[EMAIL_REDACTED]")
            .replace(URL_REGEX, "[URL_REDACTED]")
            .replace(JSON_OBJECT_REGEX, "[JSON_REDACTED]")
            .replace(STANDALONE_NUMBER_REGEX, "[NUM]")
        return if (scrubbed.length > MAX_EXCERPT_LEN) {
            scrubbed.take(MAX_EXCERPT_LEN) + "…"
        } else {
            scrubbed
        }
    }

    fun buildSanitizedReport(
        appVersion: String,
        modeLabel: String,
        category: AiReportCategory,
        assistantResponse: String
    ): String = buildString {
        appendLine("Lumen Health — AI Response Report (Sanitized)")
        appendLine("App Version: $appVersion")
        appendLine("AI Mode: $modeLabel")
        appendLine("Category: ${category.label}")
        appendLine("Included: No health metrics, no API keys, no personal free text.")
        appendLine("---")
        append("Excerpt: ").append(sanitizeExcerpt(assistantResponse))
    }
}
