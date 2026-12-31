package com.pulsevault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_scores")
data class DailyScoreEntity(
    @PrimaryKey
    val date: String,
    val recoveryScore: Int?,
    val sleepScore: Int?,
    val strainScore: Double?,
    val baselineRestingHrBpm: Double?,
    val baselineSleepMinutes: Double?,
    val baselineDaysAvailable: Int,
    val baselineStatus: String,
    val scoreExplanationJson: String
)
