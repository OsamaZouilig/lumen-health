package com.pulsevault.app.domain.scoring

import com.pulsevault.app.model.DailyBiometricSnapshot
import com.pulsevault.app.model.HeartRateSample
import com.pulsevault.app.model.SleepSession
import com.pulsevault.app.model.SleepStageType
import java.time.Duration
import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Pure, deterministic scoring engine for Sleep (0–100), Recovery (0–100), and Daily Load (0–100).
 *
 * Returns structured [ScoreComponentDelta] breakdowns alongside every score so the UI can
 * explain how each value was derived.
 */
object ScoreEngine {
    private const val DEFAULT_SLEEP_TARGET_MIN = 480.0
    private const val MIN_SLEEP_TARGET_MIN = 360.0
    private const val MAX_SLEEP_TARGET_MIN = 540.0
    private const val OPTIMAL_RESTORATIVE_RATIO = 0.40

    private const val SLEEP_DURATION_WEIGHT = 0.70
    private const val SLEEP_STAGE_WEIGHT = 0.30

    private const val RECOVERY_RHR_WEIGHT = 0.50
    private const val RECOVERY_SLEEP_WEIGHT = 0.35
    private const val RECOVERY_SPO2_WEIGHT = 0.15
    private const val MIN_RHR_STD_DEV_SCALE = 2.5
    private const val SPO2_REFERENCE_PCT = 97.5

    private const val ESTIMATED_MAX_HR = 190.0
    private const val MIN_HRR = 60.0
    private const val STRAIN_MODERATE_OFFSET = 30.0
    private const val STRAIN_VIGOROUS_HRR_FRACTION = 0.50
    private const val STRAIN_PEAK_HRR_FRACTION = 0.70
    private const val ZONE_B_LOAD_PER_MIN = 0.10
    private const val ZONE_C_LOAD_PER_MIN = 0.85
    private const val ZONE_D_LOAD_PER_MIN = 1.60
    private const val EXERCISE_LOAD_PER_MIN = 0.60
    private const val STEPS_LOAD_PER_1K = 3.0
    private const val MIN_SAMPLE_DT_MIN = 1.0 / 12.0
    private const val MAX_SAMPLE_DT_MIN = 5.0
    private const val STRAIN_LOG_SCALE = 8.0
    private const val STRAIN_HIGH_DAY_LOAD = 240.0
    private const val MAX_DAILY_LOAD = 100.0

    fun extractSleepStageBreakdown(sleepSessions: List<SleepSession>?): SleepStageBreakdown {
        var deep = 0L
        var rem = 0L
        var light = 0L
        var awake = 0L
        var other = 0L

        sleepSessions.orEmpty().forEach { session ->
            session.stages.forEach { stage ->
                val minutes = stage.duration.toMinutes().coerceAtLeast(0L)
                when (stage.stage) {
                    SleepStageType.DEEP -> deep += minutes
                    SleepStageType.REM -> rem += minutes
                    SleepStageType.LIGHT -> light += minutes
                    SleepStageType.AWAKE,
                    SleepStageType.AWAKE_IN_BED -> awake += minutes
                    SleepStageType.SLEEPING,
                    SleepStageType.OUT_OF_BED,
                    SleepStageType.UNKNOWN -> other += minutes
                }
            }
        }

        return SleepStageBreakdown(
            deepMinutes = deep,
            remMinutes = rem,
            lightMinutes = light,
            awakeMinutes = awake,
            otherMinutes = other
        )
    }

    fun evaluate(
        snapshot: DailyBiometricSnapshot,
        restingHr: RestingHrResult,
        baseline: RollingBaseline
    ): DailyScoreResult {
        val stageBreakdown = extractSleepStageBreakdown(snapshot.sleepSessions)
        val (sleepScore, sleepFactors) = computeSleepScore(snapshot, stageBreakdown, baseline)
        val (recoveryScore, recoveryFactors) = computeRecoveryScore(
            snapshot = snapshot,
            restingHr = restingHr,
            sleepScore = sleepScore,
            baseline = baseline
        )
        val (strainScore, strainFactors) = computeStrainScore(
            snapshot = snapshot,
            restingHr = restingHr,
            baseline = baseline
        )

        val explanation = ScoreExplanation(
            baselineStatus = baseline.status,
            baselineDaysAvailable = baseline.daysAvailable,
            restingHrSource = restingHr.source,
            sleepFactors = sleepFactors,
            recoveryFactors = recoveryFactors,
            strainFactors = strainFactors
        )

        return DailyScoreResult(
            date = snapshot.date,
            recoveryScore = recoveryScore,
            sleepScore = sleepScore,
            strainScore = strainScore,
            baseline = baseline,
            explanation = explanation
        )
    }

