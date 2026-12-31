package com.pulsevault.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

@Dao
interface PulseVaultDao {

    @Upsert
    suspend fun upsertSnapshot(entity: DailySnapshotEntity)

    @Upsert
    suspend fun upsertScore(entity: DailyScoreEntity)

    @Transaction
    suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity) {
        upsertSnapshot(snapshot)
        upsertScore(score)
    }

    @Query("SELECT * FROM daily_snapshots WHERE date = :date LIMIT 1")
    suspend fun getSnapshot(date: String): DailySnapshotEntity?

    @Query("SELECT * FROM daily_snapshots ORDER BY date DESC LIMIT 1")
    suspend fun getLatestSnapshot(): DailySnapshotEntity?

    @Query("SELECT * FROM daily_snapshots WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    suspend fun getSnapshotsBetween(startDate: String, endDate: String): List<DailySnapshotEntity>

    @Query("SELECT * FROM daily_snapshots ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity>

    @Query("SELECT * FROM daily_scores WHERE date = :date LIMIT 1")
    suspend fun getScore(date: String): DailyScoreEntity?

    @Query("SELECT * FROM daily_scores WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    suspend fun getScoresBetween(startDate: String, endDate: String): List<DailyScoreEntity>

    @Query("SELECT * FROM daily_scores ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentScores(limit: Int): List<DailyScoreEntity>

    @Insert
    suspend fun insertWaterEntry(entry: WaterIntakeEntity)

    @Query("SELECT * FROM water_intake_entries WHERE date = :date ORDER BY loggedEpochMs ASC, id ASC")
    suspend fun getWaterEntriesForDate(date: String): List<WaterIntakeEntity>

    @Query("SELECT * FROM water_intake_entries ORDER BY date ASC, loggedEpochMs ASC, id ASC")
    suspend fun getAllWaterEntries(): List<WaterIntakeEntity>

    @Query("DELETE FROM water_intake_entries WHERE id = (SELECT id FROM water_intake_entries WHERE date = :date ORDER BY loggedEpochMs DESC, id DESC LIMIT 1)")
    suspend fun deleteLatestWaterEntryForDate(date: String)

    @Insert
    suspend fun insertFoodLog(entry: FoodLogEntity): Long

    @Query("SELECT * FROM food_logs WHERE dateIso = :dateIso ORDER BY timestampMs ASC, id ASC")
    suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity>

    @Query("SELECT * FROM food_logs ORDER BY dateIso ASC, timestampMs ASC, id ASC")
    suspend fun getAllFoodLogs(): List<FoodLogEntity>

    @Query("SELECT * FROM food_logs ORDER BY timestampMs DESC, id DESC LIMIT :limit")
    suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity>

    @Query("DELETE FROM food_logs WHERE id = :id")
    suspend fun deleteFoodLogById(id: Long)

    @Upsert
    suspend fun upsertJournalEntry(entry: JournalEntryEntity)

    @Query("SELECT * FROM journal_entries WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getJournalEntry(dateIso: String): JournalEntryEntity?

    @Query("SELECT * FROM journal_entries ORDER BY dateIso ASC")
    suspend fun getAllJournalEntries(): List<JournalEntryEntity>

    @Upsert
    suspend fun upsertNutritionProfile(entity: NutritionProfileEntity)

    @Query("SELECT * FROM nutrition_profile WHERE id = 1 LIMIT 1")
    suspend fun getNutritionProfile(): NutritionProfileEntity?

    @Query("DELETE FROM nutrition_profile")
    suspend fun clearNutritionProfile()

    @Query("DELETE FROM daily_snapshots")
    suspend fun clearSnapshots()

    @Query("DELETE FROM daily_scores")
    suspend fun clearScores()

    @Query("DELETE FROM water_intake_entries")
    suspend fun clearWaterEntries()

    @Query("DELETE FROM food_logs")
    suspend fun clearFoodLogs()

    @Query("DELETE FROM journal_entries")
    suspend fun clearJournalEntries()

    @Transaction
    suspend fun clearAll() {
        clearSnapshots()
        clearScores()
        clearWaterEntries()
        clearFoodLogs()
        clearJournalEntries()
        clearNutritionProfile()
    }
}
