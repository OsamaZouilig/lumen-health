package com.pulsevault.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

@Immutable
data class DailyWaterSummary(
    val date: LocalDate,
    val localIntakeMl: Int = 0,
    val healthConnectIntakeMl: Int = 0,
    val goalMl: Int = DEFAULT_GOAL_ML,
    val entryCount: Int = 0
) {
    val totalIntakeMl: Int
        get() = (localIntakeMl + healthConnectIntakeMl).coerceAtLeast(0)

    val progressFraction: Float
        get() = if (goalMl <= 0) 0f else (totalIntakeMl.toFloat() / goalMl.toFloat()).coerceIn(0f, 1f)

    companion object {
        const val DEFAULT_GOAL_ML = 2000
    }
}