    private fun computeSleepScore(
        snapshot: DailyBiometricSnapshot,
        stageBreakdown: SleepStageBreakdown,
        baseline: RollingBaseline
    ): Pair<Int?, List<ScoreComponentDelta>> {
        val actualMinutes = snapshot.totalSleepDuration?.toMinutes()?.takeIf { it > 0L }
            ?: return null to listOf(
                ScoreComponentDelta(
                    factor = "Sleep duration",
                    actualValue = "—",
                    referenceValue = "8h 0m",
                    deltaText = "No sleep session",
                    impactPoints = 0.0
                )
            )

        val baselineTarget = baseline.sleepMinutes
            ?.takeIf { baseline.status == BaselineStatus.READY }
            ?.mean
            ?.coerceIn(MIN_SLEEP_TARGET_MIN, MAX_SLEEP_TARGET_MIN)
        val targetMinutes = baselineTarget ?: DEFAULT_SLEEP_TARGET_MIN
        val targetLabel = if (baselineTarget != null) {
            "${formatMinutes(targetMinutes.roundToLong())} (${baseline.daysAvailable}d base)"
        } else {
            "8h 0m (default target)"
        }

        val durationScore = ((actualMinutes / targetMinutes) * 100.0).coerceIn(0.0, 100.0)
        val deltaMinutes = actualMinutes - targetMinutes.roundToLong()
        val deltaPrefix = if (deltaMinutes >= 0L) "+" else ""
        val factors = mutableListOf(
            ScoreComponentDelta(
                factor = "Sleep duration",
                actualValue = formatMinutes(actualMinutes),
                referenceValue = targetLabel,
                deltaText = "${deltaPrefix}${deltaMinutes}m",
                impactPoints = roundToOneDecimal(durationScore)
            )
        )

        val finalScore = if (stageBreakdown.hasStages && stageBreakdown.totalStagedMinutes > 0L) {
            val ratio = stageBreakdown.restorativeMinutes.toDouble() /
                stageBreakdown.totalStagedMinutes.toDouble()
            val stageScore = ((ratio / OPTIMAL_RESTORATIVE_RATIO) * 100.0).coerceIn(0.0, 100.0)
            val pct = ratio * 100.0
            val diffPct = pct - (OPTIMAL_RESTORATIVE_RATIO * 100.0)
            val sign = if (diffPct >= 0.0) "+" else ""
            factors += ScoreComponentDelta(
                factor = "Deep + REM balance",
                actualValue = formatPct(pct),
                referenceValue = "40.0% target",
                deltaText = "${sign}${formatPct(diffPct)}",
                impactPoints = roundToOneDecimal(stageScore)
            )
            (SLEEP_DURATION_WEIGHT * durationScore + SLEEP_STAGE_WEIGHT * stageScore)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            factors += ScoreComponentDelta(
                factor = "Sleep stages",
                actualValue = "Not provided",
                referenceValue = "Optional",
                deltaText = "Duration-only fallback",
                impactPoints = 0.0
            )
            durationScore.roundToInt().coerceIn(0, 100)
        }

        return finalScore to factors
    }

