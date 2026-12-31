package com.pulsevault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_snapshots")
data class DailySnapshotEntity(
    @PrimaryKey
    val date: String,
    val derivedRestingHrBpm: Double?,
    val reportedRestingHrBpm: Double?,
    val restingHrSource: String?,
    val latestHrBpm: Long?,
    val minHrBpm: Long?,
    val avgHrBpm: Double?,
    val maxHrBpm: Long?,
    val hrSampleCount: Int,
    val sleepDurationMinutes: Long?,
    val sleepSessionCount: Int,
    val sleepStageSummaryJson: String?,
    val stepsCount: Long?,
    val exerciseMinutes: Long?,
    val exerciseSessionCount: Int,
    val latestExerciseLabel: String?,
    val spo2Percentage: Double?,
    val latestSystolicMmHg: Double?,
    val latestDiastolicMmHg: Double?,
    val latestBpEpochMs: Long?,
    val bpReadingCount: Int,
    val lastSyncedEpochMs: Long,
    val hourlyStepsJson: String? = null,
    val hrWaveformJson: String? = null,
    val healthConnectWaterMl: Int? = null
)
