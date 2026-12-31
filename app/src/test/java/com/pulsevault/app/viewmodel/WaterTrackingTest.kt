package com.pulsevault.app.viewmodel

import com.pulsevault.app.data.HealthDataSource
import com.pulsevault.app.data.HealthRepository
import com.pulsevault.app.data.HealthSdkStatus
import com.pulsevault.app.data.local.DailyScoreEntity
import com.pulsevault.app.data.local.DailySnapshotEntity
import com.pulsevault.app.data.local.FoodLogEntity
import com.pulsevault.app.data.local.JournalEntryEntity
import com.pulsevault.app.data.local.LocalBiometricStore
import com.pulsevault.app.data.local.WaterIntakeEntity
import com.pulsevault.app.data.settings.InMemoryAppSettingsStore
import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.model.DailyBiometricSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class WaterTrackingTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedInstant = Instant.parse("2026-12-30T14:00:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun logUndoGoalExportAndDelete_workEndToEnd() = runTest {
        val store = InMemoryWaterStore()
        val settingsStore = InMemoryAppSettingsStore()
        val repo = HealthRepository(NoOpHealthSource(), store, fixedClock)
        val viewModel = DashboardViewModel(
            repository = repo,
            clock = fixedClock,
            appSettingsStore = settingsStore
        )
        advanceUntilIdle()

        viewModel.logWater(250)
        viewModel.logWater(500)
        advanceUntilIdle()

        assertEquals(750, viewModel.waterSummary.value.totalIntakeMl)
        assertEquals(2, viewModel.waterSummary.value.entryCount)
        assertEquals(0.375f, viewModel.waterSummary.value.progressFraction, 0.001f)

        viewModel.updateWaterGoalMl(2500)
        assertEquals(2500, viewModel.waterSummary.value.goalMl)
        assertEquals(2500, settingsStore.load().dailyWaterGoalMl)
        assertEquals(0.30f, viewModel.waterSummary.value.progressFraction, 0.001f)

        // Ensure snapshot row exists so export includes water_intake_ml
        store.upsertDay(
            snapshot = DailySnapshotEntity(
                date = "2026-12-30",
                derivedRestingHrBpm = null,
                reportedRestingHrBpm = null,
                restingHrSource = null,
                latestHrBpm = null,
                minHrBpm = null,
                avgHrBpm = null,
                maxHrBpm = null,
                hrSampleCount = 0,
                sleepDurationMinutes = null,
                sleepSessionCount = 0,
                sleepStageSummaryJson = null,
                stepsCount = 1200L,
                exerciseMinutes = null,
                exerciseSessionCount = 0,
                latestExerciseLabel = null,
                spo2Percentage = null,
                latestSystolicMmHg = null,
                latestDiastolicMmHg = null,
                latestBpEpochMs = null,
                bpReadingCount = 0,
                lastSyncedEpochMs = fixedInstant.toEpochMilli()
            ),
            score = DailyScoreEntity(
                date = "2026-12-30",
                recoveryScore = null,
                sleepScore = null,
                strainScore = 2.1,
                baselineRestingHrBpm = null,
                baselineSleepMinutes = null,
                baselineDaysAvailable = 0,
                baselineStatus = "CALIBRATING",
                scoreExplanationJson = "{}"
            )
        )

        val json = viewModel.exportLocalDataJson()
        val csv = viewModel.exportLocalDataCsv()
        assertTrue(json.contains("\"water_intake_ml\": 750"))
        assertTrue(csv.contains(",750,"))

        viewModel.undoLastWaterEntry()
        advanceUntilIdle()
        assertEquals(250, viewModel.waterSummary.value.totalIntakeMl)
        assertEquals(1, viewModel.waterSummary.value.entryCount)

        viewModel.deleteAllLocalData()
        advanceUntilIdle()
        assertEquals(0, viewModel.waterSummary.value.totalIntakeMl)
        assertEquals(0, viewModel.waterSummary.value.entryCount)
        assertTrue(store.getAllWaterEntries().isEmpty())
    }

    private class InMemoryWaterStore : LocalBiometricStore {
        private val snapshots = linkedMapOf<String, DailySnapshotEntity>()
        private val scores = linkedMapOf<String, DailyScoreEntity>()
        private val water = mutableListOf<WaterIntakeEntity>()
        private var nextId = 1L

        override suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity) {
            snapshots[snapshot.date] = snapshot
            scores[score.date] = score
        }

        override suspend fun getSnapshot(dateIso: String): DailySnapshotEntity? = snapshots[dateIso]
        override suspend fun getLatestSnapshot(): DailySnapshotEntity? = snapshots.values.maxByOrNull { it.date }
        override suspend fun getSnapshotsBetween(startDateIso: String, endDateIso: String): List<DailySnapshotEntity> =
            snapshots.values.filter { it.date in startDateIso..endDateIso }.sortedBy { it.date }
        override suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity> =
            snapshots.values.sortedByDescending { it.date }.take(limit)
        override suspend fun getScore(dateIso: String): DailyScoreEntity? = scores[dateIso]
        override suspend fun getScoresBetween(startDateIso: String, endDateIso: String): List<DailyScoreEntity> =
            scores.values.filter { it.date in startDateIso..endDateIso }.sortedBy { it.date }
        override suspend fun getRecentScores(limit: Int): List<DailyScoreEntity> =
            scores.values.sortedByDescending { it.date }.take(limit)
        override suspend fun insertWaterEntry(entry: WaterIntakeEntity) {
            water.add(entry.copy(id = nextId++))
        }
        override suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity> =
            water.filter { it.date == dateIso }
        override suspend fun getAllWaterEntries(): List<WaterIntakeEntity> = water.toList()
        override suspend fun deleteLatestWaterEntryForDate(dateIso: String) {
            val idx = water.indexOfLast { it.date == dateIso }
            if (idx >= 0) water.removeAt(idx)
        }
        override suspend fun insertFoodLog(entry: FoodLogEntity): Long = 1L
        override suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity> = emptyList()
        override suspend fun getAllFoodLogs(): List<FoodLogEntity> = emptyList()
        override suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity> = emptyList()
        override suspend fun deleteFoodLogById(id: Long) = Unit
        override suspend fun upsertJournalEntry(entry: JournalEntryEntity) = Unit
        override suspend fun getJournalEntry(dateIso: String): JournalEntryEntity? = null
        override suspend fun getAllJournalEntries(): List<JournalEntryEntity> = emptyList()
        override suspend fun clearAll() {
            snapshots.clear()
            scores.clear()
            water.clear()
        }
    }

    private class NoOpHealthSource : HealthDataSource {
        override fun checkSdkStatus(): HealthSdkStatus = HealthSdkStatus.AVAILABLE
        override fun requiredPermissions(): Set<String> = emptySet()
        override fun metricPermissionMap(): Map<BiometricMetric, String> = emptyMap()
        override suspend fun getGrantedPermissions(): Result<Set<String>> = Result.success(emptySet())
        override suspend fun readDailySnapshot(date: LocalDate): Result<DailyBiometricSnapshot> =
            Result.success(DailyBiometricSnapshot(date = date))
    }
}
