package com.pulsevault.app.data.local

class RoomBiometricStore(
    private val daoProvider: () -> PulseVaultDao
) : LocalBiometricStore {

    constructor(dao: PulseVaultDao) : this({ dao })

    private val dao: PulseVaultDao
        get() = daoProvider()

    override suspend fun upsertDay(snapshot: DailySnapshotEntity, score: DailyScoreEntity) {
        dao.upsertDay(snapshot, score)
    }

    override suspend fun getSnapshot(dateIso: String): DailySnapshotEntity? =
        dao.getSnapshot(dateIso)

    override suspend fun getLatestSnapshot(): DailySnapshotEntity? =
        dao.getLatestSnapshot()

    override suspend fun getSnapshotsBetween(
        startDateIso: String,
        endDateIso: String
    ): List<DailySnapshotEntity> = dao.getSnapshotsBetween(startDateIso, endDateIso)

    override suspend fun getRecentSnapshots(limit: Int): List<DailySnapshotEntity> =
        dao.getRecentSnapshots(limit)

    override suspend fun getScore(dateIso: String): DailyScoreEntity? =
        dao.getScore(dateIso)

    override suspend fun getScoresBetween(
        startDateIso: String,
        endDateIso: String
    ): List<DailyScoreEntity> = dao.getScoresBetween(startDateIso, endDateIso)

    override suspend fun getRecentScores(limit: Int): List<DailyScoreEntity> =
        dao.getRecentScores(limit)

    override suspend fun insertWaterEntry(entry: WaterIntakeEntity) {
        dao.insertWaterEntry(entry)
    }

    override suspend fun getWaterEntriesForDate(dateIso: String): List<WaterIntakeEntity> =
        dao.getWaterEntriesForDate(dateIso)

    override suspend fun getAllWaterEntries(): List<WaterIntakeEntity> =
        dao.getAllWaterEntries()

    override suspend fun deleteLatestWaterEntryForDate(dateIso: String) {
        dao.deleteLatestWaterEntryForDate(dateIso)
    }

    override suspend fun insertFoodLog(entry: FoodLogEntity): Long =
        dao.insertFoodLog(entry)

    override suspend fun getFoodLogsForDate(dateIso: String): List<FoodLogEntity> =
        dao.getFoodLogsForDate(dateIso)

    override suspend fun getAllFoodLogs(): List<FoodLogEntity> =
        dao.getAllFoodLogs()

    override suspend fun getRecentFoodLogs(limit: Int): List<FoodLogEntity> =
        dao.getRecentFoodLogs(limit)

    override suspend fun deleteFoodLogById(id: Long) {
        dao.deleteFoodLogById(id)
    }

    override suspend fun upsertJournalEntry(entry: JournalEntryEntity) {
        dao.upsertJournalEntry(entry)
    }

    override suspend fun getJournalEntry(dateIso: String): JournalEntryEntity? =
        dao.getJournalEntry(dateIso)

    override suspend fun getAllJournalEntries(): List<JournalEntryEntity> =
        dao.getAllJournalEntries()

    override suspend fun getNutritionProfile(): NutritionProfileEntity? =
        dao.getNutritionProfile()

    override suspend fun upsertNutritionProfile(entity: NutritionProfileEntity) {
        dao.upsertNutritionProfile(entity)
    }

    override suspend fun clearAll() {
        dao.clearAll()
    }
}
