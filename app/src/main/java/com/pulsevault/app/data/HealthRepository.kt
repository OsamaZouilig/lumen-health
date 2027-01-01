package com.pulsevault.app.data

import com.pulsevault.app.data.local.BackupBundle
import com.pulsevault.app.data.local.DailyScoreEntity
import com.pulsevault.app.data.local.DailySnapshotEntity
import com.pulsevault.app.data.local.FoodLogEntity
import com.pulsevault.app.data.local.JournalEntryEntity
import com.pulsevault.app.data.local.LocalBiometricStore
import com.pulsevault.app.data.local.LocalDataExporter
import com.pulsevault.app.data.local.LocalJsonCodec
import com.pulsevault.app.data.local.NutritionProfileEntity
import com.pulsevault.app.data.local.WaterIntakeEntity
import com.pulsevault.app.domain.nutrition.MealType
import com.pulsevault.app.domain.nutrition.NutritionProfile
import com.pulsevault.app.domain.wellness.DailyJournal
import com.pulsevault.app.domain.wellness.JournalHabit
import com.pulsevault.app.domain.scoring.BaselineCalculator
import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.DailyScoreResult
import com.pulsevault.app.domain.scoring.HistoricalDayRecord
import com.pulsevault.app.domain.scoring.MetricBaseline
import com.pulsevault.app.domain.scoring.RestingHrCalculator
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.domain.scoring.RollingBaseline
import com.pulsevault.app.domain.scoring.ScoreEngine
import com.pulsevault.app.domain.scoring.ScoreExplanation
import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.model.DailyBiometricSnapshot
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.DailyTrendPoint
import com.pulsevault.app.model.DailyWaterSummary
import com.pulsevault.app.model.FoodLogItem
import com.pulsevault.app.model.RecentFoodTemplate
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

data class DashboardData(
    val telemetry: DailyTelemetryRecord?,
    val trendHistory: List<DailyTrendPoint>
)

/**
 * Coordinates the interchangeable [HealthDataSource] bus with the encrypted [LocalBiometricStore]
 * and the deterministic scoring engine. All reads served to the UI come from the local Room DB.
 */
