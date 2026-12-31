package com.pulsevault.app.model

import androidx.compose.runtime.Immutable
import com.pulsevault.app.domain.scoring.DailyScoreResult
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.domain.scoring.SleepStageBreakdown
import java.time.Instant
import java.time.LocalDate

/**
 * Persisted read model representing a day's summarized biometric telemetry and derived scores.
 * Loaded from encrypted local Room storage so the Dashboard renders offline immediately.
 */
@Immutable
data class DailyTelemetryRecord(
    val date: LocalDate,
    val latestHrBpm: Long? = null,
    val minHrBpm: Long? = null,
    val avgHrBpm: Double? = null,
    val maxHrBpm: Long? = null,
    val hrSampleCount: Int = 0,
    val reportedRestingHrBpm: Double? = null,
    val derivedRestingHrBpm: Double? = null,
    val restingHrSource: RestingHrSource? = null,
    val sleepDurationMinutes: Long? = null,
    val sleepSessionCount: Int = 0,
    val sleepStages: SleepStageBreakdown? = null,
    val stepsCount: Long? = null,
    val exerciseMinutes: Long? = null,
    val exerciseSessionCount: Int = 0,
    val latestExerciseLabel: String? = null,
    val spo2Percentage: Double? = null,
    val latestSystolicMmHg: Double? = null,
    val latestDiastolicMmHg: Double? = null,
    val latestBpEpochMs: Long? = null,
    val bpReadingCount: Int = 0,
    val lastSyncedInstant: Instant? = null,
    val score: DailyScoreResult? = null,
    val hourlyCumulativeSteps: List<Long> = emptyList(),
    val hrWaveformBpm: List<Int> = emptyList(),
    val healthConnectWaterMl: Int? = null
) {
    val effectiveRestingHrBpm: Double?
        get() = reportedRestingHrBpm ?: derivedRestingHrBpm
}

@Immutable
data class DailyTrendPoint(
    val date: LocalDate,
    val restingHrBpm: Double? = null,
    val sleepMinutes: Long? = null,
    val stepsCount: Long? = null,
    val recoveryScore: Int? = null,
    val sleepScore: Int? = null,
    val strainScore: Double? = null
)
