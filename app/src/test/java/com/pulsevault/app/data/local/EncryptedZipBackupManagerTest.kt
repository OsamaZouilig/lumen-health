package com.pulsevault.app.data.local

import net.lingala.zip4j.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class EncryptedZipBackupManagerTest {

    private val sampleBundle = BackupBundle(
        snapshots = listOf(
            DailySnapshotEntity(
                date = "2026-12-30",
                derivedRestingHrBpm = 56.4,
                reportedRestingHrBpm = 55.0,
                restingHrSource = "REPORTED",
                latestHrBpm = 68L,
                minHrBpm = 51L,
                avgHrBpm = 64.2,
                maxHrBpm = 148L,
                hrSampleCount = 920,
                sleepDurationMinutes = 460L,
                sleepSessionCount = 1,
                sleepStageSummaryJson = null,
                stepsCount = 8420L,
                exerciseMinutes = 45L,
                exerciseSessionCount = 1,
                latestExerciseLabel = "Morning Run",
                spo2Percentage = 97.6,
                latestSystolicMmHg = 118.0,
                latestDiastolicMmHg = 76.0,
                latestBpEpochMs = 1_798_650_000_000L,
                bpReadingCount = 1,
                lastSyncedEpochMs = 1_798_651_000_000L,
                hourlyStepsJson = "[0,100,400]",
                hrWaveformJson = "[60,64,72]",
                healthConnectWaterMl = 250
            )
        ),
        scores = listOf(
            DailyScoreEntity(
                date = "2026-12-30",
                recoveryScore = 84,
                sleepScore = 91,
                strainScore = 54.2,
                baselineRestingHrBpm = 57.1,
                baselineSleepMinutes = 445.0,
                baselineDaysAvailable = 10,
                baselineStatus = "READY",
                scoreExplanationJson = "{}"
            )
        ),
        waterEntries = listOf(
            WaterIntakeEntity(id = 1L, date = "2026-12-30", amountMl = 500, loggedEpochMs = 12345L)
        ),
        foodLogs = listOf(
            FoodLogEntity(
                id = 2L,
                dateIso = "2026-12-30",
                dateEpochDay = 20817L,
                mealType = "LUNCH",
                name = "Quinoa \"Bowl\"",
                calories = 620,
                proteinG = 34.5f,
                carbsG = 58.0f,
                fatG = 22.0f,
                servingLabel = "1 bowl",
                timestampMs = 23456L
            )
        ),
        journalEntries = listOf(
            JournalEntryEntity(dateIso = "2026-12-30", creatine = true, eveningStretch = true, updatedEpochMs = 34567L)
        ),
        nutritionProfile = NutritionProfileEntity(
            id = 1, sex = "FEMALE", ageYears = 29, heightCm = 166f, weightKg = 60f,
            activityLevel = "ACTIVE", goal = "MAINTAIN", useManualTargets = false,
            manualCaloriesKcal = 2100, manualProteinG = 120, manualCarbsG = 240, manualFatG = 70,
            proteinPct = 25, carbsPct = 45, fatPct = 30
        )
    )

    @Test
    fun exportAndImport_roundTripsAllEntitiesWithAes256Encryption() {
        val tempDir = Files.createTempDirectory("lumen-zip-test").toFile()
        try {
            val zipFile = tempDir.resolve("backup.zip")
            val exportRes = EncryptedZipBackupManager.exportEncryptedZip(
                bundle = sampleBundle,
                appVersion = "1.4.0",
                password = "StrongPassword123!".toCharArray(),
                outputFile = zipFile,
                exportedEpochMs = 1_800_000_000_000L
            )
            assertTrue(exportRes.isSuccess)
            assertTrue(zipFile.exists())

            val rawZip = ZipFile(zipFile)
            assertTrue(rawZip.isEncrypted)
            val entryNames = rawZip.fileHeaders.map { it.fileName }.toSet()
            assertTrue("metadata.json" in entryNames)
            assertTrue("backup_data.json" in entryNames)
            assertTrue("export_human.json" in entryNames)
            assertTrue("export_human.csv" in entryNames)

            val importRes = EncryptedZipBackupManager.importEncryptedZip(
                inputFile = zipFile,
                password = "StrongPassword123!".toCharArray()
            )
            assertTrue(importRes.isSuccess)
            val restored = importRes.getOrThrow()
            assertEquals(1, restored.snapshots.size)
            assertEquals(8420L, restored.snapshots[0].stepsCount)
            assertEquals(54.2, restored.scores[0].strainScore!!, 0.001)
            assertEquals(500, restored.waterEntries[0].amountMl)
            assertEquals("Quinoa \"Bowl\"", restored.foodLogs[0].name)
            assertTrue(restored.journalEntries[0].creatine)
            assertEquals(166f, restored.nutritionProfile?.heightCm)
            assertEquals(29, restored.nutritionProfile?.ageYears)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun import_rejectsWrongPassword() {
        val tempDir = Files.createTempDirectory("lumen-zip-wrong").toFile()
        try {
            val zipFile = tempDir.resolve("backup.zip")
            EncryptedZipBackupManager.exportEncryptedZip(
                bundle = sampleBundle,
                appVersion = "1.4.0",
                password = "CorrectPassword!".toCharArray(),
                outputFile = zipFile
            )
            val wrongRes = EncryptedZipBackupManager.importEncryptedZip(
                inputFile = zipFile,
                password = "WrongPassword!".toCharArray()
            )
            assertTrue(wrongRes.isFailure)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun export_rejectsShortPassword() {
        val tempDir = Files.createTempDirectory("lumen-zip-short").toFile()
        try {
            val zipFile = tempDir.resolve("backup.zip")
            val res = EncryptedZipBackupManager.exportEncryptedZip(
                bundle = sampleBundle,
                appVersion = "1.4.0",
                password = "short".toCharArray(),
                outputFile = zipFile
            )
            assertTrue(res.isFailure)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
