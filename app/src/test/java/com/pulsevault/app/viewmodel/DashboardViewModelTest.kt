package com.pulsevault.app.viewmodel

import com.pulsevault.app.data.HealthDataSource
import com.pulsevault.app.data.HealthRepository
import com.pulsevault.app.data.HealthSdkStatus
import com.pulsevault.app.data.ai.InMemoryAiConfigStore
import com.pulsevault.app.domain.ai.AiBackendMode
import com.pulsevault.app.domain.ai.AiConfig
import com.pulsevault.app.data.local.DailyScoreEntity
import com.pulsevault.app.data.local.DailySnapshotEntity
import com.pulsevault.app.data.local.FoodLogEntity
import com.pulsevault.app.data.local.JournalEntryEntity
import com.pulsevault.app.data.local.LocalBiometricStore
import com.pulsevault.app.data.local.WaterIntakeEntity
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedInstant = Instant.parse("2026-12-30T12:00:00Z")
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
    fun sdkUnavailable_emitsSdkUnavailableAndDisconnected() = runTest {
        val fake = FakeHealthDataSource(sdkStatus = HealthSdkStatus.UNAVAILABLE)
        val viewModel = DashboardViewModel(
            HealthRepository(fake, FakeLocalBiometricStore(), fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is DashboardUiState.SdkUnavailable)
        assertEquals(ConnectionState.DISCONNECTED, state.connectionState(fake.requiredPermissions()))
    }

    @Test
    fun updateRequired_emitsUpdateRequired() = runTest {
        val fake = FakeHealthDataSource(sdkStatus = HealthSdkStatus.UPDATE_REQUIRED)
        val viewModel = DashboardViewModel(
            HealthRepository(fake, FakeLocalBiometricStore(), fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is DashboardUiState.UpdateRequired)
        assertEquals(ConnectionState.UPDATE_REQUIRED, state.connectionState(fake.requiredPermissions()))
    }

    @Test
    fun dismissedTwice_enablesSettingsFallback() = runTest {
        val fake = FakeHealthDataSource(granted = emptySet())
        val viewModel = DashboardViewModel(
            HealthRepository(fake, FakeLocalBiometricStore(), fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val initial = viewModel.uiState.value as DashboardUiState.PermissionsRequired
        assertFalse(initial.settingsFallbackRequired)

        viewModel.onPermissionResult(emptySet())
        val afterFirst = viewModel.uiState.value as DashboardUiState.PermissionsRequired
        assertFalse(afterFirst.settingsFallbackRequired)

        viewModel.onPermissionResult(emptySet())
        val afterSecond = viewModel.uiState.value as DashboardUiState.PermissionsRequired
        assertTrue(afterSecond.settingsFallbackRequired)
    }

    @Test
    fun partialPermissions_emitsReadyWithPartialAccess() = runTest {
        val stepsPermission = FakeHealthDataSource.PERMISSION_MAP.getValue(BiometricMetric.STEPS)
        val fake = FakeHealthDataSource(
            granted = setOf(stepsPermission),
            snapshotResult = Result.success(
                DailyBiometricSnapshot(
                    date = LocalDate.of(2026, 12, 30),
                    stepsCount = 3210L
                )
            )
        )
        val viewModel = DashboardViewModel(
            HealthRepository(fake, FakeLocalBiometricStore(), fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value as DashboardUiState.Ready
        assertEquals(3210L, state.telemetry?.stepsCount)
        assertEquals(fixedInstant, state.lastSyncTimestamp)
        assertEquals(ConnectionState.PARTIAL_ACCESS, state.connectionState(fake.requiredPermissions()))
    }

    @Test
    fun fullPermissions_emitsReadyWithConnected() = runTest {
        val allPerms = FakeHealthDataSource.PERMISSION_MAP.values.toSet()
        val fake = FakeHealthDataSource(
            granted = allPerms,
            snapshotResult = Result.success(
                DailyBiometricSnapshot(
                    date = LocalDate.of(2026, 12, 30),
                    stepsCount = 8100L,
                    restingHeartRateBpm = 54L
                )
            )
        )
        val viewModel = DashboardViewModel(
            HealthRepository(fake, FakeLocalBiometricStore(), fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value as DashboardUiState.Ready
        assertEquals(ConnectionState.CONNECTED, state.connectionState(fake.requiredPermissions()))
    }

    @Test
    fun readFailure_emitsErrorState() = runTest {
        val stepsPermission = FakeHealthDataSource.PERMISSION_MAP.getValue(BiometricMetric.STEPS)
        val fake = FakeHealthDataSource(
            granted = setOf(stepsPermission),
            snapshotResult = Result.failure(IllegalStateException("Provider binder died"))
        )
        val viewModel = DashboardViewModel(
            HealthRepository(fake, FakeLocalBiometricStore(), fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value as DashboardUiState.Error
        assertEquals("Provider binder died", state.message)
    }

    @Test
    fun cachedSnapshotLoadsImmediatelyWithoutHealthConnectRead() = runTest {
        val store = FakeLocalBiometricStore()
        store.upsertDay(
            snapshot = DailySnapshotEntity(
                date = "2026-12-30",
                derivedRestingHrBpm = 55.2,
                reportedRestingHrBpm = null,
                restingHrSource = "DERIVED_SLEEP_P10",
                latestHrBpm = 64L,
                minHrBpm = 52L,
                avgHrBpm = 66.0,
                maxHrBpm = 112L,
                hrSampleCount = 120,
                sleepDurationMinutes = 450L,
                sleepSessionCount = 1,
                sleepStageSummaryJson = null,
                stepsCount = 4321L,
                exerciseMinutes = 30L,
                exerciseSessionCount = 1,
                latestExerciseLabel = "Walking",
                spo2Percentage = 98.0,
                latestSystolicMmHg = null,
                latestDiastolicMmHg = null,
                latestBpEpochMs = null,
                bpReadingCount = 0,
                lastSyncedEpochMs = fixedInstant.toEpochMilli()
            ),
            score = DailyScoreEntity(
                date = "2026-12-30",
                recoveryScore = null,
                sleepScore = 94,
                strainScore = 8.4,
                baselineRestingHrBpm = null,
                baselineSleepMinutes = null,
                baselineDaysAvailable = 0,
                baselineStatus = "CALIBRATING",
                scoreExplanationJson = "{}"
            )
        )

        val stepsPermission = FakeHealthDataSource.PERMISSION_MAP.getValue(BiometricMetric.STEPS)
        val fake = FakeHealthDataSource(granted = setOf(stepsPermission))
        val viewModel = DashboardViewModel(
            HealthRepository(fake, store, fixedClock),
            fixedClock
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value as DashboardUiState.Ready
        assertTrue(state.isFromCache)
        assertEquals(0, fake.readCount)
        assertEquals(4321L, state.telemetry?.stepsCount)
        assertEquals(55.2, state.telemetry?.derivedRestingHrBpm!!, 0.001)
    }

    @Test
    fun deleteAllLocalData_wipesStoreAndClearsState() = runTest {
        val store = FakeLocalBiometricStore()
        val aiStore = InMemoryAiConfigStore(
            AiConfig(
                backendMode = AiBackendMode.BYOK_OPENAI,
                byokOptInEnabled = true,
                baseUrl = "https://openrouter.ai/api/v1",
                modelName = "test",
                apiKey = "sk-test-key-to-wipe"
            )
        )
        val fakeCrashRepo = object : com.pulsevault.app.core.crash.CrashReportRepository {
            var report: com.pulsevault.app.core.crash.CrashReport? =
                com.pulsevault.app.core.crash.CrashReport(
                    fileName = "crash_test.txt",
                    timestampIso = "2026-12-30T00:00:00Z",
                    content = "java.lang.RuntimeException"
                )
            var discardCalls = 0
            override fun getLatestCrash() = report
            override fun discardAll() {
                discardCalls++
                report = null
            }
        }
        val settingsStore = com.pulsevault.app.data.settings.InMemoryAppSettingsStore(
            com.pulsevault.app.data.settings.AppSettings(
                dailyWaterGoalMl = 3500,
                adultAttestationAccepted = true,
                nutritionProfile = com.pulsevault.app.domain.nutrition.NutritionProfile(
                    ageYears = 34,
                    heightCm = 180f,
                    weightKg = 78f
                )
            )
        )
        var fullWipeCalled = false
        val stepsPermission = FakeHealthDataSource.PERMISSION_MAP.getValue(BiometricMetric.STEPS)
        val fake = FakeHealthDataSource(
            granted = setOf(stepsPermission),
            snapshotResult = Result.success(
                DailyBiometricSnapshot(
                    date = LocalDate.of(2026, 12, 30),
                    stepsCount = 5000L
                )
            )
        )
        val viewModel = DashboardViewModel(
            repository = HealthRepository(fake, store, fixedClock),
            clock = fixedClock,
            aiConfigStore = aiStore,
            crashReportRepo = fakeCrashRepo,
            appSettingsStore = settingsStore,
            onFullLocalWipe = { fullWipeCalled = true }
        )
        advanceUntilIdle()

        assertTrue((viewModel.uiState.value as DashboardUiState.Ready).telemetry != null)
        assertEquals("sk-test-key-to-wipe", aiStore.load().apiKey)
        assertTrue(viewModel.pendingCrashReport.value != null)
        assertEquals(3500, viewModel.appSettings.value.dailyWaterGoalMl)

        viewModel.deleteAllLocalData()
        advanceUntilIdle()

        val afterDelete = viewModel.uiState.value as DashboardUiState.Ready
        assertNull(afterDelete.telemetry)
        assertTrue(afterDelete.trendHistory.isEmpty())
        assertNull(store.getLatestSnapshot())
        assertEquals("", aiStore.load().apiKey)
        assertEquals(AiBackendMode.OFFLINE_RULE_BASED, aiStore.load().backendMode)
        assertFalse(aiStore.load().byokOptInEnabled)
        assertEquals(1, fakeCrashRepo.discardCalls)
        assertNull(viewModel.pendingCrashReport.value)
        assertEquals(com.pulsevault.app.data.settings.AppSettings(), settingsStore.load())
        assertEquals(com.pulsevault.app.data.settings.AppSettings(), viewModel.appSettings.value)
        assertNull(store.nutritionProfileEntity)
        assertTrue(fullWipeCalled)
    }

    @Test
    fun updateNutritionProfile_persistsInEncryptedStoreAndNotSharedPrefs() = runTest {
        val store = FakeLocalBiometricStore()
        val settingsStore = com.pulsevault.app.data.settings.InMemoryAppSettingsStore()
        val viewModel = DashboardViewModel(
            repository = HealthRepository(FakeHealthDataSource(granted = emptySet()), store, fixedClock),
            clock = fixedClock,
            appSettingsStore = settingsStore
        )
        advanceUntilIdle()

        val profile = com.pulsevault.app.domain.nutrition.NutritionProfile(
            ageYears = 31,
            heightCm = 175f,
            weightKg = 72f
        )
        viewModel.updateNutritionProfile(profile)
        advanceUntilIdle()

        assertEquals(profile, store.nutritionProfileEntity?.toDomain())
        assertEquals(com.pulsevault.app.domain.nutrition.NutritionProfile(), settingsStore.load().nutritionProfile)
    }

    @Test
    fun demoMode_populatesSyntheticDataStrictlyInMemory_andRestoresRealState() = runTest {
        val store = FakeLocalBiometricStore()
        val viewModel = DashboardViewModel(
            repository = HealthRepository(FakeHealthDataSource(granted = emptySet()), store, fixedClock),
            clock = fixedClock
        )
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value is DashboardUiState.PermissionsRequired)
        assertNull(store.getLatestSnapshot())

        viewModel.setDemoMode(true)
        assertTrue(viewModel.isDemoMode.value)
        val demoReady = viewModel.uiState.value as DashboardUiState.Ready
        assertTrue(demoReady.trendHistory.size == 14)
        // Demo Mode must NEVER write to the real store.
        assertNull(store.getLatestSnapshot())
        assertTrue(store.getAllWaterEntries().isEmpty())
        assertTrue(store.getAllFoodLogs().isEmpty())

        viewModel.setDemoMode(false)
        assertFalse(viewModel.isDemoMode.value)
        assertTrue(viewModel.uiState.value is DashboardUiState.PermissionsRequired)
    }

    @Test
    fun selectDate_switchesBetweenStoredDaysEmptyDayAndTodayReset() = runTest {
        val store = FakeLocalBiometricStore()
        val dec28 = LocalDate.of(2026, 12, 28)
        val dec29 = LocalDate.of(2026, 12, 29)
        val dec30 = LocalDate.of(2026, 12, 30)

        store.upsertDay(
            snapshot = DailySnapshotEntity(
                date = dec28.toString(),
                derivedRestingHrBpm = 53.0,
                reportedRestingHrBpm = null,
                restingHrSource = "DERIVED_SLEEP_P10",
                latestHrBpm = 60L,
                minHrBpm = 49L,
                avgHrBpm = 62.0,
                maxHrBpm = 128L,
                hrSampleCount = 150,
                sleepDurationMinutes = 470L,
                sleepSessionCount = 1,
                sleepStageSummaryJson = null,
                stepsCount = 9100L,
                exerciseMinutes = 45L,
                exerciseSessionCount = 1,
                latestExerciseLabel = "Run",
                spo2Percentage = 98.5,
                latestSystolicMmHg = null,
                latestDiastolicMmHg = null,
                latestBpEpochMs = null,
                bpReadingCount = 0,
                lastSyncedEpochMs = fixedInstant.minusSeconds(172_800).toEpochMilli()
            ),
            score = DailyScoreEntity(
                date = dec28.toString(),
                recoveryScore = 81,
                sleepScore = 92,
                strainScore = 12.6,
                baselineRestingHrBpm = 54.0,
                baselineSleepMinutes = 450.0,
                baselineDaysAvailable = 5,
                baselineStatus = "READY",
                scoreExplanationJson = "{}"
            )
        )
        store.upsertDay(
            snapshot = DailySnapshotEntity(
                date = dec30.toString(),
                derivedRestingHrBpm = 55.2,
                reportedRestingHrBpm = null,
                restingHrSource = "DERIVED_SLEEP_P10",
                latestHrBpm = 64L,
                minHrBpm = 52L,
                avgHrBpm = 66.0,
                maxHrBpm = 112L,
                hrSampleCount = 120,
                sleepDurationMinutes = 450L,
                sleepSessionCount = 1,
                sleepStageSummaryJson = null,
                stepsCount = 4321L,
                exerciseMinutes = 30L,
                exerciseSessionCount = 1,
                latestExerciseLabel = "Walk",
                spo2Percentage = 98.0,
                latestSystolicMmHg = null,
                latestDiastolicMmHg = null,
                latestBpEpochMs = null,
                bpReadingCount = 0,
                lastSyncedEpochMs = fixedInstant.toEpochMilli()
            ),
            score = DailyScoreEntity(
                date = dec30.toString(),
                recoveryScore = 72,
                sleepScore = 88,
                strainScore = 7.2,
                baselineRestingHrBpm = 54.5,
                baselineSleepMinutes = 450.0,
                baselineDaysAvailable = 5,
                baselineStatus = "READY",
                scoreExplanationJson = "{}"
            )
        )
        store.insertWaterEntry(WaterIntakeEntity(date = dec28.toString(), amountMl = 500, loggedEpochMs = 1L))
        store.insertWaterEntry(WaterIntakeEntity(date = dec30.toString(), amountMl = 250, loggedEpochMs = 2L))

        val stepsPermission = FakeHealthDataSource.PERMISSION_MAP.getValue(BiometricMetric.STEPS)
        val viewModel = DashboardViewModel(
            repository = HealthRepository(FakeHealthDataSource(granted = setOf(stepsPermission)), store, fixedClock),
            clock = fixedClock
        )
        advanceUntilIdle()

        // Initially on Today (Dec 30)
        assertEquals(dec30, viewModel.dayHistoryState.value.selectedDate)
        assertTrue(viewModel.dayHistoryState.value.isViewingToday)
        assertEquals(4321L, viewModel.dayHistoryState.value.selectedSnapshot?.stepsCount)
        assertEquals(250, viewModel.waterSummary.value.totalIntakeMl)
        assertEquals(setOf(dec28, dec30), viewModel.dayHistoryState.value.datesWithData)

        // Switch to stored past day (Dec 28)
        viewModel.selectDate(dec28)
        assertEquals(dec28, viewModel.dayHistoryState.value.selectedDate)
        assertFalse(viewModel.dayHistoryState.value.isViewingToday)
        assertEquals(9100L, viewModel.dayHistoryState.value.selectedSnapshot?.stepsCount)
        assertEquals(500, viewModel.waterSummary.value.totalIntakeMl)

        // Switch to empty past day (Dec 29) — must be null, never leak today's numbers
        viewModel.selectDate(dec29)
        assertEquals(dec29, viewModel.dayHistoryState.value.selectedDate)
        assertFalse(viewModel.dayHistoryState.value.isViewingToday)
        assertNull(viewModel.dayHistoryState.value.selectedSnapshot)
        assertEquals(0, viewModel.waterSummary.value.totalIntakeMl)

        // Snap back to Today
        viewModel.selectToday()
        assertEquals(dec30, viewModel.dayHistoryState.value.selectedDate)
        assertTrue(viewModel.dayHistoryState.value.isViewingToday)
        assertEquals(4321L, viewModel.dayHistoryState.value.selectedSnapshot?.stepsCount)
        assertEquals(250, viewModel.waterSummary.value.totalIntakeMl)
    }

    @Test
    fun selectDate_futureDateClampedToToday() = runTest {
        val dec30 = LocalDate.of(2026, 12, 30)
        val viewModel = DashboardViewModel(
            repository = HealthRepository(FakeHealthDataSource(granted = emptySet()), FakeLocalBiometricStore(), fixedClock),
            clock = fixedClock
        )
        advanceUntilIdle()

        viewModel.selectDate(LocalDate.of(2026, 12, 31))
        assertEquals(dec30, viewModel.dayHistoryState.value.selectedDate)
        assertTrue(viewModel.dayHistoryState.value.isViewingToday)
    }

    @Test
    fun demoMode_rebuildsLocalizedFixturesOnLanguageChange() = runTest {
        val settingsStore = com.pulsevault.app.data.settings.InMemoryAppSettingsStore(
            com.pulsevault.app.data.settings.AppSettings(language = com.pulsevault.app.data.settings.AppLanguage.EN)
        )
        val viewModel = DashboardViewModel(
            repository = HealthRepository(FakeHealthDataSource(granted = emptySet()), FakeLocalBiometricStore(), fixedClock),
            clock = fixedClock,
            appSettingsStore = settingsStore
        )
        advanceUntilIdle()

        viewModel.setDemoMode(true)
        val demoStateEn = viewModel.dayHistoryState.value
        assertEquals(
            "Oatmeal & berries",
            demoStateEn.foodByDate.getValue(demoStateEn.selectedDate).entries.first().name
        )

        viewModel.updateLanguage(com.pulsevault.app.data.settings.AppLanguage.FR)
        val demoStateFr = viewModel.dayHistoryState.value
        assertEquals(
            "Flocons d'avoine et baies",
            demoStateFr.foodByDate.getValue(demoStateFr.selectedDate).entries.first().name
        )

        viewModel.updateLanguage(com.pulsevault.app.data.settings.AppLanguage.DE)
        val demoStateDe = viewModel.dayHistoryState.value
        assertEquals(
            "Haferflocken & Beeren",
            demoStateDe.foodByDate.getValue(demoStateDe.selectedDate).entries.first().name
        )
    }

    private class FakeLocalBiometricStore : LocalBiometricStore {
        private val snapshots = linkedMapOf<String, DailySnapshotEntity>()
        private val scores = linkedMapOf<String, DailyScoreEntity>()
        private val waterEntries = mutableListOf<WaterIntakeEntity>()
        private val foodLogs = mutableListOf<FoodLogEntity>()
        private val journalEntries = linkedMapOf<String, JournalEntryEntity>()
        var nutritionProfileEntity: com.pulsevault.app.data.local.NutritionProfileEntity? = null
        private var nextWaterId = 1L
        private var nextFoodId = 1L

        override suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity) {
            snapshots[snapshot.date] = snapshot
            scores[score.date] = score
        }

        override suspend fun getSnapshot(dateIso: String): DailySnapshotEntity? = snapshots[dateIso]

        override suspend fun getLatestSnapshot(): DailySnapshotEntity? =
            snapshots.values.maxByOrNull { it.date }

        override suspend fun getSnapshotsBetween(
            startDateIso: String,
            endDateIso: String
        ): List<DailySnapshotEntity> = snapshots.values
            .filter { it.date in startDateIso..endDateIso }
            .sortedBy { it.date }

        override suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity> =
            snapshots.values.sortedByDescending { it.date }.take(limit)

        override suspend fun getScore(dateIso: String): DailyScoreEntity? = scores[dateIso]

        override suspend fun getScoresBetween(
            startDateIso: String,
            endDateIso: String
        ): List<DailyScoreEntity> = scores.values
            .filter { it.date in startDateIso..endDateIso }
            .sortedBy { it.date }

        override suspend fun getRecentScores(limit: Int): List<DailyScoreEntity> =
            scores.values.sortedByDescending { it.date }.take(limit)

        override suspend fun insertWaterEntry(entry: WaterIntakeEntity) {
            waterEntries.add(entry.copy(id = nextWaterId++))
        }

        override suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity> =
            waterEntries.filter { it.date == dateIso }

        override suspend fun getAllWaterEntries(): List<WaterIntakeEntity> =
            waterEntries.toList()

        override suspend fun deleteLatestWaterEntryForDate(dateIso: String) {
            val idx = waterEntries.indexOfLast { it.date == dateIso }
            if (idx >= 0) waterEntries.removeAt(idx)
        }

        override suspend fun insertFoodLog(entry: FoodLogEntity): Long {
            val id = nextFoodId++
            foodLogs.add(entry.copy(id = id))
            return id
        }

        override suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity> =
            foodLogs.filter { it.dateIso == dateIso }

        override suspend fun getAllFoodLogs(): List<FoodLogEntity> = foodLogs.toList()

        override suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity> =
            foodLogs.sortedWith(compareByDescending<FoodLogEntity> { it.timestampMs }.thenByDescending { it.id }).take(limit)

        override suspend fun deleteFoodLogById(id: Long) {
            foodLogs.removeAll { it.id == id }
        }

        override suspend fun upsertJournalEntry(entry: JournalEntryEntity) {
            journalEntries[entry.dateIso] = entry
        }

        override suspend fun getJournalEntry(dateIso: String): JournalEntryEntity? =
            journalEntries[dateIso]

        override suspend fun getAllJournalEntries(): List<JournalEntryEntity> =
            journalEntries.values.toList()

        override suspend fun getNutritionProfile(): com.pulsevault.app.data.local.NutritionProfileEntity? =
            nutritionProfileEntity

        override suspend fun upsertNutritionProfile(entity: com.pulsevault.app.data.local.NutritionProfileEntity) {
            nutritionProfileEntity = entity
        }

        override suspend fun clearAll() {
            snapshots.clear()
            scores.clear()
            waterEntries.clear()
            foodLogs.clear()
            journalEntries.clear()
            nutritionProfileEntity = null
        }
    }

    private class FakeHealthDataSource(
        var sdkStatus: HealthSdkStatus = HealthSdkStatus.AVAILABLE,
        var granted: Set<String> = emptySet(),
        var snapshotResult: Result<DailyBiometricSnapshot> =
            Result.success(DailyBiometricSnapshot(date = LocalDate.of(2026, 12, 30)))
    ) : HealthDataSource {
        var readCount: Int = 0
        override fun checkSdkStatus(): HealthSdkStatus = sdkStatus
        override fun requiredPermissions(): Set<String> = PERMISSION_MAP.values.toSet()
        override fun metricPermissionMap(): Map<BiometricMetric, String> = PERMISSION_MAP
        override suspend fun getGrantedPermissions(): Result<Set<String>> = Result.success(granted)
        override suspend fun readDailySnapshot(date: LocalDate): Result<DailyBiometricSnapshot> {
            readCount += 1
            return snapshotResult
        }

        companion object {
            val PERMISSION_MAP = linkedMapOf(
                BiometricMetric.HEART_RATE to "android.permission.health.READ_HEART_RATE",
                BiometricMetric.RESTING_HEART_RATE to "android.permission.health.READ_RESTING_HEART_RATE",
                BiometricMetric.SLEEP to "android.permission.health.READ_SLEEP",
                BiometricMetric.STEPS to "android.permission.health.READ_STEPS",
                BiometricMetric.EXERCISE to "android.permission.health.READ_EXERCISE",
                BiometricMetric.SPO2 to "android.permission.health.READ_OXYGEN_SATURATION",
                BiometricMetric.BLOOD_PRESSURE to "android.permission.health.READ_BLOOD_PRESSURE"
            )
        }
    }
}
