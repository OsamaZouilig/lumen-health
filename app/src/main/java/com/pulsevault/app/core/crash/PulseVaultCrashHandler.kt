package com.pulsevault.app.core.crash

import android.content.Context
import android.os.Build
import java.time.Instant

/**
 * Installs a custom [Thread.UncaughtExceptionHandler] that writes a strict class-and-frame
 * stack trace (app version, Android SDK, thread name, exception/cause class names, and stack
 * frames — zero exception messages, zero health data, zero API keys) to `filesDir/crashes/`
 * and always delegates to the previous default handler.
 */
class PulseVaultCrashHandler private constructor(
    private val crashLogStore: CrashLogStore,
    private val appVersion: String,
    private val defaultHandler: Thread.UncaughtExceptionHandler?
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val timestamp = Instant.now().toString()
            val sanitizedTrace = CrashLogSanitizer.formatSanitizedTrace(throwable)
            val body = buildString {
                appendLine("Lumen Health Crash Report (Sanitized)")
                appendLine("Timestamp: $timestamp")
                appendLine("App Version: $appVersion")
                appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                appendLine("Thread: ${thread.name}")
                appendLine("---")
                append(sanitizedTrace)
            }
            crashLogStore.writeCrash(timestampIso = timestamp, reportBody = body)
        } catch (_: Exception) {
            // Never mask the original crash.
        } finally {
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        fun install(context: Context, appVersion: String) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is PulseVaultCrashHandler) return
            val store = CrashLogStore(context.applicationContext)
            Thread.setDefaultUncaughtExceptionHandler(
                PulseVaultCrashHandler(
                    crashLogStore = store,
                    appVersion = appVersion,
                    defaultHandler = current
                )
            )
        }
    }
}
