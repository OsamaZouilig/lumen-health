package com.pulsevault.app.domain.wellness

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
import com.pulsevault.app.viewmodel.DashboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class WellnessIntelligenceTest {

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
    fun sleepNeed_calculatesBaseStrainDebtAndNapCreditWithBounds() {
        // Base 480 + load(50 * 0.60 = 30) + debt((60+60)*0.35 = 42) - nap(20) = 532
        val result = WellnessIntelligence.calculateSleepNeed(
            baselineSleepMinutes = 480.0,
            todayStrainScore = 50.0,
            prior7DaySleepMinutes = listOf(420L, 420L, 490L),
            napMinutesToday = 20L
        )
        assertEquals(480, result.baseNeedMinutes)
        assertEquals(30, result.strainBonusMinutes)
        assertEquals(42, result.sleepDebtMinutes)
        assertEquals(20, result.napCreditMinutes)
        assertEquals(532, result.recommendedMinutes)

        // Extreme debt is capped at 180 min and recommended at 660 min
        val extreme = WellnessIntelligence.calculateSleepNeed(
            baselineSleepMinutes = 540.0,
            todayStrainScore = 100.0,
            prior7DaySleepMinutes = List(7) { 240L },
            napMinutesToday = 0L
        )
        assertEquals(WellnessIntelligence.MAX_SLEEP_DEBT_MINUTES, extreme.sleepDebtMinutes)
        assertEquals(WellnessIntelligence.MAX_STRAIN_BONUS_MINUTES, extreme.strainBonusMinutes)
        assertEquals(WellnessIntelligence.MAX_RECOMMENDED_SLEEP_MINUTES, extreme.recommendedMinutes)
    }

    @Test
    fun weeklyCardioPoints_rolling7DayWindowAndDailyCap() {
        val inputs = (1..9).map { day ->
            DailyCardioInput(
                dateIso = "2026-12-0$day",
                strainScore = if (day >= 3) 55.0 else 95.0,
                exerciseMinutes = 40L,
                stepsCount = 8_000L
            )
        }
        val result = WellnessIntelligence.calculateWeeklyCardioPoints(inputs)
        // Only the last 7 days are included (days 3..9)
        assertEquals(7, result.dailyPoints.size)
        assertEquals("2026-12-03", result.dailyPoints.first().first)
        assertEquals("2026-12-09", result.dailyPoints.last().first)
        assertEquals(7, result.activeDaysCount)
        assertTrue(result.totalPoints in 100..245)

        // Daily cap check
        val extreme = WellnessIntelligence.calculateWeeklyCardioPoints(
            listOf(DailyCardioInput("2026-12-30", 100.0, 240L, 40_000L))
        )
        assertEquals(WellnessIntelligence.MAX_DAILY_CARDIO_POINTS, extreme.totalPoints)
    }

    @Test
    fun journal_togglePersistExportAndWipeOnDelete() = runTest {
        val store = InMemoryJournalStore()
        val settings = InMemoryAppSettingsStore()
        val repo = HealthRepository(NoOpSource(), store, fixedClock)
        val viewModel = DashboardViewModel(repo, fixedClock, appSettingsStore = settings)
        advanceUntilIdle()

        val dec30 = LocalDate.of(2026, 12, 30)
        store.upsertDay(
            snapshot = DailySnapshotEntity(
                date = dec30.toString(),
                derivedRestingHrBpm = null, reportedRestingHrBpm = null, restingHrSource = null,
                latestHrBpm = null, minHrBpm = null, avgHrBpm = null, maxHrBpm = null, hrSampleCount = 0,
                sleepDurationMinutes = null, sleepSessionCount = 0, sleepStageSummaryJson = null,
                stepsCount = 4000L, exerciseMinutes = null, exerciseSessionCount = 0, latestExerciseLabel = null,
                spo2Percentage = null, latestSystolicMmHg = null, latestDiastolicMmHg = null,
                latestBpEpochMs = null, bpReadingCount = 0, lastSyncedEpochMs = fixedInstant.toEpochMilli()
            ),
            score = DailyScoreEntity(
                date = dec30.toString(), recoveryScore = null, sleepScore = null, strainScore = 4.0,
                baselineRestingHrBpm = null, baselineSleepMinutes = null, baselineDaysAvailable = 0,
                baselineStatus = "CALIBRATING", scoreExplanationJson = "{}"
            )
        )

        viewModel.toggleJournalHabit(dec30, JournalHabit.CREATINE)
        viewModel.toggleJournalHabit(dec30, JournalHabit.COLD_EXPOSURE)
        advanceUntilIdle()

        val saved = viewModel.dayHistoryState.value.journalByDate.getValue(dec30)
        assertTrue(JournalHabit.CREATINE in saved.completedHabits)
        assertTrue(JournalHabit.COLD_EXPOSURE in saved.completedHabits)

        // Toggle off
        viewModel.toggleJournalHabit(dec30, JournalHabit.COLD_EXPOSURE)
        advanceUntilIdle()
        assertFalse(JournalHabit.COLD_EXPOSURE in viewModel.dayHistoryState.value.journalByDate.getValue(dec30).completedHabits)

        // Export includes journal_entries and journal_tags
        val json = viewModel.exportLocalDataJson()
        val csv = viewModel.exportLocalDataCsv()
        assertTrue(json.contains("\"journal_entries\""))
        assertTrue(json.contains("creatine"))
        assertTrue(csv.lines().first().endsWith("journal_tags"))
        assertTrue(csv.contains("creatine"))

        // Delete all wipes journal completely
        viewModel.deleteAllLocalData()
        advanceUntilIdle()
        assertTrue(store.getAllJournalEntries().isEmpty())
    }

    private class InMemoryJournalStore : LocalBiometricStore {
        private val snapshots = linkedMapOf<String, DailySnapshotEntity>()
        private val scores = linkedMapOf<String, DailyScoreEntity>()
        private val journals = linkedMapOf<String, JournalEntryEntity>()

        override suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity) {
            snapshots[snapshot.date] = snapshot
            scores[score.date] = score
        }
        override suspend fun getSnapshot(dateIso: String): DailySnapshotEntity? = snapshots[dateIso]
        override suspend fun getLatestSnapshot(): DailySnapshotEntity? = snapshots.values.maxByOrNull { it.date }
        override suspend fun getSnapshotsBetween(startDateIso: String, endDateIso: String): List<DailySnapshotEntity> =
            snapshots.values.filter { it.date in startDateIso..endDateIso }
        override suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity> =
            snapshots.values.sortedByDescending { it.date }.take(limit)
        override suspend fun getScore(dateIso: String): DailyScoreEntity? = scores[dateIso]
        override suspend fun getScoresBetween(startDateIso: String, endDateIso: String): List<DailyScoreEntity> =
            scores.values.filter { it.date in startDateIso..endDateIso }
        override suspend fun getRecentScores(limit: Int): List<DailyScoreEntity> =
            scores.values.sortedByDescending { it.date }.take(limit)
        override suspend fun insertWaterEntry(entry: WaterIntakeEntity) = Unit
        override suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity> = emptyList()
        override suspend fun getAllWaterEntries(): List<WaterIntakeEntity> = emptyList()
        override suspend fun deleteLatestWaterEntryForDate(dateIso: String) = Unit
        override suspend fun insertFoodLog(entry: FoodLogEntity): Long = 1L
        override suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity> = emptyList()
        override suspend fun getAllFoodLogs(): List<FoodLogEntity> = emptyList()
        override suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity> = emptyList()
        override suspend fun deleteFoodLogById(id: Long) = Unit
        override suspend fun upsertJournalEntry(entry: JournalEntryEntity) {
            journals[entry.dateIso] = entry
        }
        override suspend fun getJournalEntry(dateIso: String): JournalEntryEntity? = journals[dateIso]
        override suspend fun getAllJournalEntries(): List<JournalEntryEntity> = journals.values.toList()
        override suspend fun clearAll() {
            snapshots.clear(); scores.clear(); journals.clear()
        }
    }

    private class NoOpSource : HealthDataSource {
        override fun checkSdkStatus(): HealthSdkStatus = HealthSdkStatus.AVAILABLE
        override fun requiredPermissions(): Set<String> = emptySet()
        override fun metricPermissionMap(): Map<BiometricMetric, String> = emptyMap()
        override suspend fun getGrantedPermissions(): Result<Set<String>> = Result.success(emptySet())
        override suspend fun readDailySnapshot(date: LocalDate): Result<DailyBiometricSnapshot> =
            Result.success(DailyBiometricSnapshot(date = date))
    }
}
