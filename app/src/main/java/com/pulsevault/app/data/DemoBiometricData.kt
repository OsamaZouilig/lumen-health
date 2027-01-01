package com.pulsevault.app.data

import com.pulsevault.app.domain.nutrition.MealType
import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.DailyScoreResult
import com.pulsevault.app.domain.scoring.MetricBaseline
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.domain.scoring.RollingBaseline
import com.pulsevault.app.domain.scoring.ScoreComponentDelta
import com.pulsevault.app.domain.scoring.ScoreExplanation
import com.pulsevault.app.domain.scoring.SleepStageBreakdown
import com.pulsevault.app.domain.wellness.DailyJournal
import com.pulsevault.app.domain.wellness.JournalHabit
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.DailyTrendPoint
import com.pulsevault.app.model.DailyWaterSummary
import com.pulsevault.app.model.FoodLogItem
import java.time.Instant
import java.time.LocalDate

/**
 * Generates realistic synthetic wellness data strictly in memory for screenshots and demos.
 * Never written to Room, SQLCipher, or SharedPreferences.
 */
object DemoBiometricData {

    data class DemoSnapshotBundle(
        val todayTelemetry: DailyTelemetryRecord,
        val trendHistory: List<DailyTrendPoint>,
        val snapshotsByDate: Map<LocalDate, DailyTelemetryRecord>,
        val waterByDate: Map<LocalDate, DailyWaterSummary>,
        val foodByDate: Map<LocalDate, DailyFoodSummary>,
        val journalByDate: Map<LocalDate, DailyJournal>,
        val todayWater: DailyWaterSummary
    )

