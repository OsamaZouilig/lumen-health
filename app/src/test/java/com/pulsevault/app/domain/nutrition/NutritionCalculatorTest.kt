package com.pulsevault.app.domain.nutrition

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class NutritionCalculatorTest {

    @Test
    fun calculateBmr_matchesMifflinStJeorFormulaForAllSexOptions() {
        // Base = 10*70 + 6.25*175 - 5*30 = 700 + 1093.75 - 150 = 1643.75
        val male = NutritionCalculator.calculateBmr(BiologicalSex.MALE, 30, 175f, 70f)
        val female = NutritionCalculator.calculateBmr(BiologicalSex.FEMALE, 30, 175f, 70f)
        val unspecified = NutritionCalculator.calculateBmr(BiologicalSex.UNSPECIFIED, 30, 175f, 70f)

        assertEquals(1648.75, male, 0.001)
        assertEquals(1482.75, female, 0.001)
        assertEquals(1565.75, unspecified, 0.001)
        assertEquals((male + female) / 2.0, unspecified, 0.001)
    }

    @Test
    fun calculateTdee_appliesAllActivityMultipliers() {
        val bmr = 1600.0
        assertEquals(1920.0, NutritionCalculator.calculateTdee(bmr, ActivityLevel.SEDENTARY), 0.001)
        assertEquals(2200.0, NutritionCalculator.calculateTdee(bmr, ActivityLevel.LIGHT), 0.001)
        assertEquals(2480.0, NutritionCalculator.calculateTdee(bmr, ActivityLevel.MODERATE), 0.001)
        assertEquals(2760.0, NutritionCalculator.calculateTdee(bmr, ActivityLevel.ACTIVE), 0.001)
        assertEquals(3040.0, NutritionCalculator.calculateTdee(bmr, ActivityLevel.VERY_ACTIVE), 0.001)
    }

    @Test
    fun calculateTargets_appliesGoalDeltasAndMacroGramMath() {
        val base = NutritionProfile(
            sex = BiologicalSex.MALE,
            ageYears = 30,
            heightCm = 180f,
            weightKg = 80f,
            activityLevel = ActivityLevel.MODERATE,
            goal = NutritionGoal.MAINTAIN,
            proteinPct = 25,
            carbsPct = 45,
            fatPct = 30
        )
        // BMR = 800 + 1125 - 150 + 5 = 1780; TDEE = 1780 * 1.55 = 2759
        val maintain = NutritionCalculator.calculateTargets(base)
        assertTrue(maintain.hasCompleteProfile)
        assertFalse(maintain.isMidpointSexEstimate)
        assertFalse(maintain.wasFlooredForSafety)
        assertEquals(1780, maintain.bmrKcal)
        assertEquals(2759, maintain.tdeeKcal)
        assertEquals(2759, maintain.targetCaloriesKcal)
        assertEquals((2759 * 0.25 / 4.0).roundToInt(), maintain.targetProteinG)
        assertEquals((2759 * 0.45 / 4.0).roundToInt(), maintain.targetCarbsG)
        assertEquals((2759 * 0.30 / 9.0).roundToInt(), maintain.targetFatG)

        val lose = NutritionCalculator.calculateTargets(base.copy(goal = NutritionGoal.LOSE))
        assertEquals(2359, lose.targetCaloriesKcal)

        val gain = NutritionCalculator.calculateTargets(base.copy(goal = NutritionGoal.GAIN))
        assertEquals(3059, gain.targetCaloriesKcal)
    }

    @Test
    fun calculateTargets_enforcesSafeFloorAndMarksUnspecifiedMidpoint() {
        val smallProfile = NutritionProfile(
            sex = BiologicalSex.UNSPECIFIED,
            ageYears = 70,
            heightCm = 150f,
            weightKg = 45f,
            activityLevel = ActivityLevel.SEDENTARY,
            goal = NutritionGoal.LOSE
        )
        // BMR = 450 + 937.5 - 350 - 78 = 959.5; TDEE = 1151.4; LOSE = 751 -> floored to 1350
        val result = NutritionCalculator.calculateTargets(smallProfile)
        assertTrue(result.wasFlooredForSafety)
        assertTrue(result.isMidpointSexEstimate)
        assertEquals(NutritionCalculator.MIN_SAFE_CALORIES_UNSPECIFIED, result.targetCaloriesKcal)
    }

    @Test
    fun calculateTargets_manualOverrideBypassesBmrFormula() {
        val manual = NutritionProfile(
            useManualTargets = true,
            manualCaloriesKcal = 2450,
            manualProteinG = 180,
            manualCarbsG = 240,
            manualFatG = 85
        )
        val result = NutritionCalculator.calculateTargets(manual)
        assertTrue(result.isManualOverride)
        assertNull(result.bmrKcal)
        assertNull(result.tdeeKcal)
        assertEquals(2450, result.targetCaloriesKcal)
        assertEquals(180, result.targetProteinG)
        assertEquals(240, result.targetCarbsG)
        assertEquals(85, result.targetFatG)
    }

    @Test
    fun calculateTargets_incompleteProfileFallsBackGracefully() {
        val incomplete = NutritionProfile(ageYears = null, heightCm = 175f, weightKg = 70f)
        val result = NutritionCalculator.calculateTargets(incomplete)
        assertFalse(result.hasCompleteProfile)
        assertEquals(NutritionProfile.DEFAULT_CALORIES_KCAL, result.targetCaloriesKcal)
        assertNull(result.bmrKcal)
        assertNull(result.tdeeKcal)
    }

    @Test
    fun calculateSafeTargetCalories_enforcesBmrFloorOverSexFloor() {
        // BMR = 1936 > 1500 male floor; sedentary TDEE = 2323.2; -400 = 1923 -> floored to BMR 1936
        val (target, floored) = NutritionCalculator.calculateSafeTargetCalories(
            bmrKcal = 1936.0,
            tdeeKcal = 2323.2,
            sex = BiologicalSex.MALE,
            calorieDelta = -400
        )
        assertTrue(floored)
        assertEquals(1936, target)
    }

    @Test
    fun calculateSafeTargetCalories_enforces25PercentMaxDeficitOfTdee() {
        // BMR = 1500, TDEE = 2400, aggressive -1000 deficit -> raw 1400 -> 25% cap floor = 1800
        val (target, floored) = NutritionCalculator.calculateSafeTargetCalories(
            bmrKcal = 1500.0,
            tdeeKcal = 2400.0,
            sex = BiologicalSex.FEMALE,
            calorieDelta = -1000
        )
        assertTrue(floored)
        assertEquals(1800, target)
    }

    @Test
    fun calculateSafeTargetCalories_enforcesFemale1200FloorWhenBmrLower() {
        val (target, floored) = NutritionCalculator.calculateSafeTargetCalories(
            bmrKcal = 1050.0,
            tdeeKcal = 1260.0,
            sex = BiologicalSex.FEMALE,
            calorieDelta = -400
        )
        assertTrue(floored)
        assertEquals(NutritionCalculator.MIN_SAFE_CALORIES_FEMALE, target)
    }
}
