package com.pulsevault.app.domain.scoring

import java.time.LocalDate
import kotlin.math.sqrt

/**
 * Computes rolling 14-day mean and population standard deviation strictly over prior days
 * in `[targetDate - 14d, targetDate - 1d]`.
 */
object BaselineCalculator {
    const val WINDOW_DAYS = 14L
    const val MIN_DAYS_REQUIRED = 3

    fun calculate(
        targetDate: LocalDate,
        history: List<HistoricalDayRecord>
    ): RollingBaseline {
        val windowStart = targetDate.minusDays(WINDOW_DAYS)
        val windowEnd = targetDate.minusDays(1)

        val prior = history
            .filter { record ->
                !record.date.isBefore(windowStart) && !record.date.isAfter(windowEnd)
            }
            .associateBy { it.date }
            .values
            .toList()

        val daysAvailable = prior.size
        val status = if (daysAvailable >= MIN_DAYS_REQUIRED) {
            BaselineStatus.READY
        } else {
            BaselineStatus.CALIBRATING
        }

        return RollingBaseline(
            status = status,
            daysAvailable = daysAvailable,
            minDaysRequired = MIN_DAYS_REQUIRED,
            windowDays = WINDOW_DAYS.toInt(),
            restingHr = computeStats(prior.mapNotNull { it.effectiveRestingHrBpm }),
            sleepMinutes = computeStats(prior.mapNotNull { it.sleepDurationMinutes?.toDouble() }),
            steps = computeStats(prior.mapNotNull { it.stepsCount?.toDouble() }),
            strainLoad = computeStats(prior.mapNotNull { it.strainScore })
        )
    }

    private fun computeStats(values: List<Double>): MetricBaseline? {
        if (values.isEmpty()) return null
        val n = values.size
        var sum = 0.0
        for (value in values) {
            sum += value
        }
        val mean = sum / n
        var varianceSum = 0.0
        for (value in values) {
            val diff = value - mean
            varianceSum += diff * diff
        }
        val stdDev = sqrt((varianceSum / n).coerceAtLeast(0.0))
        return MetricBaseline(mean = mean, stdDev = stdDev, sampleCount = n)
    }
}