    fun build(today: LocalDate, waterGoalMl: Int, includeSpo2AndBp: Boolean): DemoSnapshotBundle {
        val snapshots = linkedMapOf<LocalDate, DailyTelemetryRecord>()
        val waterMap = linkedMapOf<LocalDate, DailyWaterSummary>()
        val foodMap = linkedMapOf<LocalDate, DailyFoodSummary>()
        val journalMap = linkedMapOf<LocalDate, DailyJournal>()
        val trends = mutableListOf<DailyTrendPoint>()

        val baseline = RollingBaseline(
            status = BaselineStatus.READY,
            daysAvailable = 14,
            restingHr = MetricBaseline(mean = 56.4, stdDev = 1.9, sampleCount = 14),
            sleepMinutes = MetricBaseline(mean = 452.0, stdDev = 24.0, sampleCount = 14),
            steps = MetricBaseline(mean = 8200.0, stdDev = 1600.0, sampleCount = 14),
            strainLoad = MetricBaseline(mean = 44.0, stdDev = 11.0, sampleCount = 14)
        )

        for (offset in 13L downTo 0L) {
            val d = today.minusDays(offset)
            val idx = (13L - offset).toInt()
            val steps = 6400L + (idx * 370L) % 4800L
            val rhr = 54.5 + ((idx % 5) * 0.7)
            val sleepMin = 420L + ((idx % 4) * 20L)
            val recovery = 68 + ((idx * 7) % 24)
            val sleepScore = 76 + ((idx * 5) % 19)
            val dailyLoad = 28.0 + ((idx * 11) % 45)
            val exMin = if (idx % 2 == 0) 35L else 50L
            val spo2 = if (includeSpo2AndBp) 97.2 + ((idx % 3) * 0.4) else null
            val sys = if (includeSpo2AndBp) 116.0 + (idx % 6) else null
            val dia = if (includeSpo2AndBp) 74.0 + (idx % 4) else null

            val hourly = List(24) { h ->
                val frac = when {
                    h < 7 -> 0.02
                    h < 12 -> 0.06 + (h - 6) * 0.07
                    h < 18 -> 0.42 + (h - 11) * 0.07
                    else -> (0.85 + (h - 17) * 0.025).coerceAtMost(1.0)
                }
                (steps * frac).toLong()
            }
            val waveform = List(36) { i ->
                56 + ((i * 7) % 26) + if (i in 18..25) 38 else 0
            }

            val score = DailyScoreResult(
                date = d,
                recoveryScore = recovery,
                sleepScore = sleepScore,
                strainScore = dailyLoad,
                baseline = baseline,
                explanation = ScoreExplanation(
                    baselineStatus = BaselineStatus.READY,
                    baselineDaysAvailable = 14,
                    restingHrSource = RestingHrSource.DERIVED_SLEEP_P10,
                    sleepFactors = listOf(
                        ScoreComponentDelta("Sleep duration", "${sleepMin / 60}h ${sleepMin % 60}m", "7h 32m base", "+18m", 88.0)
                    ),
                    recoveryFactors = listOf(
                        ScoreComponentDelta("Resting HR vs base", String.format("%.1f bpm", rhr), "56.4 bpm", "-1.2 bpm", 84.0)
                    ),
                    strainFactors = listOf(
                        ScoreComponentDelta("Exercise load", "${exMin}m", "×0.6/min", "+${exMin * 0.6} load", 42.0)
                    )
                )
            )

            val record = DailyTelemetryRecord(
                date = d,
                latestHrBpm = 64L + (idx % 9),
                minHrBpm = 49L,
                avgHrBpm = 66.8,
                maxHrBpm = 144L,
                hrSampleCount = 980,
                reportedRestingHrBpm = null,
                derivedRestingHrBpm = rhr,
                restingHrSource = RestingHrSource.DERIVED_SLEEP_P10,
                sleepDurationMinutes = sleepMin,
                sleepSessionCount = 1,
                sleepStages = SleepStageBreakdown(deepMinutes = 86L, remMinutes = 98L, lightMinutes = sleepMin - 184L),
                stepsCount = steps,
                exerciseMinutes = exMin,
                exerciseSessionCount = 1,
                latestExerciseLabel = if (idx % 2 == 0) "Outdoor Walk" else "Easy Run",
                spo2Percentage = spo2,
                latestSystolicMmHg = sys,
                latestDiastolicMmHg = dia,
                latestBpEpochMs = if (includeSpo2AndBp) Instant.now().toEpochMilli() else null,
                bpReadingCount = if (includeSpo2AndBp) 1 else 0,
                lastSyncedInstant = Instant.now(),
                score = score,
                hourlyCumulativeSteps = hourly,
                hrWaveformBpm = waveform,
                healthConnectWaterMl = 250
            )
            snapshots[d] = record
            trends.add(
                DailyTrendPoint(
                    date = d,
                    restingHrBpm = rhr,
                    sleepMinutes = sleepMin,
                    recoveryScore = recovery,
                    strainScore = dailyLoad
                )
            )

            val waterMl = 1250 + ((idx % 4) * 250)
            waterMap[d] = DailyWaterSummary(
                date = d,
                localIntakeMl = waterMl,
                healthConnectIntakeMl = 250,
                goalMl = waterGoalMl,
                entryCount = waterMl / 250
            )

            foodMap[d] = DailyFoodSummary(
                date = d,
                entries = listOf(
                    FoodLogItem(1L, d, MealType.BREAKFAST, "Oatmeal & berries", 420, 18f, 64f, 10f, "1 bowl", 1L),
                    FoodLogItem(2L, d, MealType.LUNCH, "Mediterranean salad", 610, 38f, 48f, 26f, "1 plate", 2L),
                    FoodLogItem(3L, d, MealType.SNACK, "Greek yogurt", 190, 17f, 14f, 6f, "1 cup", 3L)
                )
            )

            journalMap[d] = DailyJournal(
                dateIso = d.toString(),
                completedHabits = setOf(JournalHabit.CREATINE, JournalHabit.EVENING_STRETCH)
            )
        }

        val todayRecord = snapshots.getValue(today)
        val todayWater = waterMap.getValue(today)
        return DemoSnapshotBundle(
            todayTelemetry = todayRecord,
            trendHistory = trends,
            snapshotsByDate = snapshots,
            waterByDate = waterMap,
            foodByDate = foodMap,
            journalByDate = journalMap,
            todayWater = todayWater
        )
    }
}
