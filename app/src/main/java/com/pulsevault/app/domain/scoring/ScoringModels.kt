package com.pulsevault.app.domain.scoring

import java.time.LocalDate

enum class RestingHrSource(val tag: String) {
    REPORTED("REPORTED"),
    DERIVED_SLEEP_P10("DERIVED (sleep P10)"),
    DERIVED_DAY_P10("DERIVED (day P10)")
}

data class RestingHrResult(
    val reportedBpm: Double?,
    val derivedBpm: Double?,
    val source: RestingHrSource?,
    val sampleCountUsed: Int
) {
    val effectiveBpm: Double?
        get() = reportedBpm ?: derivedBpm
}

enum class BaselineStatus {
    CALIBRATING,
    READY
}

data class MetricBaseline(
    val mean: Double,
    val stdDev: Double,
    val sampleCount: Int
)

data class RollingBaseline(
    val status: BaselineStatus,
    val daysAvailable: Int,
    val minDaysRequired: Int = BaselineCalculator.MIN_DAYS_REQUIRED,
    val windowDays: Int = BaselineCalculator.WINDOW_DAYS.toInt(),
    val restingHr: MetricBaseline? = null,
    val sleepMinutes: MetricBaseline? = null,
    val steps: MetricBaseline? = null,
    val strainLoad: MetricBaseline? = null
) {
    val statusLabel: String
        get() = when (status) {
            BaselineStatus.CALIBRATING -> "CALIBRATING ($daysAvailable/$minDaysRequired days)"
            BaselineStatus.READY -> "READY (${daysAvailable}d window)"
        }
}

data class HistoricalDayRecord(
    val date: LocalDate,
    val effectiveRestingHrBpm: Double?,
    val sleepDurationMinutes: Long?,
    val stepsCount: Long?,
    val strainScore: Double?
)

data class SleepStageBreakdown(
    val deepMinutes: Long = 0L,
    val remMinutes: Long = 0L,
    val lightMinutes: Long = 0L,
    val awakeMinutes: Long = 0L,
    val otherMinutes: Long = 0L
) {
    val totalStagedMinutes: Long
        get() = (deepMinutes + remMinutes + lightMinutes + awakeMinutes + otherMinutes)
            .coerceAtLeast(0L)

    val restorativeMinutes: Long
        get() = (deepMinutes + remMinutes).coerceAtLeast(0L)

    val hasStages: Boolean
        get() = totalStagedMinutes > 0L
}

data class ScoreComponentDelta(
    val factor: String,
    val actualValue: String,
    val referenceValue: String,
    val deltaText: String,
    val impactPoints: Double
)

data class ScoreExplanation(
    val baselineStatus: BaselineStatus,
    val baselineDaysAvailable: Int,
    val restingHrSource: RestingHrSource?,
    val sleepFactors: List<ScoreComponentDelta>,
    val recoveryFactors: List<ScoreComponentDelta>,
    val strainFactors: List<ScoreComponentDelta>
)

data class DailyScoreResult(
    val date: LocalDate,
    val recoveryScore: Int?,
    val sleepScore: Int?,
    val strainScore: Double?,
    val baseline: RollingBaseline,
    val explanation: ScoreExplanation
)
