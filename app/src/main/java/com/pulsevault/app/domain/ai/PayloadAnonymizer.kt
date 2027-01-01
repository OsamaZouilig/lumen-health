package com.pulsevault.app.domain.ai

import com.pulsevault.app.model.DailyTelemetryRecord
import java.util.Locale

/**
 * Strips every identifier, date, timestamp, title, and metadata field from a
 * [DailyTelemetryRecord], producing a strictly numeric/status [AnonymizedBiometricPayload]
 * and canonical JSON representation safe to inspect or send to an opt-in AI backend.
 */
object PayloadAnonymizer {

    fun fromTelemetry(telemetry: DailyTelemetryRecord): AnonymizedBiometricPayload {
        val score = telemetry.score
        val explanation = score?.explanation
        val drivers = buildList {
            explanation?.recoveryFactors?.forEach { delta ->
                add("Recovery | ${delta.factor}: ${delta.actualValue} (${delta.deltaText})")
            }
            explanation?.sleepFactors?.forEach { delta ->
                add("Sleep | ${delta.factor}: ${delta.actualValue} (${delta.deltaText})")
            }
            explanation?.strainFactors?.forEach { delta ->
                add("Daily Load | ${delta.factor}: ${delta.actualValue} (${delta.deltaText})")
            }
        }

        val hasStages = telemetry.sleepStages?.hasStages == true
        return AnonymizedBiometricPayload(
            recoveryScore = score?.recoveryScore,
            sleepScore = score?.sleepScore,
            strainScore = score?.strainScore,
            derivedRestingHrBpm = telemetry.derivedRestingHrBpm,
            reportedRestingHrBpm = telemetry.reportedRestingHrBpm,
            baselineRestingHrBpm = score?.baseline?.restingHr?.mean,
            sleepDurationMinutes = telemetry.sleepDurationMinutes,
            sleepDeepMinutes = if (hasStages) telemetry.sleepStages?.deepMinutes else null,
            sleepRemMinutes = if (hasStages) telemetry.sleepStages?.remMinutes else null,
            stepsCount = telemetry.stepsCount,
            exerciseMinutes = telemetry.exerciseMinutes,
            spo2Percentage = telemetry.spo2Percentage,
            baselineStatus = score?.baseline?.status?.name ?: "CALIBRATING",
            daysAvailable = score?.baseline?.daysAvailable ?: 0,
            scoreDriversSummary = drivers
        )
    }

    /**
     * Serializes strictly the 14 fixed allow-listed numeric/status fields.
     * Free-form strings, dates, timestamps, titles, and identifiers are never emitted.
     */
    fun toCanonicalJson(
        payload: AnonymizedBiometricPayload,
        pretty: Boolean = false
    ): String {
        val nl = if (pretty) "\n" else ""
        val indent = if (pretty) "  " else ""
        val sep = if (pretty) ": " else ":"

        val fields = listOf(
            "recovery_score" to (payload.recoveryScore?.toString() ?: "null"),
            "sleep_score" to (payload.sleepScore?.toString() ?: "null"),
            "daily_load_score" to formatDouble(payload.strainScore),
            "derived_resting_hr_bpm" to formatDouble(payload.derivedRestingHrBpm),
            "reported_resting_hr_bpm" to formatDouble(payload.reportedRestingHrBpm),
            "baseline_resting_hr_bpm" to formatDouble(payload.baselineRestingHrBpm),
            "sleep_duration_minutes" to (payload.sleepDurationMinutes?.toString() ?: "null"),
            "sleep_deep_minutes" to (payload.sleepDeepMinutes?.toString() ?: "null"),
            "sleep_rem_minutes" to (payload.sleepRemMinutes?.toString() ?: "null"),
            "steps_count" to (payload.stepsCount?.toString() ?: "null"),
            "exercise_minutes" to (payload.exerciseMinutes?.toString() ?: "null"),
            "spo2_percentage" to formatDouble(payload.spo2Percentage),
            "baseline_status" to quote(sanitizeEnumToken(payload.baselineStatus)),
            "days_available" to payload.daysAvailable.coerceAtLeast(0).toString()
        )

        return buildString {
            append('{').append(nl)
            fields.forEachIndexed { idx, (key, value) ->
                append(indent).append('"').append(key).append('"').append(sep).append(value)
                if (idx < fields.lastIndex) append(',')
                append(nl)
            }
            append('}')
        }
    }

    private fun formatDouble(value: Double?): String =
        if (value == null || value.isNaN() || value.isInfinite()) {
            "null"
        } else {
            String.format(Locale.US, "%.1f", value)
        }

    private fun sanitizeEnumToken(raw: String): String = when (raw) {
        "READY" -> "READY"
        else -> "CALIBRATING"
    }

    private fun quote(value: String): String = "\"$value\""
}
