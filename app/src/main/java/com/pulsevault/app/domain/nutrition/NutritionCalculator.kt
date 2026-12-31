package com.pulsevault.app.domain.nutrition

import kotlin.math.roundToInt

enum class BiologicalSex(val mifflinOffset: Int) {
    MALE(5),
    FEMALE(-161),
    UNSPECIFIED(-78)
}

enum class ActivityLevel(val multiplier: Double) {
    SEDENTARY(1.2),
    LIGHT(1.375),
    MODERATE(1.55),
    ACTIVE(1.725),
    VERY_ACTIVE(1.9)
}

enum class NutritionGoal(val calorieDelta: Int) {
    LOSE(-400),
    MAINTAIN(0),
    GAIN(300)
}

enum class MealType {
    BREAKFAST,
    LUNCH,
    DINNER,
    SNACK;

    companion object {
        fun fromNameOrDefault(raw: String?): MealType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SNACK
    }
}

/**
 * Pure-Kotlin profile for deterministic wellness energy & macro target estimates.
 * Optional biometric inputs stay strictly on device.
 */
data class NutritionProfile(
    val sex: BiologicalSex = BiologicalSex.UNSPECIFIED,
    val ageYears: Int? = null,
    val heightCm: Float? = null,
    val weightKg: Float? = null,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val goal: NutritionGoal = NutritionGoal.MAINTAIN,
    val useManualTargets: Boolean = false,
    val manualCaloriesKcal: Int = DEFAULT_CALORIES_KCAL,
    val manualProteinG: Int = DEFAULT_PROTEIN_G,
    val manualCarbsG: Int = DEFAULT_CARBS_G,
    val manualFatG: Int = DEFAULT_FAT_G,
    val proteinPct: Int = DEFAULT_PROTEIN_PCT,
    val carbsPct: Int = DEFAULT_CARBS_PCT,
    val fatPct: Int = DEFAULT_FAT_PCT
) {
    companion object {
        const val DEFAULT_CALORIES_KCAL = 2000
        const val DEFAULT_PROTEIN_G = 125
        const val DEFAULT_CARBS_G = 225
        const val DEFAULT_FAT_G = 67
        const val DEFAULT_PROTEIN_PCT = 25
        const val DEFAULT_CARBS_PCT = 45
        const val DEFAULT_FAT_PCT = 30
    }
}

data class NutritionTargets(
    val bmrKcal: Int?,
    val tdeeKcal: Int?,
    val targetCaloriesKcal: Int,
    val targetProteinG: Int,
    val targetCarbsG: Int,
    val targetFatG: Int,
    val isManualOverride: Boolean,
    val isMidpointSexEstimate: Boolean,
    val wasFlooredForSafety: Boolean,
    val hasCompleteProfile: Boolean
)

/**
 * Deterministic Mifflin-St Jeor BMR / TDEE & balanced macro calculator.
 * General wellness estimates only — never clinical or dietetic prescriptions.
 */
object NutritionCalculator {

    const val KCAL_PER_GRAM_PROTEIN = 4.0
    const val KCAL_PER_GRAM_CARBS = 4.0
    const val KCAL_PER_GRAM_FAT = 9.0

    const val MIN_SAFE_CALORIES_MALE = 1500
    const val MIN_SAFE_CALORIES_FEMALE = 1200
    const val MIN_SAFE_CALORIES_UNSPECIFIED = 1350
    const val MAX_DEFICIT_TDEE_FRACTION = 0.25

    const val MIN_AGE = 13
    const val MAX_AGE = 120
    const val MIN_HEIGHT_CM = 100f
    const val MAX_HEIGHT_CM = 250f
    const val MIN_WEIGHT_KG = 30f
    const val MAX_WEIGHT_KG = 300f

    fun calculateBmr(
        sex: BiologicalSex,
        ageYears: Int,
        heightCm: Float,
        weightKg: Float
    ): Double {
        return (10.0 * weightKg) + (6.25 * heightCm) - (5.0 * ageYears) + sex.mifflinOffset
    }

    fun calculateTdee(
        bmrKcal: Double,
        activityLevel: ActivityLevel
    ): Double = bmrKcal * activityLevel.multiplier

    fun safeCalorieFloor(sex: BiologicalSex): Int = when (sex) {
        BiologicalSex.MALE -> MIN_SAFE_CALORIES_MALE
        BiologicalSex.FEMALE -> MIN_SAFE_CALORIES_FEMALE
        BiologicalSex.UNSPECIFIED -> MIN_SAFE_CALORIES_UNSPECIFIED
    }

