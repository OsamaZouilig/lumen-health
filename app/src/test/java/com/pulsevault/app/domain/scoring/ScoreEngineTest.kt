package com.pulsevault.app.domain.scoring

import com.pulsevault.app.model.DailyBiometricSnapshot
import com.pulsevault.app.model.ExerciseSession
import com.pulsevault.app.model.HeartRateSample
import com.pulsevault.app.model.SleepSession
import com.pulsevault.app.model.SleepStage
import com.pulsevault.app.model.SleepStageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class ScoreEngineTest {

    private val date = LocalDate.of(2026, 12, 30)
    private val sleepStart = Instant.parse("2026-12-30T00:00:00Z")

    private val readyZeroVarBaseline = RollingBaseline(
        status = BaselineStatus.READY,
        daysAvailable = 7,
        restingHr = MetricBaseline(mean = 56.0, stdDev = 0.0, sampleCount = 7),
        sleepMinutes = MetricBaseline(mean = 480.0, stdDev = 0.0, sampleCount = 7),
        steps = MetricBaseline(mean = 8000.0, stdDev = 500.0, sampleCount = 7),
        strainLoad = MetricBaseline(mean = 10.0, stdDev = 2.0, sampleCount = 7)
    )

    @Test
    fun calibratingBaseline_returnsNullRecoveryAndComputesSleepAndStrain() {
        val snapshot = DailyBiometricSnapshot(
            date = date,
            sleepSessions = listOf(
                SleepSession(
                    startTime = sleepStart,
                    endTime = sleepStart.plus(Duration.ofHours(8)),
                    totalDuration = Duration.ofHours(8)
                )
            ),
            stepsCount = 6500L
        )
        val resting = RestingHrResult(
            reportedBpm = null,
            derivedBpm = 55.0,
            source = RestingHrSource.DERIVED_SLEEP_P10,
            sampleCountUsed = 40
        )
        val calibrating = RollingBaseline(status = BaselineStatus.CALIBRATING, daysAvailable = 1)

        val result = ScoreEngine.evaluate(snapshot, resting, calibrating)

        assertNull(result.recoveryScore)
        assertEquals(100, result.sleepScore)
        assertNotNull(result.strainScore)
        assertTrue(result.strainScore!! in 0.0..100.0)
        assertTrue(result.explanation.recoveryFactors.first().deltaText.contains("Calibrating (1/3)"))
    }

    @Test
    fun missingSpo2_andMissingSleepStages_computeCleanly() {
        val snapshot = DailyBiometricSnapshot(
            date = date,
            sleepSessions = listOf(
                SleepSession(
                    startTime = sleepStart,
                    endTime = sleepStart.plus(Duration.ofHours(6)),
                    totalDuration = Duration.ofHours(6),
                    stages = emptyList()
                )
            ),
            stepsCount = 5000L,
            spo2Percentage = null
        )
        val resting = RestingHrResult(
            reportedBpm = null,
            derivedBpm = 53.5, // -2.5 bpm better than 56.0 baseline
            source = RestingHrSource.DERIVED_SLEEP_P10,
            sampleCountUsed = 50
        )

        val result = ScoreEngine.evaluate(snapshot, resting, readyZeroVarBaseline)

        // Duration-only fallback: 360 / 480 = 75
        assertEquals(75, result.sleepScore)
        // RHR sub: 75 - (-2.5 / 2.5)*15 = 90; Sleep: 75; weights 0.50 + 0.35 normalized -> 83.8 -> 84
        assertEquals(84, result.recoveryScore)
        assertTrue(result.explanation.sleepFactors.any { it.deltaText.contains("fallback") })
    }

    @Test
    fun sleepStagesBoostAndStrainBoundsAreEnforced() {
        val snapshot = DailyBiometricSnapshot(
            date = date,
            heartRateSamples = (0 until 120).map { i ->
                HeartRateSample(sleepStart.plusSeconds(i * 60L), 140L)
            },
            sleepSessions = listOf(
                SleepSession(
                    startTime = sleepStart,
                    endTime = sleepStart.plus(Duration.ofHours(8)),
                    totalDuration = Duration.ofHours(8),
                    stages = listOf(
                        SleepStage(sleepStart, sleepStart.plus(Duration.ofMinutes(100)), SleepStageType.DEEP),
                        SleepStage(sleepStart.plus(Duration.ofMinutes(100)), sleepStart.plus(Duration.ofMinutes(200)), SleepStageType.REM),
                        SleepStage(sleepStart.plus(Duration.ofMinutes(200)), sleepStart.plus(Duration.ofMinutes(480)), SleepStageType.LIGHT)
                    )
                )
            ),
            stepsCount = 30_000L,
            exerciseSessions = listOf(
                ExerciseSession(
                    title = "Long Run",
                    exerciseType = "Running",
                    startTime = sleepStart.plus(Duration.ofHours(10)),
                    endTime = sleepStart.plus(Duration.ofHours(12)),
                    duration = Duration.ofMinutes(120)
                )
            ),
            spo2Percentage = 98.0
        )
        val resting = RestingHrResult(
            reportedBpm = 56.0,
            derivedBpm = 55.0,
            source = RestingHrSource.REPORTED,
            sampleCountUsed = 120
        )

        val result = ScoreEngine.evaluate(snapshot, resting, readyZeroVarBaseline)

        assertEquals(100, result.sleepScore)
        assertNotNull(result.recoveryScore)
        assertTrue(result.recoveryScore!! in 0..100)
        assertNotNull(result.strainScore)
        assertTrue(result.strainScore!! in 0.0..100.0)
        assertEquals(100.0, result.strainScore!!, 0.001)
    }

    @Test
    fun lowActivityRealDataProfile_producesRealisticLowStrain() {
        val samples = (0 until 1169).map { minute ->
            val bpm = when {
                minute < 50 -> 94L + (minute % 29L) // ~50 transient samples up to 122 bpm
                else -> 66L + (minute % 22L) // sedentary 66–87 bpm
            }
            HeartRateSample(sleepStart.plusSeconds(minute * 60L), bpm)
        }
        val snapshot = DailyBiometricSnapshot(
            date = date,
            heartRateSamples = samples,
            stepsCount = 1_058L,
            exerciseSessions = null
        )
        val resting = RestingHrResult(
            reportedBpm = null,
            derivedBpm = 62.1,
            source = RestingHrSource.DERIVED_SLEEP_P10,
            sampleCountUsed = 360
        )

        val result = ScoreEngine.evaluate(snapshot, resting, readyZeroVarBaseline)

        assertNotNull(result.strainScore)
        assertTrue(
            "Expected low daily load in 14.0..32.0, got ${result.strainScore}",
            result.strainScore!! in 14.0..32.0
        )
    }

    @Test
    fun heavyWorkoutDay_producesHighStrainInTargetRange() {
        val samples = buildList {
            for (m in 0 until 45) {
                add(HeartRateSample(sleepStart.plusSeconds(m * 60L), 145L))
            }
            for (m in 45 until 70) {
                add(HeartRateSample(sleepStart.plusSeconds(m * 60L), 165L))
            }
            for (m in 70 until 600) {
                add(HeartRateSample(sleepStart.plusSeconds(m * 60L), 68L + (m % 15L)))
            }
        }
        val snapshot = DailyBiometricSnapshot(
            date = date,
            heartRateSamples = samples,
            stepsCount = 14_000L,
            exerciseSessions = listOf(
                ExerciseSession(
                    title = "Tempo Run",
                    exerciseType = "Running",
                    startTime = sleepStart,
                    endTime = sleepStart.plus(Duration.ofMinutes(75)),
                    duration = Duration.ofMinutes(75)
                )
            )
        )
        val resting = RestingHrResult(
            reportedBpm = 56.0,
            derivedBpm = 55.5,
            source = RestingHrSource.REPORTED,
            sampleCountUsed = 120
        )

        val result = ScoreEngine.evaluate(snapshot, resting, readyZeroVarBaseline)

        assertNotNull(result.strainScore)
        assertTrue(
            "Expected heavy workout daily load in 65.0..94.0, got ${result.strainScore}",
            result.strainScore!! in 65.0..94.0
        )
    }
}
