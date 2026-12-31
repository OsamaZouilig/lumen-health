package com.pulsevault.app.data.settings

import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.data.HealthDataSource
import com.pulsevault.app.data.HealthRepository
import com.pulsevault.app.data.HealthSdkStatus
import com.pulsevault.app.data.local.DailyScoreEntity
import com.pulsevault.app.data.local.DailySnapshotEntity
import com.pulsevault.app.data.local.FoodLogEntity
import com.pulsevault.app.data.local.JournalEntryEntity
import com.pulsevault.app.data.local.LocalBiometricStore
import com.pulsevault.app.data.local.WaterIntakeEntity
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
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalCoroutinesApi::class)
class AppLanguagePersistenceTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fixedClock = Clock.fixed(Instant.parse("2026-12-30T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun resolveEffectiveLanguageTag_handlesSystemEnFrEsDe() {
        assertEquals("fr", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, Locale.FRANCE))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, Locale.forLanguageTag("es-ES")))
        assertEquals("de", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, Locale.GERMANY))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.SYSTEM, Locale.US))
        assertEquals("en", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.EN, Locale.FRANCE))
        assertEquals("fr", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.FR, Locale.US))
        assertEquals("es", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.ES, Locale.US))
        assertEquals("de", LocaleHelper.resolveEffectiveLanguageTag(AppLanguage.DE, Locale.US))
    }

    @Test
    fun viewModel_persistsLanguageSelectionAcrossStore() = runTest {
        val settingsStore = InMemoryAppSettingsStore()
        val repo = HealthRepository(NoOpSource(), EmptyStore(), fixedClock)
        val viewModel = DashboardViewModel(
            repository = repo,
            clock = fixedClock,
            appSettingsStore = settingsStore
        )
        advanceUntilIdle()

        assertEquals(AppLanguage.SYSTEM, viewModel.appSettings.value.language)

        viewModel.updateLanguage(AppLanguage.FR)
        assertEquals(AppLanguage.FR, viewModel.appSettings.value.language)
        assertEquals(AppLanguage.FR, settingsStore.load().language)

        viewModel.updateLanguage(AppLanguage.EN)
        assertEquals(AppLanguage.EN, viewModel.appSettings.value.language)
        assertEquals(AppLanguage.EN, settingsStore.load().language)

        viewModel.updateLanguage(AppLanguage.ES)
        assertEquals(AppLanguage.ES, viewModel.appSettings.value.language)
        assertEquals(AppLanguage.ES, settingsStore.load().language)

        viewModel.updateLanguage(AppLanguage.DE)
        assertEquals(AppLanguage.DE, viewModel.appSettings.value.language)
        assertEquals(AppLanguage.DE, settingsStore.load().language)

        viewModel.updateLanguage(AppLanguage.SYSTEM)
        assertEquals(AppLanguage.SYSTEM, viewModel.appSettings.value.language)
        assertEquals(AppLanguage.SYSTEM, settingsStore.load().language)
    }

    private class EmptyStore : LocalBiometricStore {
        override suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity) = Unit
        override suspend fun getSnapshot(dateIso: String): DailySnapshotEntity? = null
        override suspend fun getLatestSnapshot(): DailySnapshotEntity? = null
        override suspend fun getSnapshotsBetween(startDateIso: String, endDateIso: String): List<DailySnapshotEntity> = emptyList()
        override suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity> = emptyList()
        override suspend fun getScore(dateIso: String): DailyScoreEntity? = null
        override suspend fun getScoresBetween(startDateIso: String, endDateIso: String): List<DailyScoreEntity> = emptyList()
        override suspend fun getRecentScores(limit: Int): List<DailyScoreEntity> = emptyList()
        override suspend fun insertWaterEntry(entry: WaterIntakeEntity) = Unit
        override suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity> = emptyList()
        override suspend fun getAllWaterEntries(): List<WaterIntakeEntity> = emptyList()
        override suspend fun deleteLatestWaterEntryForDate(dateIso: String) = Unit
        override suspend fun insertFoodLog(entry: FoodLogEntity): Long = 1L
        override suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity> = emptyList()
        override suspend fun getAllFoodLogs(): List<FoodLogEntity> = emptyList()
        override suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity> = emptyList()
        override suspend fun deleteFoodLogById(id: Long) = Unit
        override suspend fun upsertJournalEntry(entry: JournalEntryEntity) = Unit
        override suspend fun getJournalEntry(dateIso: String): JournalEntryEntity? = null
        override suspend fun getAllJournalEntries(): List<JournalEntryEntity> = emptyList()
        override suspend fun clearAll() = Unit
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
