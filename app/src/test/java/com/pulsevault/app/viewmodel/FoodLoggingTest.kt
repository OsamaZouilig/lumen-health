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
import com.pulsevault.app.domain.nutrition.MealType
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
class FoodLoggingTest {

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
    fun logFilterAggregatePastDayExportDeleteAndWipe_workEndToEnd() = runTest {
        val store = InMemoryFoodStore()
        val settingsStore = InMemoryAppSettingsStore()
        val repo = HealthRepository(NoOpHealthSource(), store, fixedClock)
        val viewModel = DashboardViewModel(
            repository = repo,
            clock = fixedClock,
            appSettingsStore = settingsStore
        )
        advanceUntilIdle()

        val dec28 = LocalDate.of(2026, 12, 28)
        val dec30 = LocalDate.of(2026, 12, 30)

        // Seed snapshot rows so SAF JSON/CSV day rows include aggregated food columns.
        store.upsertDay(
            snapshot = DailySnapshotEntity(
                date = dec30.toString(),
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
                stepsCount = 3000L,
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
                date = dec30.toString(),
                recoveryScore = null,
                sleepScore = null,
                strainScore = 3.2,
                baselineRestingHrBpm = null,
                baselineSleepMinutes = null,
                baselineDaysAvailable = 0,
                baselineStatus = "CALIBRATING",
                scoreExplanationJson = "{}"
            )
        )

        viewModel.logFood(dec30, MealType.BREAKFAST, "Oatmeal", 380, 14f, 62f, 8f, "1 bowl")
        viewModel.logFood(dec30, MealType.LUNCH, "Chicken salad", 520, 42f, 24f, 26f, "1 plate")
        viewModel.logFood(dec30, MealType.BREAKFAST, "Oatmeal", 380, 14f, 62f, 8f, "1 bowl")
        viewModel.logFood(dec28, MealType.DINNER, "Salmon & rice", 680, 46f, 58f, 28f, "250 g")
        advanceUntilIdle()

        val todayFood = viewModel.dayHistoryState.value.foodByDate.getValue(dec30)
        assertEquals(3, todayFood.entries.size)
        assertEquals(1280, todayFood.totalCalories)
        assertEquals(70f, todayFood.totalProteinG, 0.01f)
        assertEquals(148f, todayFood.totalCarbsG, 0.01f)
        assertEquals(42f, todayFood.totalFatG, 0.01f)
        assertEquals(2, todayFood.entriesForMeal(MealType.BREAKFAST).size)
        assertEquals(1, todayFood.entriesForMeal(MealType.LUNCH).size)

        // Past-day isolation
        val pastFood = viewModel.dayHistoryState.value.foodByDate.getValue(dec28)
        assertEquals(1, pastFood.entries.size)
        assertEquals(680, pastFood.totalCalories)

        // Recent foods deduplication ("Oatmeal" appears once even though logged twice)
        val recents = viewModel.dayHistoryState.value.recentFoods
        assertEquals(3, recents.size)
        assertEquals(1, recents.count { it.name == "Oatmeal" })

        // SAF JSON & CSV exports include food_logs and daily macro totals
        val json = viewModel.exportLocalDataJson()
        val csv = viewModel.exportLocalDataCsv()
        assertTrue(json.contains("\"food_logs\""))
        assertTrue(json.contains("\"food_calories_kcal\": 1280"))
        assertTrue(json.contains("\"Chicken salad\""))
        assertTrue(json.contains("\"Salmon & rice\""))
        assertTrue(csv.lines().first().contains("food_calories_kcal,food_protein_g,food_carbs_g,food_fat_g"))
        assertTrue(csv.contains(",1280,70.0,148.0,42.0"))

        // Delete a single entry
        val lunchId = todayFood.entriesForMeal(MealType.LUNCH).first().id
        viewModel.deleteFoodLog(lunchId, dec30)
        advanceUntilIdle()
        assertEquals(760, viewModel.dayHistoryState.value.foodByDate.getValue(dec30).totalCalories)

        // Wipe on deleteAllLocalData
        viewModel.deleteAllLocalData()
        advanceUntilIdle()
        assertTrue(store.getAllFoodLogs().isEmpty())
        assertTrue(viewModel.dayHistoryState.value.foodByDate.isEmpty())
        assertTrue(viewModel.dayHistoryState.value.recentFoods.isEmpty())
    }

    private class InMemoryFoodStore : LocalBiometricStore {
        private val snapshots = linkedMapOf<String, DailySnapshotEntity>()
        private val scores = linkedMapOf<String, DailyScoreEntity>()
        private val water = mutableListOf<WaterIntakeEntity>()
        private val foods = mutableListOf<FoodLogEntity>()
        private var nextFoodId = 1L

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
            water.add(entry)
        }
        override suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity> =
            water.filter { it.date == dateIso }
        override suspend fun getAllWaterEntries(): List<WaterIntakeEntity> = water.toList()
        override suspend fun deleteLatestWaterEntryForDate(dateIso: String) = Unit
        override suspend fun insertFoodLog(entry: FoodLogEntity): Long {
            val id = nextFoodId++
            foods.add(entry.copy(id = id))
            return id
        }
        override suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity> =
            foods.filter { it.dateIso == dateIso }
        override suspend fun getAllFoodLogs(): List<FoodLogEntity> = foods.toList()
        override suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity> =
            foods.sortedWith(compareByDescending<FoodLogEntity> { it.timestampMs }.thenByDescending { it.id }).take(limit)
        override suspend fun deleteFoodLogById(id: Long) {
            foods.removeAll { it.id == id }
        }
        override suspend fun upsertJournalEntry(entry: JournalEntryEntity) = Unit
        override suspend fun getJournalEntry(dateIso: String): JournalEntryEntity? = null
        override suspend fun getAllJournalEntries(): List<JournalEntryEntity> = emptyList()
        override suspend fun clearAll() {
            snapshots.clear()
            scores.clear()
            water.clear()
            foods.clear()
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
