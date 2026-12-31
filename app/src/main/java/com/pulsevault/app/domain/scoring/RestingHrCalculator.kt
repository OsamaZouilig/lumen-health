package com.pulsevault.app.domain.scoring

import com.pulsevault.app.model.HeartRateSample
import com.pulsevault.app.model.SleepSession
import kotlin.math.ceil
import kotlin.math.roundToLong

/**
 * Pure deterministic calculator for resting heart rate.
 *
 * Uses Health Connect's reported resting HR when valid; always computes a sleep-window
 * (or full-day fallback) 10th-percentile average from raw samples when >= 20 valid samples
 * (30–220 bpm) are available.
 */
object RestingHrCalculator {
    const val MIN_VALID_BPM = 30L
    const val MAX_VALID_BPM = 220L
    const val MIN_SAMPLE_COUNT = 20
    const val P10_FRACTION = 0.10

    fun calculate(
        reportedRestingHrBpm: Long?,
        heartRateSamples: List<HeartRateSample>?,
        sleepSessions: List<SleepSession>?
    ): RestingHrResult {
        val reported = reportedRestingHrBpm
            ?.takeIf { it in MIN_VALID_BPM..MAX_VALID_BPM }
            ?.toDouble()

        val validSamples = heartRateSamples
            .orEmpty()
            .filter { it.bpm in MIN_VALID_BPM..MAX_VALID_BPM }

        val primarySleep = sleepSessions
            .orEmpty()
            .filter { !it.totalDuration.isZero && !it.totalDuration.isNegative }
            .maxByOrNull { it.totalDuration }

        val sleepSamples = if (primarySleep != null) {
            validSamples.filter { sample ->
                !sample.timestamp.isBefore(primarySleep.startTime) &&
                    !sample.timestamp.isAfter(primarySleep.endTime)
            }
        } else {
            emptyList()
        }

        val (selectedPool, derivedSource) = when {
            sleepSamples.size >= MIN_SAMPLE_COUNT -> sleepSamples to RestingHrSource.DERIVED_SLEEP_P10
            validSamples.size >= MIN_SAMPLE_COUNT -> validSamples to RestingHrSource.DERIVED_DAY_P10
            else -> emptyList<HeartRateSample>() to null
        }

        val derivedBpm = if (selectedPool.isNotEmpty()) {
            computeLowestPercentileMean(selectedPool.map { it.bpm }, P10_FRACTION)
        } else {
            null
        }

        val effectiveSource = if (reported != null) RestingHrSource.REPORTED else derivedSource
        return RestingHrResult(
            reportedBpm = reported,
            derivedBpm = derivedBpm,
            source = effectiveSource,
            sampleCountUsed = selectedPool.size
        )
    }

    private fun computeLowestPercentileMean(values: List<Long>, fraction: Double): Double {
        val sorted = values.sorted()
        val takeCount = maxOf(1, ceil(sorted.size * fraction).toInt()).coerceAtMost(sorted.size)
        var sum = 0.0
        for (i in 0 until takeCount) {
            sum += sorted[i]
        }
        return roundToOneDecimal(sum / takeCount)
    }

    private fun roundToOneDecimal(value: Double): Double = (value * 10.0).roundToLong() / 10.0
}
