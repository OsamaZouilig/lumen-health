package com.pulsevault.app.data.local

import org.junit.Assert.assertTrue
import org.junit.Test

class LocalDataExporterTest {

    private val snapshot = DailySnapshotEntity(
        date = "2026-12-30",
        derivedRestingHrBpm = 58.2,
        reportedRestingHrBpm = null,
        restingHrSource = "DERIVED_SLEEP_P10",
        latestHrBpm = 72L,
        minHrBpm = 54L,
        avgHrBpm = 68.5,
        maxHrBpm = 128L,
        hrSampleCount = 900,
        sleepDurationMinutes = 435L,
        sleepSessionCount = 1,
        sleepStageSummaryJson = null,
        stepsCount = 6250L,
        exerciseMinutes = 30L,
        exerciseSessionCount = 1,
        latestExerciseLabel = "Walking",
        spo2Percentage = 98.1,
        latestSystolicMmHg = null,
        latestDiastolicMmHg = null,
        latestBpEpochMs = null,
        bpReadingCount = 0,
        lastSyncedEpochMs = 1_798_651_234_567L,
        healthConnectWaterMl = 250
    )

    private val score = DailyScoreEntity(
        date = "2026-12-30",
        recoveryScore = 81,
        sleepScore = 89,
        strainScore = 6.4,
        baselineRestingHrBpm = 59.0,
        baselineSleepMinutes = 420.0,
        baselineDaysAvailable = 7,
        baselineStatus = "READY",
        scoreExplanationJson = "{}"
    )

    private val waterEntries = listOf(
        WaterIntakeEntity(id = 1, date = "2026-12-30", amountMl = 250, loggedEpochMs = 1000L),
        WaterIntakeEntity(id = 2, date = "2026-12-30", amountMl = 500, loggedEpochMs = 2000L)
    )

    @Test
    fun exportAsJson_containsWellnessNoticeMetricsAndWater() {
        val json = LocalDataExporter.exportAsJson(listOf(snapshot), listOf(score), waterEntries)

        assertTrue(json.contains("\"lumen_health_export_v2\""))
        assertTrue(json.contains("not a medical device"))
        assertTrue(json.contains("\"steps_count\": 6250"))
        assertTrue(json.contains("\"derived_resting_hr_bpm\": 58.2"))
        assertTrue(json.contains("\"water_intake_ml\": 1000"))
        assertTrue(json.contains("\"recovery_score\": 81"))
        assertTrue(json.contains("\"daily_load_score\": 6.4"))
        assertTrue(json.contains("\"water_entries\""))
    }

    @Test
    fun exportAsCsv_emitsValidHeaderAndNullSafeRowWithWater() {
        val csv = LocalDataExporter.exportAsCsv(listOf(snapshot), listOf(score), waterEntries)
        val lines = csv.trim().lines()

        assertTrue(lines.size == 2)
        assertTrue(lines[0].contains("water_intake_ml"))
        assertTrue(lines[1].startsWith("2026-12-30,6250,58.2,,54,68.5,128,900,435,30,98.1,1000,81,89,6.4,7,READY"))
    }
}