    private fun computeRecoveryScore(
        snapshot: DailyBiometricSnapshot,
        restingHr: RestingHrResult,
        sleepScore: Int?,
        baseline: RollingBaseline
    ): Pair<Int?, List<ScoreComponentDelta>> {
        if (baseline.status == BaselineStatus.CALIBRATING) {
            return null to listOf(
                ScoreComponentDelta(
                    factor = "14d baseline",
                    actualValue = "${baseline.daysAvailable}d stored",
                    referenceValue = "${baseline.minDaysRequired}d minimum",
                    deltaText = "Calibrating (${baseline.daysAvailable}/${baseline.minDaysRequired})",
                    impactPoints = 0.0
                )
            )
        }

        val factors = mutableListOf<ScoreComponentDelta>()
        var weightedSum = 0.0
        var totalWeight = 0.0

        val rhrEffective = restingHr.effectiveBpm
        val rhrBase = baseline.restingHr
        if (rhrEffective != null && rhrBase != null) {
            val delta = rhrEffective - rhrBase.mean
            val scale = maxOf(rhrBase.stdDev, MIN_RHR_STD_DEV_SCALE)
            val rhrSub = (75.0 - (delta / scale) * 15.0).coerceIn(0.0, 100.0)
            weightedSum += RECOVERY_RHR_WEIGHT * rhrSub
            totalWeight += RECOVERY_RHR_WEIGHT
            val sign = if (delta >= 0.0) "+" else ""
            factors += ScoreComponentDelta(
                factor = "Resting HR vs base",
                actualValue = String.format(Locale.US, "%.1f bpm", rhrEffective),
                referenceValue = String.format(Locale.US, "%.1f bpm", rhrBase.mean),
                deltaText = String.format(Locale.US, "%s%.1f bpm", sign, delta),
                impactPoints = roundToOneDecimal(rhrSub)
            )
        }

        if (sleepScore != null) {
            weightedSum += RECOVERY_SLEEP_WEIGHT * sleepScore.toDouble()
            totalWeight += RECOVERY_SLEEP_WEIGHT
            factors += ScoreComponentDelta(
                factor = "Sleep score",
                actualValue = "$sleepScore/100",
                referenceValue = "100 max",
                deltaText = "w=0.35",
                impactPoints = sleepScore.toDouble()
            )
        }

        val spo2 = snapshot.spo2Percentage
        if (spo2 != null) {
            val delta = spo2 - SPO2_REFERENCE_PCT
            val spo2Sub = (85.0 + delta * 10.0).coerceIn(0.0, 100.0)
            weightedSum += RECOVERY_SPO2_WEIGHT * spo2Sub
            totalWeight += RECOVERY_SPO2_WEIGHT
            val sign = if (delta >= 0.0) "+" else ""
            factors += ScoreComponentDelta(
                factor = "SpO₂ delta",
                actualValue = String.format(Locale.US, "%.1f%%", spo2),
                referenceValue = String.format(Locale.US, "%.1f%%", SPO2_REFERENCE_PCT),
                deltaText = String.format(Locale.US, "%s%.1f%%", sign, delta),
                impactPoints = roundToOneDecimal(spo2Sub)
            )
        }

        val finalScore = if (totalWeight > 0.0) {
            (weightedSum / totalWeight).roundToInt().coerceIn(0, 100)
        } else {
            null
        }
        return finalScore to factors
    }

