package com.pulsevault.app.core.crash

import android.content.Context
import java.io.File

data class CrashReport(
    val fileName: String,
    val timestampIso: String,
    val content: String
)

/**
 * Strips common secret/token patterns so no API key or auth header can ever persist in crash logs.
 */
object CrashLogSanitizer {
    private val BEARER_REGEX = Regex("(?i)Bearer\\s+[A-Za-z0-9._\\-+/=]+")
    private val AUTH_HEADER_REGEX = Regex("(?im)^Authorization:.*$")
    private val SK_TOKEN_REGEX = Regex("sk-[A-Za-z0-9_\\-]{8,}")
    private val AIZA_TOKEN_REGEX = Regex("AIza[A-Za-z0-9_\\-]{10,}")

    fun sanitize(raw: String): String {
        return raw
            .replace(AUTH_HEADER_REGEX, "Authorization: [REDACTED]")
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(SK_TOKEN_REGEX, "sk-[REDACTED]")
            .replace(AIZA_TOKEN_REGEX, "AIza[REDACTED]")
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