    /**
     * Applies non-clinical wellness safety floors:
     * - Never auto-recommend below `max(BMR, sex floor)` (`1,200` F / `1,500` M / `1,350` unspecified).
     * - Never allow a deficit exceeding `25%` of TDEE.
     */
    fun calculateSafeTargetCalories(
        bmrKcal: Double,
        tdeeKcal: Double,
        sex: BiologicalSex,
        calorieDelta: Int
    ): Pair<Int, Boolean> {
        val rawTarget = (tdeeKcal + calorieDelta).roundToInt()
        val baseFloor = maxOf(bmrKcal.roundToInt(), safeCalorieFloor(sex))
        val effectiveFloor = if (calorieDelta < 0) {
            val maxDeficitFloor = (tdeeKcal * (1.0 - MAX_DEFICIT_TDEE_FRACTION)).roundToInt()
            maxOf(baseFloor, maxDeficitFloor)
        } else {
            baseFloor
        }
        val floored = rawTarget < effectiveFloor
        return (if (floored) effectiveFloor else rawTarget) to floored
    }

    fun calculateTargets(profile: NutritionProfile): NutritionTargets {
        if (profile.useManualTargets) {
            val cal = profile.manualCaloriesKcal.coerceIn(800, 10_000)
            val pro = profile.manualProteinG.coerceIn(0, 600)
            val carb = profile.manualCarbsG.coerceIn(0, 1200)
            val fat = profile.manualFatG.coerceIn(0, 400)
            return NutritionTargets(
                bmrKcal = null,
                tdeeKcal = null,
                targetCaloriesKcal = cal,
                targetProteinG = pro,
                targetCarbsG = carb,
                targetFatG = fat,
                isManualOverride = true,
                isMidpointSexEstimate = false,
                wasFlooredForSafety = false,
                hasCompleteProfile = true
            )
        }

        val age = profile.ageYears
        val height = profile.heightCm
        val weight = profile.weightKg
        val isComplete = age != null && age in MIN_AGE..MAX_AGE &&
            height != null && height in MIN_HEIGHT_CM..MAX_HEIGHT_CM &&
            weight != null && weight in MIN_WEIGHT_KG..MAX_WEIGHT_KG

        if (!isComplete) {
            val (pG, cG, fG) = computeMacroGrams(
                calories = NutritionProfile.DEFAULT_CALORIES_KCAL,
                proteinPct = profile.proteinPct,
                carbsPct = profile.carbsPct,
                fatPct = profile.fatPct
            )
            return NutritionTargets(
                bmrKcal = null,
                tdeeKcal = null,
                targetCaloriesKcal = NutritionProfile.DEFAULT_CALORIES_KCAL,
                targetProteinG = pG,
                targetCarbsG = cG,
                targetFatG = fG,
                isManualOverride = false,
                isMidpointSexEstimate = profile.sex == BiologicalSex.UNSPECIFIED,
                wasFlooredForSafety = false,
                hasCompleteProfile = false
            )
        }

        val bmr = calculateBmr(profile.sex, age!!, height!!, weight!!)
        val tdee = calculateTdee(bmr, profile.activityLevel)
        val (finalCalories, floored) = calculateSafeTargetCalories(
            bmrKcal = bmr,
            tdeeKcal = tdee,
            sex = profile.sex,
            calorieDelta = profile.goal.calorieDelta
        )

        val (pG, cG, fG) = computeMacroGrams(
            calories = finalCalories,
            proteinPct = profile.proteinPct,
            carbsPct = profile.carbsPct,
            fatPct = profile.fatPct
        )

        return NutritionTargets(
            bmrKcal = bmr.roundToInt(),
            tdeeKcal = tdee.roundToInt(),
            targetCaloriesKcal = finalCalories,
            targetProteinG = pG,
            targetCarbsG = cG,
            targetFatG = fG,
            isManualOverride = false,
            isMidpointSexEstimate = profile.sex == BiologicalSex.UNSPECIFIED,
            wasFlooredForSafety = floored,
            hasCompleteProfile = true
        )
    }

    fun computeMacroGrams(
        calories: Int,
        proteinPct: Int,
        carbsPct: Int,
        fatPct: Int
    ): Triple<Int, Int, Int> {
        val safeP = proteinPct.coerceAtLeast(0)
        val safeC = carbsPct.coerceAtLeast(0)
        val safeF = fatPct.coerceAtLeast(0)
        val sum = safeP + safeC + safeF
        val (np, nc, nf) = if (sum <= 0) {
            Triple(
                NutritionProfile.DEFAULT_PROTEIN_PCT.toDouble(),
                NutritionProfile.DEFAULT_CARBS_PCT.toDouble(),
                NutritionProfile.DEFAULT_FAT_PCT.toDouble()
            )
        } else {
            Triple(safeP.toDouble() / sum * 100.0, safeC.toDouble() / sum * 100.0, safeF.toDouble() / sum * 100.0)
        }
        val safeCal = calories.coerceAtLeast(0).toDouble()
        val pG = ((safeCal * (np / 100.0)) / KCAL_PER_GRAM_PROTEIN).roundToInt()
        val cG = ((safeCal * (nc / 100.0)) / KCAL_PER_GRAM_CARBS).roundToInt()
        val fG = ((safeCal * (nf / 100.0)) / KCAL_PER_GRAM_FAT).roundToInt()
        return Triple(pG, cG, fG)
    }
}
