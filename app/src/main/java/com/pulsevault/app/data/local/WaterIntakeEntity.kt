package com.pulsevault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "water_intake_entries")
data class WaterIntakeEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String,
    val amountMl: Int,
    val loggedEpochMs: Long,
    val source: String = "LOCAL"
)
