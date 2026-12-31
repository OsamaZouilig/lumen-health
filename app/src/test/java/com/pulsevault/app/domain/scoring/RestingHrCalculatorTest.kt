package com.pulsevault.app.domain.scoring

import com.pulsevault.app.model.HeartRateSample
import com.pulsevault.app.model.SleepSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant

class RestingHrCalculatorTest {

    private val sleepStart = Instant.parse("2026-12-30T00:00:00Z")
    private val sleepEnd = Instant.parse("2026-12-30T07:00:00Z")
    private val primarySleep = SleepSession(
        startTime = sleepStart,
        endTime = sleepEnd,
        totalDuration = Duration.ofHours(7)
    )

    @Test
    fun sleepWindowFiltering_ignoresDaytimeSamplesAndComputesP10() {
        val samples = mutableListOf<HeartRateSample>()
        // 20 valid sleep samples: two at 48/50 bpm (lowest 10% = 2 samples -> avg 49.0), rest 56–74
        for (i in 0 until 20) {
            val bpm = when (i) {
                0 -> 48L
                1 -> 50L
                else -> 56L + i
            }
            samples += HeartRateSample(sleepStart.plusSeconds(i * 600L), bpm)
        }
        // Daytime samples lower than sleep (should be ignored because sleep window has >= 20 samples)
        samples += HeartRateSample(sleepEnd.plusSeconds(3600L), 40L)
        samples += HeartRateSample(sleepEnd.plusSeconds(7200L), 145L)

        val result = RestingHrCalculator.calculate(
            reportedRestingHrBpm = null,
            heartRateSamples = samples,
            sleepSessions = listOf(primarySleep)
        )

        assertNull(result.reportedBpm)
        assertEquals(49.0, result.derivedBpm!!, 0.001)
        assertEquals(49.0, result.effectiveBpm!!, 0.001)
        assertEquals(RestingHrSource.DERIVED_SLEEP_P10, result.source)
        assertEquals(20, result.sampleCountUsed)
    }

    @Test
    fun noisyOutliers_areExcludedBeforeP10Calculation() {
        val samples = mutableListOf<HeartRateSample>()
        // Invalid outliers (< 30 and > 220)
        samples += HeartRateSample(sleepStart.plusSeconds(10L), 0L)
        samples += HeartRateSample(sleepStart.plusSeconds(20L), 25L)
        samples += HeartRateSample(sleepStart.plusSeconds(30L), 250L)
        samples += HeartRateSample(sleepStart.plusSeconds(40L), 300L)
        // Exactly 20 valid samples starting at 52 bpm
        for (i in 0 until 20) {
            samples += HeartRateSample(sleepStart.plusSeconds(60L + i * 300L), 52L + i)
        }

        val result = RestingHrCalculator.calculate(
            reportedRestingHrBpm = null,
            heartRateSamples = samples,
            sleepSessions = listOf(primarySleep)
        )

        // Lowest 10% of 20 = 2 samples -> (52 + 53) / 2 = 52.5
        assertEquals(52.5, result.derivedBpm!!, 0.001)
        assertEquals(RestingHrSource.DERIVED_SLEEP_P10, result.source)
    }

    @Test
    fun fewerThan20ValidSamples_returnsNullDerived() {
        val samples = (0 until 19).map { i ->
            HeartRateSample(sleepStart.plusSeconds(i * 300L), 55L + i)
        }

        val result = RestingHrCalculator.calculate(
            reportedRestingHrBpm = null,
            heartRateSamples = samples,
            sleepSessions = listOf(primarySleep)
        )

        assertNull(result.derivedBpm)
        assertNull(result.effectiveBpm)
        assertNull(result.source)
        assertEquals(0, result.sampleCountUsed)
    }

    @Test
    fun noSleepSession_fallsBackToFullDayP10() {
        val samples = (0 until 30).map { i ->
            HeartRateSample(sleepEnd.plusSeconds(i * 300L), 50L + i)
        }

        val result = RestingHrCalculator.calculate(
            reportedRestingHrBpm = null,
            heartRateSamples = samples,
            sleepSessions = emptyList()
        )

        // Lowest 10% of 30 = 3 samples -> (50 + 51 + 52) / 3 = 51.0
        assertEquals(51.0, result.derivedBpm!!, 0.001)
        assertEquals(RestingHrSource.DERIVED_DAY_P10, result.source)
        assertEquals(30, result.sampleCountUsed)
    }

    @Test
    fun reportedRestingHr_isPreferredOverDerived() {
        val samples = (0 until 20).map { i ->
            HeartRateSample(sleepStart.plusSeconds(i * 300L), 55L + i)
        }

        val result = RestingHrCalculator.calculate(
            reportedRestingHrBpm = 52L,
            heartRateSamples = samples,
            sleepSessions = listOf(primarySleep)
        )

        assertEquals(52.0, result.reportedBpm!!, 0.001)
        assertEquals(55.5, result.derivedBpm!!, 0.001)
        assertEquals(52.0, result.effectiveBpm!!, 0.001)
        assertEquals(RestingHrSource.REPORTED, result.source)
    }
}