    private fun computeStrainScore(
        snapshot: DailyBiometricSnapshot,
        restingHr: RestingHrResult,
        baseline: RollingBaseline
    ): Pair<Double?, List<ScoreComponentDelta>> {
        val exerciseMinutes = snapshot.totalExerciseDuration?.toMinutes()?.coerceAtLeast(0L)
        val stepsCount = snapshot.stepsCount?.coerceAtLeast(0L)
        val hrSamples = snapshot.heartRateSamples
            ?.filter { it.bpm in RestingHrCalculator.MIN_VALID_BPM..RestingHrCalculator.MAX_VALID_BPM }

        if (exerciseMinutes == null && stepsCount == null && hrSamples.isNullOrEmpty()) {
            return null to listOf(
                ScoreComponentDelta(
                    factor = "Cardio / activity load",
                    actualValue = "—",
                    referenceValue = "0–100 scale",
                    deltaText = "No activity inputs",
                    impactPoints = 0.0
                )
            )
        }

        val exerciseLoad = (exerciseMinutes ?: 0L) * EXERCISE_LOAD_PER_MIN
        val stepsLoad = ((stepsCount ?: 0L) / 1000.0) * STEPS_LOAD_PER_1K

        val hrRef = restingHr.effectiveBpm ?: baseline.restingHr?.mean ?: 65.0
        val hrr = maxOf(MIN_HRR, ESTIMATED_MAX_HR - hrRef)
        val moderateThreshold = hrRef + STRAIN_MODERATE_OFFSET
        val vigorousThreshold = maxOf(hrRef + 35.0, hrRef + STRAIN_VIGOROUS_HRR_FRACTION * hrr)
        val peakThreshold = maxOf(vigorousThreshold + 15.0, hrRef + STRAIN_PEAK_HRR_FRACTION * hrr)

        var moderateMinutes = 0.0
        var vigorousMinutes = 0.0
        var peakMinutes = 0.0
        if (!hrSamples.isNullOrEmpty()) {
            val sorted = hrSamples.sortedBy { it.timestamp }
            for (i in sorted.indices) {
                val sample = sorted[i]
                val dtMinutes = if (i == 0) {
                    1.0
                } else {
                    (Duration.between(sorted[i - 1].timestamp, sample.timestamp).seconds / 60.0)
                        .coerceIn(MIN_SAMPLE_DT_MIN, MAX_SAMPLE_DT_MIN)
                }
                val bpm = sample.bpm.toDouble()
                when {
                    bpm >= peakThreshold -> peakMinutes += dtMinutes
                    bpm >= vigorousThreshold -> vigorousMinutes += dtMinutes
                    bpm >= moderateThreshold -> moderateMinutes += dtMinutes
                }
            }
        }
        val elevatedHrLoad = moderateMinutes * ZONE_B_LOAD_PER_MIN +
            vigorousMinutes * ZONE_C_LOAD_PER_MIN +
            peakMinutes * ZONE_D_LOAD_PER_MIN

        val rawLoad = exerciseLoad + stepsLoad + elevatedHrLoad
        val strain = if (rawLoad <= 0.0) {
            0.0
        } else {
            val scaled = MAX_DAILY_LOAD * (
                ln(1.0 + rawLoad / STRAIN_LOG_SCALE) /
                    ln(1.0 + STRAIN_HIGH_DAY_LOAD / STRAIN_LOG_SCALE)
                )
            roundToOneDecimal(scaled.coerceIn(0.0, MAX_DAILY_LOAD))
        }

        val factors = buildList {
            if (exerciseMinutes != null) {
                add(
                    ScoreComponentDelta(
                        factor = "Exercise load",
                        actualValue = "${exerciseMinutes}m",
                        referenceValue = "×0.6/min",
                        deltaText = String.format(Locale.US, "+%.1f load", exerciseLoad),
                        impactPoints = roundToOneDecimal(exerciseLoad)
                    )
                )
            }
            if (stepsCount != null) {
                add(
                    ScoreComponentDelta(
                        factor = "Steps load",
                        actualValue = "$stepsCount",
                        referenceValue = "3.0/1k",
                        deltaText = String.format(Locale.US, "+%.1f load", stepsLoad),
                        impactPoints = roundToOneDecimal(stepsLoad)
                    )
                )
            }
            if (!hrSamples.isNullOrEmpty()) {
                val modMin = moderateMinutes.roundToLong()
                val vigPeakMin = (vigorousMinutes + peakMinutes).roundToLong()
                add(
                    ScoreComponentDelta(
                        factor = "HRR zone minutes",
                        actualValue = "Mod ${modMin}m · Vig ${vigPeakMin}m",
                        referenceValue = String.format(
                            Locale.US,
                            "≥%.0f / ≥%.0f bpm",
                            moderateThreshold,
                            vigorousThreshold
                        ),
                        deltaText = String.format(Locale.US, "+%.1f load", elevatedHrLoad),
                        impactPoints = roundToOneDecimal(elevatedHrLoad)
                    )
                )
            }
        }

        return strain to factors
    }

    private fun formatMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val hours = safe / 60L
        val mins = safe % 60L
        return if (hours > 0L) "${hours}h ${mins}m" else "${mins}m"
    }

    private fun formatPct(value: Double): String = String.format(Locale.US, "%.1f%%", value)

    private fun roundToOneDecimal(value: Double): Double = (value * 10.0).roundToLong() / 10.0
}
