package com.pulsevault.app.core.crash

import android.content.Context
import java.io.File

data class CrashReport(
    val fileName: String,
    val timestampIso: String,
    val content: String
)

/**
 * Aggressively strips secrets, PII, URLs, JSON payloads, and numeric values from crash logs
 * so persisted files stick to exception class names, sanitized metadata, and stack frames.
 */
object CrashLogSanitizer {
    private val BEARER_REGEX = Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-+/=]+")
    private val AUTH_HEADER_REGEX = Regex("(?im)^Authorization:.*$")
    private val API_KEY_PARAM_REGEX = Regex("(?i)(x-api-key|api[_-]?key|token|secret|password)\\s*[:=]\\s*[^\\s,&}\"']+")
    private val SK_TOKEN_REGEX = Regex("sk-[A-Za-z0-9_\\-]{8,}")
    private val AIZA_TOKEN_REGEX = Regex("AIza[A-Za-z0-9_\\-]{10,}")
    private val GHP_TOKEN_REGEX = Regex("gh[pousr]_[A-Za-z0-9]{16,}")
    private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
    private val URL_REGEX = Regex("https?://[^\\s\"'<>)]+")
    private val JSON_OBJECT_REGEX = Regex("\\{[^{}\\n]{2,}\\}")
    private val STANDALONE_NUMBER_REGEX = Regex("\\b\\d+(?:\\.\\d+)?\\b")

    private const val MAX_CAUSE_DEPTH = 8
    private const val MAX_MESSAGE_LENGTH = 160
    private const val MAX_FRAMES_PER_CAUSE = 60

    fun sanitize(raw: String): String {
        return raw.lineSequence()
            .joinToString("\n") { line -> sanitizeLine(line) }
    }

    private fun sanitizeLine(line: String): String {
        val trimmed = line.trimStart()
        // Keep structured crash metadata headers and stack trace frames intact (still scrub tokens/emails/URLs).
        val isHeader = trimmed.startsWith("Lumen Health Crash Report") ||
            trimmed.startsWith("Timestamp:") ||
            trimmed.startsWith("App Version:") ||
            trimmed.startsWith("Android SDK:") ||
            trimmed.startsWith("Thread:") ||
            trimmed == "---"
        val isStackFrame = trimmed.startsWith("at ") && trimmed.contains('(') && trimmed.endsWith(")")

        var cleaned = line
            .replace(AUTH_HEADER_REGEX, "Authorization: [REDACTED]")
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(API_KEY_PARAM_REGEX) { "${it.groupValues[1]}=[REDACTED]" }
            .replace(SK_TOKEN_REGEX, "sk-[REDACTED]")
            .replace(AIZA_TOKEN_REGEX, "AIza[REDACTED]")
            .replace(GHP_TOKEN_REGEX, "gh_[REDACTED]")
            .replace(EMAIL_REGEX, "[EMAIL_REDACTED]")
            .replace(URL_REGEX, "[URL_REDACTED]")

        if (!isHeader && !isStackFrame) {
            cleaned = cleaned
                .replace(JSON_OBJECT_REGEX, "[JSON_REDACTED]")
                .replace(STANDALONE_NUMBER_REGEX, "[NUM]")
        }
        return cleaned
    }

    fun sanitizeMessage(message: String?): String {
        if (message.isNullOrBlank()) return ""
        val singleLine = message.replace(Regex("\\s+"), " ").trim()
        val redacted = singleLine
            .replace(AUTH_HEADER_REGEX, "Authorization: [REDACTED]")
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(API_KEY_PARAM_REGEX) { "${it.groupValues[1]}=[REDACTED]" }
            .replace(SK_TOKEN_REGEX, "sk-[REDACTED]")
            .replace(AIZA_TOKEN_REGEX, "AIza[REDACTED]")
            .replace(GHP_TOKEN_REGEX, "gh_[REDACTED]")
            .replace(EMAIL_REGEX, "[EMAIL_REDACTED]")
            .replace(URL_REGEX, "[URL_REDACTED]")
            .replace(JSON_OBJECT_REGEX, "[JSON_REDACTED]")
            .replace(STANDALONE_NUMBER_REGEX, "[NUM]")
        return if (redacted.length > MAX_MESSAGE_LENGTH) {
            redacted.take(MAX_MESSAGE_LENGTH) + "…"
        } else {
            redacted
        }
    }

    fun formatSanitizedTrace(throwable: Throwable): String {
        val sb = StringBuilder()
        var current: Throwable? = throwable
        var depth = 0
        val visited = mutableSetOf<Throwable>()
        while (current != null && depth < MAX_CAUSE_DEPTH && visited.add(current)) {
            if (depth > 0) sb.append("Caused by: ")
            sb.append(current.javaClass.name)
            val safeMsg = sanitizeMessage(current.message)
            if (safeMsg.isNotEmpty()) {
                sb.append(": ").append(safeMsg)
            }
            sb.append('\n')
            val frames = current.stackTrace
            for (i in 0 until minOf(frames.size, MAX_FRAMES_PER_CAUSE)) {
                val f = frames[i]
                sb.append("\tat ")
                    .append(f.className)
                    .append('.')
                    .append(f.methodName)
                    .append('(')
                    .append(f.fileName ?: "Unknown")
                    .append(':')
                    .append(f.lineNumber)
                    .append(")\n")
            }
            if (frames.size > MAX_FRAMES_PER_CAUSE) {
                sb.append("\t... ").append(frames.size - MAX_FRAMES_PER_CAUSE).append(" more\n")
            }
            current = current.cause
            depth++
        }
        return sb.toString()
    }
}

interface CrashReportRepository {
    fun getLatestCrash(): CrashReport?
    fun discardAll()
}

/**
 * Local file store for sanitized uncaught crash stack traces under `filesDir/crashes/`.
 * Keeps at most [MAX_FILES] recent files. Zero health data or API keys are ever written.
 */
class CrashLogStore(context: Context) : CrashReportRepository {

    private val crashDir: File = File(context.applicationContext.filesDir, CRASH_DIR_NAME)

    fun writeCrash(timestampIso: String, reportBody: String) {
        try {
            if (!crashDir.exists()) crashDir.mkdirs()
            val safeName = "crash_${timestampIso.replace(Regex("[^0-9A-Za-z_-]"), "-")}.txt"
            val sanitized = CrashLogSanitizer.sanitize(reportBody)
            File(crashDir, safeName).writeText(sanitized, Charsets.UTF_8)
            pruneOldFiles()
        } catch (_: Exception) {
            // Never throw inside an uncaught exception handler.
        }
    }

    override fun getLatestCrash(): CrashReport? {
        return try {
            val latest = crashDir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
                ?.maxByOrNull { it.lastModified() }
                ?: return null
            val content = latest.readText(Charsets.UTF_8)
            val timestamp = content.lineSequence()
                .firstOrNull { it.startsWith("Timestamp:") }
                ?.removePrefix("Timestamp:")
                ?.trim()
                ?: latest.name
            CrashReport(
                fileName = latest.name,
                timestampIso = timestamp,
                content = content
            )
        } catch (_: Exception) {
            null
        }
    }

    override fun discardAll() {
        try {
            crashDir.listFiles()?.forEach { it.delete() }
        } catch (_: Exception) {
            // Ignore cleanup failure.
        }
    }

    private fun pruneOldFiles() {
        val files = crashDir.listFiles { file -> file.isFile && file.name.endsWith(".txt") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        files.drop(MAX_FILES).forEach { it.delete() }
    }

    companion object {
        const val CRASH_DIR_NAME = "crashes"
        private const val MAX_FILES = 5
    }
}
