package com.pulsevault.app.data.local

/**
 * Abstraction over Room DAO so [com.pulsevault.app.data.HealthRepository] and
 * [com.pulsevault.app.viewmodel.DashboardViewModel] remain cleanly unit-testable on the JVM.
 */
interface LocalBiometricStore {
    suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity)
    suspend fun getSnapshot(dateIso: String): DailySnapshotEntity?
    suspend fun getLatestSnapshot(): DailySnapshotEntity?
    suspend fun getSnapshotsBetween(startDateIso: String, endDateIso: String): List<DailySnapshotEntity>
    suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity>
    suspend fun getScore(dateIso: String): DailyScoreEntity?
    suspend fun getScoresBetween(startDateIso: String, endDateIso: String): List<DailyScoreEntity>
    suspend fun getRecentScores(limit: Int): List<DailyScoreEntity>
    suspend fun insertWaterEntry(entry: WaterIntakeEntity)
    suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity>
    suspend fun getAllWaterEntries(): List<WaterIntakeEntity>
    suspend fun deleteLatestWaterEntryForDate(dateIso: String)
    suspend fun insertFoodLog(entry: FoodLogEntity): Long
    suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity>
    suspend fun getAllFoodLogs(): List<FoodLogEntity>
    suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity>
    suspend fun deleteFoodLogById(id: Long)
    suspend fun upsertJournalEntry(entry: JournalEntryEntity)
    suspend fun getJournalEntry(dateIso: String): JournalEntryEntity?
    suspend fun getAllJournalEntries(): List<JournalEntryEntity>
    suspend fun getNutritionProfile(): NutritionProfileEntity? = null
    suspend fun upsertNutritionProfile(entity: NutritionProfileEntity) {}
    suspend fun clearAll()
}
