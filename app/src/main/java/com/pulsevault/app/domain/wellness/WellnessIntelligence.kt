package com.pulsevault.app.domain.wellness

import kotlin.math.roundToInt

/**
 * Neutral clean-room daily behavior journal tags stored strictly locally in encrypted Room.
 */
enum class JournalHabit {
    CAFFEINE_AFTER_2PM,
    LATE_MEAL,
    ALCOHOL,
    CREATINE,
    COLD_EXPOSURE,
    EVENING_STRETCH
}

data class DailyJournal(
    val dateIso: String,
    val completedHabits: Set<JournalHabit> = emptySet()
)

data class SleepNeedResult(
    val recommendedMinutes: Int,
    val baseNeedMinutes: Int,
    val strainBonusMinutes: Int,
    val sleepDebtMinutes: Int,
    val napCreditMinutes: Int
)

data class DailyCardioInput(
    val dateIso: String,
    val strainScore: Double?,
    val exerciseMinutes: Long?,
    val stepsCount: Long?
)

data class WeeklyCardioPointsResult(
    val totalPoints: Int,
    val targetPoints: Int = DEFAULT_WEEKLY_TARGET,
    val activeDaysCount: Int,
    val dailyPoints: List<Pair<String, Int>>
) {
    companion object {
        const val DEFAULT_WEEKLY_TARGET = 100
    }
}

/**
 * Pure-Kotlin deterministic wellness intelligence calculators.
 * General wellness estimates only — zero cloud, zero AI, zero trademarked metrics.
 */
object WellnessIntelligence {

    const val DEFAULT_BASE_SLEEP_MINUTES = 480
    const val MIN_BASE_SLEEP_MINUTES = 420
    const val MAX_BASE_SLEEP_MINUTES = 540
    const val MAX_STRAIN_BONUS_MINUTES = 60
    const val MAX_SLEEP_DEBT_MINUTES = 180
    const val MAX_NAP_CREDIT_MINUTES = 90
    const val MIN_RECOMMENDED_SLEEP_MINUTES = 360
    const val MAX_RECOMMENDED_SLEEP_MINUTES = 660

    const val MAX_DAILY_CARDIO_POINTS = 35
    const val WEEKLY_CARDIO_TARGET = 100

    /**
     * Computes dynamic Sleep Need = Base Sleep + Strain Bonus + Accrued Debt − Nap Credit.
     */
    fun calculateSleepNeed(
        baselineSleepMinutes: Double?,
        todayStrainScore: Double?,
        prior7DaySleepMinutes: List<Long>,
        napMinutesToday: Long = 0L
    ): SleepNeedResult {
        val base = baselineSleepMinutes
            ?.takeIf { it > 0.0 && !it.isNaN() && !it.isInfinite() }
            ?.roundToInt()
            ?.coerceIn(MIN_BASE_SLEEP_MINUTES, MAX_BASE_SLEEP_MINUTES)
            ?: DEFAULT_BASE_SLEEP_MINUTES

        val strain = (todayStrainScore ?: 0.0)
            .takeIf { !it.isNaN() && !it.isInfinite() }
            ?.coerceIn(0.0, 100.0)
            ?: 0.0
        val strainBonus = (strain * 0.60).roundToInt().coerceIn(0, MAX_STRAIN_BONUS_MINUTES)

        val rawDebt = prior7DaySleepMinutes
            .takeLast(7)
            .sumOf { minutes -> (base - minutes.toInt()).coerceAtLeast(0) }
        val debt = (rawDebt * 0.35).roundToInt().coerceIn(0, MAX_SLEEP_DEBT_MINUTES)

        val napCredit = napMinutesToday.coerceAtLeast(0L).toInt().coerceIn(0, MAX_NAP_CREDIT_MINUTES)
        val recommended = (base + strainBonus + debt - napCredit)
            .coerceIn(MIN_RECOMMENDED_SLEEP_MINUTES, MAX_RECOMMENDED_SLEEP_MINUTES)

        return SleepNeedResult(
            recommendedMinutes = recommended,
            baseNeedMinutes = base,
            strainBonusMinutes = strainBonus,
            sleepDebtMinutes = debt,
            napCreditMinutes = napCredit
        )
    }

    /**
     * Computes neutral 7-day rolling "Weekly Cardio Points" from daily strain, exercise minutes,
     * and active steps above 3,000. Each day is capped at [MAX_DAILY_CARDIO_POINTS].
     */
    fun calculateWeeklyCardioPoints(
        last7Days: List<DailyCardioInput>,
        targetPoints: Int = WEEKLY_CARDIO_TARGET
    ): WeeklyCardioPointsResult {
        val window = last7Days.takeLast(7)
        var total = 0
        var activeDays = 0
        val breakdown = ArrayList<Pair<String, Int>>(window.size)

        for (day in window) {
            val strainPart = ((day.strainScore ?: 0.0).coerceIn(0.0, 100.0) * 0.28).coerceAtMost(28.0)
            val exercisePart = ((day.exerciseMinutes ?: 0L).coerceAtLeast(0L) * 0.12).coerceAtMost(10.8)
            val extraSteps = ((day.stepsCount ?: 0L) - 3_000L).coerceAtLeast(0L)
            val stepPart = (extraSteps / 2_500.0).coerceAtMost(4.0)

            val dayPoints = (strainPart + exercisePart + stepPart)
                .roundToInt()
                .coerceIn(0, MAX_DAILY_CARDIO_POINTS)

            if (dayPoints >= 5) activeDays += 1
            total += dayPoints
            breakdown.add(day.dateIso to dayPoints)
        }

        return WeeklyCardioPointsResult(
            totalPoints = total,
            targetPoints = targetPoints,
            activeDaysCount = activeDays,
            dailyPoints = breakdown
        )
    }

    fun formatDurationHm(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return "${h}h ${m}m"
    }
}
