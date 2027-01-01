package com.pulsevault.app.domain.ai

import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.DailyScoreResult
import com.pulsevault.app.domain.scoring.MetricBaseline
import com.pulsevault.app.domain.scoring.RollingBaseline
import com.pulsevault.app.domain.scoring.ScoreExplanation
import com.pulsevault.app.domain.scoring.SleepStageBreakdown
import com.pulsevault.app.model.DailyTelemetryRecord
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class PayloadAnonymizerTest {

    @Test
    fun canonicalJson_emitsAllowListedNumbersAndStripsAllPiiAndTimestamps() {
        val secretEpoch = 1_798_651_234_567L
        val record = DailyTelemetryRecord(
            date = LocalDate.of(2026, 12, 30),
            latestHrBpm = 72L,
            minHrBpm = 49L,
            avgHrBpm = 64.5,
            maxHrBpm = 148L,
            hrSampleCount = 420,
            reportedRestingHrBpm = null,
            derivedRestingHrBpm = 53.4,
            sleepDurationMinutes = 445L,
            sleepSessionCount = 1,
            sleepStages = SleepStageBreakdown(deepMinutes = 92L, remMinutes = 104L, lightMinutes = 249L),
            stepsCount = 8750L,
            exerciseMinutes = 42L,
            exerciseSessionCount = 1,
            latestExerciseLabel = "Run with Alice at Home alice@example.com",
            spo2Percentage = 97.8,
            latestSystolicMmHg = 118.0,
            latestDiastolicMmHg = 75.0,
            latestBpEpochMs = secretEpoch,
            bpReadingCount = 1,
            lastSyncedInstant = Instant.ofEpochMilli(secretEpoch),
            score = DailyScoreResult(
                date = LocalDate.of(2026, 12, 30),
                recoveryScore = 82,
                sleepScore = 91,
                strainScore = 11.4,
                baseline = RollingBaseline(
                    status = BaselineStatus.READY,
                    daysAvailable = 14,
                    restingHr = MetricBaseline(mean = 55.2, stdDev = 1.8, sampleCount = 14)
                ),
                explanation = ScoreExplanation(
                    baselineStatus = BaselineStatus.READY,
                    baselineDaysAvailable = 14,
                    restingHrSource = null,
                    sleepFactors = emptyList(),
                    recoveryFactors = emptyList(),
                    strainFactors = emptyList()
                )
            )
        )

        val payload = PayloadAnonymizer.fromTelemetry(record)
        val json = PayloadAnonymizer.toCanonicalJson(payload, pretty = true)

        // Allow-listed numeric/status fields MUST be present
        assertTrue(json.contains("\"recovery_score\": 82"))
        assertTrue(json.contains("\"sleep_score\": 91"))
        assertTrue(json.contains("\"daily_load_score\": 11.4"))
        assertTrue(json.contains("\"derived_resting_hr_bpm\": 53.4"))
        assertTrue(json.contains("\"baseline_resting_hr_bpm\": 55.2"))
        assertTrue(json.contains("\"sleep_duration_minutes\": 445"))
        assertTrue(json.contains("\"sleep_deep_minutes\": 92"))
        assertTrue(json.contains("\"sleep_rem_minutes\": 104"))
        assertTrue(json.contains("\"steps_count\": 8750"))
        assertTrue(json.contains("\"exercise_minutes\": 42"))
        assertTrue(json.contains("\"spo2_percentage\": 97.8"))
        assertTrue(json.contains("\"baseline_status\": \"READY\""))
        assertTrue(json.contains("\"days_available\": 14"))

        // PII, dates, timestamps, titles, and identifiers MUST NEVER appear
        assertFalse(json.contains("Alice"))
        assertFalse(json.contains("Home"))
        assertFalse(json.contains("alice@example.com"))
        assertFalse(json.contains("2026-12-30"))
        assertFalse(json.contains(secretEpoch.toString()))
        assertFalse(json.contains("epoch"))
        assertFalse(json.contains("device"))
        assertFalse(json.contains("email"))
    }
}