class HealthRepository(
    private val dataSource: HealthDataSource,
    private val localStore: LocalBiometricStore,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    fun checkSdkStatus(): HealthSdkStatus = dataSource.checkSdkStatus()

    fun requiredPermissions(): Set<String> = dataSource.requiredPermissions()

    fun metricPermissionMap(): Map<BiometricMetric, String> = dataSource.metricPermissionMap()

    suspend fun getGrantedPermissions(): Result<Set<String>> = dataSource.getGrantedPermissions()

    /**
     * Reads the persisted snapshot for [date] (falling back to the latest stored day)
     * plus up to 14 days of history directly from encrypted local storage.
     */
    suspend fun loadPersistedDashboard(date: LocalDate): DashboardData {
        val snapshotEntity = localStore.getSnapshot(date.toString())
            ?: localStore.getLatestSnapshot()
        val telemetry = snapshotEntity?.let { entity ->
            val scoreEntity = localStore.getScore(entity.date)
            mapToTelemetryRecord(entity, scoreEntity)
        }
        val history = loadTrendHistory(limit = 14)
        return DashboardData(
            telemetry = telemetry,
            trendHistory = history
        )
    }

    /**
     * Loads the exact snapshot stored for [date] with NO fallback to a different day.
     * Returns null when no snapshot was recorded for that calendar date.
     */
    suspend fun loadExactDay(date: LocalDate): DailyTelemetryRecord? {
        val snapshotEntity = localStore.getSnapshot(date.toString()) ?: return null
        val scoreEntity = localStore.getScore(snapshotEntity.date)
        return mapToTelemetryRecord(snapshotEntity, scoreEntity)
    }

    /**
     * Loads up to [limit] stored snapshots and scores keyed by [LocalDate] for instant
     * swipeable historical day browsing without per-page Room queries.
     */
    suspend fun loadStoredSnapshotsMap(limit: Int = MAX_HISTORY_DAYS): Map<LocalDate, DailyTelemetryRecord> {
        val snapshots = localStore.getRecentSnapshots(limit)
        if (snapshots.isEmpty()) return emptyMap()
        val scoresByDate = localStore.getRecentScores(limit).associateBy { it.date }
        return buildMap(snapshots.size) {
            for (entity in snapshots) {
                val date = LocalDate.parse(entity.date)
                put(date, mapToTelemetryRecord(entity, scoresByDate[entity.date]))
            }
        }
    }

    /**
     * Builds per-day [DailyWaterSummary] entries across [dates] from local water logs
     * plus any Health Connect hydration stored on the corresponding snapshot.
     */
    suspend fun loadWaterSummariesMap(
        dates: List<LocalDate>,
        goalMl: Int,
        snapshotsByDate: Map<LocalDate, DailyTelemetryRecord> = emptyMap()
    ): Map<LocalDate, DailyWaterSummary> {
        val entriesByDate = localStore.getAllWaterEntries().groupBy { it.date }
        val result = linkedMapOf<LocalDate, DailyWaterSummary>()
        for (date in dates) {
            val entries = entriesByDate[date.toString()].orEmpty()
            val localSum = entries.sumOf { it.amountMl.coerceAtLeast(0) }
            val hcSum = snapshotsByDate[date]?.healthConnectWaterMl ?: 0
            result[date] = DailyWaterSummary(
                date = date,
                localIntakeMl = localSum,
                healthConnectIntakeMl = hcSum,
                goalMl = goalMl,
                entryCount = entries.size
            )
        }
        return result
    }

    /**
     * Pulls today's snapshot from [HealthDataSource], derives resting HR, computes scores
     * against the prior 14 stored days, persists into encrypted Room storage, and returns
     * the persisted view read back from Room.
     */
    suspend fun syncDate(date: LocalDate): Result<DashboardData> {
        val snapshot = dataSource.readDailySnapshot(date).getOrElse { error ->
            return Result.failure(error)
        }

        val nowEpochMs = Instant.now(clock).toEpochMilli()
        val restingHr = RestingHrCalculator.calculate(
            reportedRestingHrBpm = snapshot.restingHeartRateBpm,
            heartRateSamples = snapshot.heartRateSamples,
            sleepSessions = snapshot.sleepSessions
        )

        val windowStart = date.minusDays(BaselineCalculator.WINDOW_DAYS).toString()
        val windowEnd = date.minusDays(1).toString()
        val priorSnapshots = localStore.getSnapshotsBetween(windowStart, windowEnd)
        val priorScoresByDate = localStore.getScoresBetween(windowStart, windowEnd)
            .associateBy { it.date }

        val historyRecords = priorSnapshots.map { entity ->
            HistoricalDayRecord(
                date = LocalDate.parse(entity.date),
                effectiveRestingHrBpm = entity.reportedRestingHrBpm ?: entity.derivedRestingHrBpm,
                sleepDurationMinutes = entity.sleepDurationMinutes,
                stepsCount = entity.stepsCount,
                strainScore = priorScoresByDate[entity.date]?.strainScore
            )
        }

        val baseline = BaselineCalculator.calculate(targetDate = date, history = historyRecords)
        val scoreResult = ScoreEngine.evaluate(
            snapshot = snapshot,
            restingHr = restingHr,
            baseline = baseline
        )

        val snapshotEntity = buildSnapshotEntity(
            snapshot = snapshot,
            derivedRestingHrBpm = restingHr.derivedBpm,
            reportedRestingHrBpm = restingHr.reportedBpm,
            restingHrSource = restingHr.source,
            syncedEpochMs = nowEpochMs
        )
        val scoreEntity = buildScoreEntity(scoreResult)

        localStore.upsertDay(snapshotEntity, scoreEntity)

        return Result.success(loadPersistedDashboard(date))
    }

    suspend fun deleteAllLocalData() {
        localStore.clearAll()
    }

    suspend fun loadNutritionProfile(): NutritionProfile =
        localStore.getNutritionProfile()?.toDomain() ?: NutritionProfile()

    suspend fun saveNutritionProfile(profile: NutritionProfile) {
        localStore.upsertNutritionProfile(NutritionProfileEntity.fromDomain(profile))
    }

    suspend fun loadWaterSummary(date: LocalDate, goalMl: Int): DailyWaterSummary {
        val entries = localStore.getWaterEntriesForDate(date.toString())
        val localSum = entries.sumOf { it.amountMl.coerceAtLeast(0) }
        val hcSum = localStore.getSnapshot(date.toString())?.healthConnectWaterMl ?: 0
        return DailyWaterSummary(
            date = date,
            localIntakeMl = localSum,
            healthConnectIntakeMl = hcSum,
            goalMl = goalMl,
            entryCount = entries.size
        )
    }

    suspend fun logWater(date: LocalDate, amountMl: Int, goalMl: Int): DailyWaterSummary {
        if (amountMl > 0) {
            localStore.insertWaterEntry(
                WaterIntakeEntity(
                    date = date.toString(),
                    amountMl = amountMl,
                    loggedEpochMs = Instant.now(clock).toEpochMilli(),
                    source = "LOCAL"
                )
            )
        }
        return loadWaterSummary(date, goalMl)
    }

    suspend fun undoLastWaterEntry(date: LocalDate, goalMl: Int): DailyWaterSummary {
        localStore.deleteLatestWaterEntryForDate(date.toString())
        return loadWaterSummary(date, goalMl)
    }

    suspend fun logFood(
        date: LocalDate,
        mealType: MealType,
        name: String,
        calories: Int,
        proteinG: Float,
        carbsG: Float,
        fatG: Float,
        servingLabel: String?
    ): DailyFoodSummary {
        val cleanName = name.trim()
        if (cleanName.isNotEmpty()) {
            localStore.insertFoodLog(
                FoodLogEntity(
                    dateIso = date.toString(),
                    dateEpochDay = date.toEpochDay(),
                    mealType = mealType.name,
                    name = cleanName,
                    calories = calories.coerceAtLeast(0),
                    proteinG = proteinG.coerceAtLeast(0f),
                    carbsG = carbsG.coerceAtLeast(0f),
                    fatG = fatG.coerceAtLeast(0f),
                    servingLabel = servingLabel?.trim()?.takeIf { it.isNotEmpty() },
                    timestampMs = Instant.now(clock).toEpochMilli()
                )
            )
        }
        return loadFoodSummary(date)
    }

    suspend fun deleteFoodLog(id: Long, date: LocalDate): DailyFoodSummary {
        localStore.deleteFoodLogById(id)
        return loadFoodSummary(date)
    }

    suspend fun loadFoodSummary(date: LocalDate): DailyFoodSummary {
        val items = localStore.getFoodLogsForDate(date.toString()).map(::mapFoodEntity)
        return DailyFoodSummary(date = date, entries = items)
    }

    suspend fun loadFoodSummariesMap(dates: List<LocalDate>): Map<LocalDate, DailyFoodSummary> {
        val grouped = localStore.getAllFoodLogs().groupBy { it.dateIso }
        return buildMap(dates.size) {
            for (date in dates) {
                val items = grouped[date.toString()].orEmpty().map(::mapFoodEntity)
                put(date, DailyFoodSummary(date = date, entries = items))
            }
        }
    }

    suspend fun loadRecentUniqueFoods(limit: Int = 12): List<RecentFoodTemplate> {
        val seen = LinkedHashSet<String>()
        val result = ArrayList<RecentFoodTemplate>()
        for (entity in localStore.getRecentFoodLogs(limit * 4)) {
            val key = "${entity.name.trim().lowercase()}|${entity.calories}"
            if (seen.add(key)) {
                result.add(
                    RecentFoodTemplate(
                        name = entity.name,
                        mealType = MealType.fromNameOrDefault(entity.mealType),
                        calories = entity.calories,
                        proteinG = entity.proteinG,
                        carbsG = entity.carbsG,
                        fatG = entity.fatG,
                        servingLabel = entity.servingLabel
                    )
                )
                if (result.size >= limit) break
            }
        }
        return result
    }

    private fun mapFoodEntity(entity: FoodLogEntity): FoodLogItem = FoodLogItem(
        id = entity.id,
        date = LocalDate.parse(entity.dateIso),
        mealType = MealType.fromNameOrDefault(entity.mealType),
        name = entity.name,
        calories = entity.calories,
        proteinG = entity.proteinG,
        carbsG = entity.carbsG,
        fatG = entity.fatG,
        servingLabel = entity.servingLabel,
        timestampMs = entity.timestampMs
    )

    suspend fun toggleJournalHabit(date: LocalDate, habit: JournalHabit): DailyJournal {
        val dateIso = date.toString()
        val existing = localStore.getJournalEntry(dateIso)?.toDomain()?.completedHabits.orEmpty()
        val updated = if (habit in existing) existing - habit else existing + habit
        val entity = JournalEntryEntity.fromHabits(
            dateIso = dateIso,
            habits = updated,
            updatedEpochMs = Instant.now(clock).toEpochMilli()
        )
        localStore.upsertJournalEntry(entity)
        return entity.toDomain()
    }

    suspend fun loadJournalMap(dates: List<LocalDate>): Map<LocalDate, DailyJournal> {
        val byDate = localStore.getAllJournalEntries().associateBy { it.dateIso }
        return buildMap(dates.size) {
            for (date in dates) {
                val dateIso = date.toString()
                put(date, byDate[dateIso]?.toDomain() ?: DailyJournal(dateIso = dateIso))
            }
        }
    }

    suspend fun exportAllAsJson(): String {
        val snapshots = localStore.getRecentSnapshots(EXPORT_MAX_DAYS)
        val scores = localStore.getRecentScores(EXPORT_MAX_DAYS)
        val water = localStore.getAllWaterEntries()
        val food = localStore.getAllFoodLogs()
        val journal = localStore.getAllJournalEntries()
        return LocalDataExporter.exportAsJson(snapshots, scores, water, food, journal)
    }

    suspend fun exportAllAsCsv(): String {
        val snapshots = localStore.getRecentSnapshots(EXPORT_MAX_DAYS)
        val scores = localStore.getRecentScores(EXPORT_MAX_DAYS)
        val water = localStore.getAllWaterEntries()
        val food = localStore.getAllFoodLogs()
        val journal = localStore.getAllJournalEntries()
        return LocalDataExporter.exportAsCsv(snapshots, scores, water, food, journal)
    }

    suspend fun exportBackupBundle(): BackupBundle {
        return BackupBundle(
            snapshots = localStore.getRecentSnapshots(EXPORT_MAX_DAYS),
            scores = localStore.getRecentScores(EXPORT_MAX_DAYS),
            waterEntries = localStore.getAllWaterEntries(),
            foodLogs = localStore.getAllFoodLogs(),
            journalEntries = localStore.getAllJournalEntries(),
            nutritionProfile = localStore.getNutritionProfile()
        )
    }

    suspend fun restoreBackupBundle(bundle: BackupBundle, replaceExisting: Boolean): Int {
        if (replaceExisting) {
            localStore.clearAll()
        }
        val scoresByDate = bundle.scores.associateBy { it.date }
        for (snap in bundle.snapshots) {
            val score = scoresByDate[snap.date] ?: DailyScoreEntity(
                date = snap.date,
                recoveryScore = null,
                sleepScore = null,
                strainScore = null,
                baselineRestingHrBpm = null,
                baselineSleepMinutes = null,
                baselineDaysAvailable = 0,
                baselineStatus = "CALIBRATING",
                scoreExplanationJson = "{}"
            )
            localStore.upsertDay(snap, score)
        }
        for (w in bundle.waterEntries) {
            localStore.insertWaterEntry(w.copy(id = 0L))
        }
        for (f in bundle.foodLogs) {
            localStore.insertFoodLog(f.copy(id = 0L))
        }
        for (j in bundle.journalEntries) {
            localStore.upsertJournalEntry(j)
        }
        bundle.nutritionProfile?.let { profile ->
            localStore.upsertNutritionProfile(profile.copy(id = NutritionProfileEntity.SINGLETON_ID))
        }
        return bundle.totalItemCount
    }

    private suspend fun loadTrendHistory(limit: Int): List<DailyTrendPoint> {
        val snapshots = localStore.getRecentSnapshots(limit)
        val scoresByDate = localStore.getRecentScores(limit).associateBy { it.date }
        return snapshots
            .sortedBy { it.date }
            .map { entity ->
                val score = scoresByDate[entity.date]
                DailyTrendPoint(
                    date = LocalDate.parse(entity.date),
                    restingHrBpm = entity.reportedRestingHrBpm ?: entity.derivedRestingHrBpm,
                    sleepMinutes = entity.sleepDurationMinutes,
                    stepsCount = entity.stepsCount,
                    recoveryScore = score?.recoveryScore,
                    sleepScore = score?.sleepScore,
                    strainScore = score?.strainScore
                )
            }
    }

    private fun buildSnapshotEntity(
        snapshot: DailyBiometricSnapshot,
        derivedRestingHrBpm: Double?,
        reportedRestingHrBpm: Double?,
        restingHrSource: RestingHrSource?,
        syncedEpochMs: Long
    ): DailySnapshotEntity {
        val stageBreakdown = ScoreEngine.extractSleepStageBreakdown(snapshot.sleepSessions)
        val latestExercise = snapshot.exerciseSessions?.maxByOrNull { it.endTime }
        val latestBp = snapshot.latestBloodPressure
        val sleepSessions = snapshot.sleepSessions
        val exerciseSessions = snapshot.exerciseSessions
        val waveformBpm = downsampleHrWaveform(snapshot.heartRateSamples)

        return DailySnapshotEntity(
            date = snapshot.date.toString(),
            derivedRestingHrBpm = derivedRestingHrBpm,
            reportedRestingHrBpm = reportedRestingHrBpm,
            restingHrSource = restingHrSource?.name,
            latestHrBpm = snapshot.latestHeartRateSample?.bpm,
            minHrBpm = snapshot.minHeartRateBpm,
            avgHrBpm = snapshot.averageHeartRateBpm,
            maxHrBpm = snapshot.maxHeartRateBpm,
            hrSampleCount = snapshot.heartRateSamples?.size ?: 0,
            sleepDurationMinutes = snapshot.totalSleepDuration?.toMinutes(),
            sleepSessionCount = sleepSessions?.size ?: 0,
            sleepStageSummaryJson = LocalJsonCodec.encodeSleepStages(stageBreakdown),
            stepsCount = snapshot.stepsCount,
            exerciseMinutes = snapshot.totalExerciseDuration?.toMinutes(),
            exerciseSessionCount = exerciseSessions?.size ?: 0,
            latestExerciseLabel = latestExercise?.let { it.title ?: it.exerciseType },
            spo2Percentage = snapshot.spo2Percentage,
            latestSystolicMmHg = latestBp?.systolicMmHg,
            latestDiastolicMmHg = latestBp?.diastolicMmHg,
            latestBpEpochMs = latestBp?.timestamp?.toEpochMilli(),
            bpReadingCount = snapshot.bloodPressureReadings?.size ?: 0,
            lastSyncedEpochMs = syncedEpochMs,
            hourlyStepsJson = LocalJsonCodec.encodeLongList(snapshot.hourlyCumulativeSteps),
            hrWaveformJson = LocalJsonCodec.encodeIntList(waveformBpm),
            healthConnectWaterMl = snapshot.hydrationMl
        )
    }

    private fun downsampleHrWaveform(
        samples: List<com.pulsevault.app.model.HeartRateSample>?,
        maxBuckets: Int = 36
    ): List<Int> {
        val valid = samples
            ?.filter { it.bpm in 30L..220L }
            ?.sortedBy { it.timestamp }
            .orEmpty()
        if (valid.isEmpty()) return emptyList()
        if (valid.size <= maxBuckets) return valid.map { it.bpm.toInt() }
        val result = ArrayList<Int>(maxBuckets)
        val bucketSize = valid.size.toDouble() / maxBuckets.toDouble()
        for (i in 0 until maxBuckets) {
            val start = (i * bucketSize).toInt().coerceIn(0, valid.lastIndex)
            val end = (((i + 1) * bucketSize).toInt()).coerceIn(start + 1, valid.size)
            var maxInBucket = 0L
            for (j in start until end) {
                if (valid[j].bpm > maxInBucket) maxInBucket = valid[j].bpm
            }
            result += maxInBucket.toInt()
        }
        return result
    }

    private fun buildScoreEntity(result: DailyScoreResult): DailyScoreEntity {
        return DailyScoreEntity(
            date = result.date.toString(),
            recoveryScore = result.recoveryScore,
            sleepScore = result.sleepScore,
            strainScore = result.strainScore,
            baselineRestingHrBpm = result.baseline.restingHr?.mean,
            baselineSleepMinutes = result.baseline.sleepMinutes?.mean,
            baselineDaysAvailable = result.baseline.daysAvailable,
            baselineStatus = result.baseline.status.name,
            scoreExplanationJson = LocalJsonCodec.encodeScoreExplanation(result.explanation)
        )
    }

    private fun mapToTelemetryRecord(
        snapshot: DailySnapshotEntity,
        scoreEntity: DailyScoreEntity?
    ): DailyTelemetryRecord {
        val date = LocalDate.parse(snapshot.date)
        val source = snapshot.restingHrSource?.let { name ->
            RestingHrSource.entries.firstOrNull { it.name == name }
        }
        val stages = LocalJsonCodec.decodeSleepStages(snapshot.sleepStageSummaryJson)
        val scoreResult = scoreEntity?.let { mapToScoreResult(date, it) }

        return DailyTelemetryRecord(
            date = date,
            latestHrBpm = snapshot.latestHrBpm,
            minHrBpm = snapshot.minHrBpm,
            avgHrBpm = snapshot.avgHrBpm,
            maxHrBpm = snapshot.maxHrBpm,
            hrSampleCount = snapshot.hrSampleCount,
            reportedRestingHrBpm = snapshot.reportedRestingHrBpm,
            derivedRestingHrBpm = snapshot.derivedRestingHrBpm,
            restingHrSource = source,
            sleepDurationMinutes = snapshot.sleepDurationMinutes,
            sleepSessionCount = snapshot.sleepSessionCount,
            sleepStages = stages,
            stepsCount = snapshot.stepsCount,
            exerciseMinutes = snapshot.exerciseMinutes,
            exerciseSessionCount = snapshot.exerciseSessionCount,
            latestExerciseLabel = snapshot.latestExerciseLabel,
            spo2Percentage = snapshot.spo2Percentage,
            latestSystolicMmHg = snapshot.latestSystolicMmHg,
            latestDiastolicMmHg = snapshot.latestDiastolicMmHg,
            latestBpEpochMs = snapshot.latestBpEpochMs,
            bpReadingCount = snapshot.bpReadingCount,
            lastSyncedInstant = Instant.ofEpochMilli(snapshot.lastSyncedEpochMs),
            score = scoreResult,
            hourlyCumulativeSteps = LocalJsonCodec.decodeLongList(snapshot.hourlyStepsJson),
            hrWaveformBpm = LocalJsonCodec.decodeIntList(snapshot.hrWaveformJson),
            healthConnectWaterMl = snapshot.healthConnectWaterMl
        )
    }

    private fun mapToScoreResult(date: LocalDate, entity: DailyScoreEntity): DailyScoreResult {
        val status = BaselineStatus.entries.firstOrNull { it.name == entity.baselineStatus }
            ?: BaselineStatus.CALIBRATING
        val baseline = RollingBaseline(
            status = status,
            daysAvailable = entity.baselineDaysAvailable,
            restingHr = entity.baselineRestingHrBpm?.let {
                MetricBaseline(mean = it, stdDev = 0.0, sampleCount = entity.baselineDaysAvailable)
            },
            sleepMinutes = entity.baselineSleepMinutes?.let {
                MetricBaseline(mean = it, stdDev = 0.0, sampleCount = entity.baselineDaysAvailable)
            }
        )
        val explanation = LocalJsonCodec.decodeScoreExplanation(entity.scoreExplanationJson)
            ?: ScoreExplanation(
                baselineStatus = status,
                baselineDaysAvailable = entity.baselineDaysAvailable,
                restingHrSource = null,
                sleepFactors = emptyList(),
                recoveryFactors = emptyList(),
                strainFactors = emptyList()
            )
        return DailyScoreResult(
            date = date,
            recoveryScore = entity.recoveryScore,
            sleepScore = entity.sleepScore,
            strainScore = entity.strainScore,
            baseline = baseline,
            explanation = explanation
        )
    }

    companion object {
        const val MIN_HISTORY_WINDOW_DAYS = 14
        const val MAX_HISTORY_DAYS = 90
        private const val EXPORT_MAX_DAYS = 3650
    }
}
