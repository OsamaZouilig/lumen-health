package com.pulsevault.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pulsevault.app.domain.nutrition.ActivityLevel
import com.pulsevault.app.domain.nutrition.BiologicalSex
import com.pulsevault.app.domain.nutrition.NutritionGoal
import com.pulsevault.app.domain.nutrition.NutritionProfile

/**
 * Single-row encrypted Room entity storing optional nutrition/BMR inputs
 * (height, weight, age, activity level, goal, and macro preferences) strictly
 * inside the SQLCipher AES-256 database.
 */
@Entity(tableName = "nutrition_profile")
data class NutritionProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val sex: String,
    val ageYears: Int?,
    val heightCm: Float?,
    val weightKg: Float?,
    val activityLevel: String,
    val goal: String,
    val useManualTargets: Boolean,
    val manualCaloriesKcal: Int,
    val manualProteinG: Int,
    val manualCarbsG: Int,
    val manualFatG: Int,
    val proteinPct: Int,
    val carbsPct: Int,
    val fatPct: Int
) {
    fun toDomain(): NutritionProfile = NutritionProfile(
        sex = BiologicalSex.entries.firstOrNull { it.name == sex } ?: BiologicalSex.UNSPECIFIED,
        ageYears = ageYears?.takeIf { it > 0 },
        heightCm = heightCm?.takeIf { it > 0f },
        weightKg = weightKg?.takeIf { it > 0f },
        activityLevel = ActivityLevel.entries.firstOrNull { it.name == activityLevel } ?: ActivityLevel.MODERATE,
        goal = NutritionGoal.entries.firstOrNull { it.name == goal } ?: NutritionGoal.MAINTAIN,
        useManualTargets = useManualTargets,
        manualCaloriesKcal = manualCaloriesKcal.coerceIn(800, 10_000),
        manualProteinG = manualProteinG.coerceIn(0, 600),
        manualCarbsG = manualCarbsG.coerceIn(0, 1200),
        manualFatG = manualFatG.coerceIn(0, 400),
        proteinPct = proteinPct.coerceIn(0, 100),
        carbsPct = carbsPct.coerceIn(0, 100),
        fatPct = fatPct.coerceIn(0, 100)
    )

    companion object {
        const val SINGLETON_ID = 1

        fun fromDomain(profile: NutritionProfile): NutritionProfileEntity = NutritionProfileEntity(
            id = SINGLETON_ID,
            sex = profile.sex.name,
            ageYears = profile.ageYears?.takeIf { it > 0 },
            heightCm = profile.heightCm?.takeIf { it > 0f },
            weightKg = profile.weightKg?.takeIf { it > 0f },
            activityLevel = profile.activityLevel.name,
            goal = profile.goal.name,
            useManualTargets = profile.useManualTargets,
            manualCaloriesKcal = profile.manualCaloriesKcal.coerceIn(800, 10_000),
            manualProteinG = profile.manualProteinG.coerceIn(0, 600),
            manualCarbsG = profile.manualCarbsG.coerceIn(0, 1200),
            manualFatG = profile.manualFatG.coerceIn(0, 400),
            proteinPct = profile.proteinPct.coerceIn(0, 100),
            carbsPct = profile.carbsPct.coerceIn(0, 100),
            fatPct = profile.fatPct.coerceIn(0, 100)
        )
    }
}
