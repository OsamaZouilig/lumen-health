package com.pulsevault.app.core.units

import java.util.Locale
import kotlin.math.roundToInt

enum class UnitSystem {
    METRIC,
    IMPERIAL
}

/**
 * Pure-Kotlin SI ↔ Imperial display & input conversion helper.
 * Storage, Health Connect sync, and NutritionCalculator math stay strictly in SI units.
 */
object UnitFormatter {

    const val ML_PER_FL_OZ = 29.5735
    const val LBS_PER_KG = 2.20462f
    const val CM_PER_INCH = 2.54
    const val KM_PER_MILE = 1.609344

    // --- Water (ml ↔ fl oz) ---

    fun mlToFlOz(ml: Int): Double = ml / ML_PER_FL_OZ

    fun flOzToMl(flOz: Double): Int = (flOz * ML_PER_FL_OZ).roundToInt()

    fun formatWaterValue(ml: Int, unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> String.format(Locale.US, "%,d", ml)
        UnitSystem.IMPERIAL -> String.format(Locale.US, "%.0f", mlToFlOz(ml))
    }

    fun formatWaterUnit(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "ml"
        UnitSystem.IMPERIAL -> "fl oz"
    }

    fun formatWater(ml: Int, unitSystem: UnitSystem): String =
        "${formatWaterValue(ml, unitSystem)} ${formatWaterUnit(unitSystem)}"

    fun quickAddAmountsMl(unitSystem: UnitSystem): Pair<Int, Int> = when (unitSystem) {
        UnitSystem.METRIC -> 250 to 500
        UnitSystem.IMPERIAL -> 237 to 473 // 8 fl oz & 16 fl oz
    }

    fun quickAddLabels(unitSystem: UnitSystem): Pair<String, String> = when (unitSystem) {
        UnitSystem.METRIC -> "+250 ml" to "+500 ml"
        UnitSystem.IMPERIAL -> "+8 oz" to "+16 oz"
    }

    fun waterGoalPresetsMl(unitSystem: UnitSystem): List<Pair<Int, String>> = when (unitSystem) {
        UnitSystem.METRIC -> listOf(
            1500 to "1.5 L",
            2000 to "2.0 L",
            2500 to "2.5 L",
            3000 to "3.0 L"
        )
        UnitSystem.IMPERIAL -> listOf(
            flOzToMl(50.0) to "50 oz",
            flOzToMl(64.0) to "64 oz",
            flOzToMl(80.0) to "80 oz",
            flOzToMl(100.0) to "100 oz"
        )
    }

    // --- Weight (kg ↔ lbs) ---

    fun kgToLbs(kg: Float): Float = kg * LBS_PER_KG

    fun lbsToKg(lbs: Float): Float = lbs / LBS_PER_KG

    fun formatWeight(kg: Float, unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> String.format(Locale.US, "%.1f kg", kg)
        UnitSystem.IMPERIAL -> String.format(Locale.US, "%.1f lbs", kgToLbs(kg))
    }

    // --- Height (cm ↔ ft / in) ---

    fun cmToFeetInches(cm: Float): Pair<Int, Int> {
        val totalInches = (cm / CM_PER_INCH).roundToInt().coerceAtLeast(0)
        return (totalInches / 12) to (totalInches % 12)
    }

    fun feetInchesToCm(feet: Int, inches: Int): Float {
        val totalInches = (feet.coerceAtLeast(0) * 12) + inches.coerceIn(0, 11)
        return (totalInches * CM_PER_INCH).toFloat()
    }

    fun formatHeight(cm: Float, unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> String.format(Locale.US, "%.0f cm", cm)
        UnitSystem.IMPERIAL -> {
            val (ft, inch) = cmToFeetInches(cm)
            "${ft}' ${inch}\""
        }
    }

    // --- Distance (km ↔ mi) ---

    fun kmToMiles(km: Double): Double = km / KM_PER_MILE

    fun milesToKm(miles: Double): Double = miles * KM_PER_MILE

    fun formatDistance(km: Double, unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> String.format(Locale.US, "%.1f km", km)
        UnitSystem.IMPERIAL -> String.format(Locale.US, "%.1f mi", kmToMiles(km))
    }

    // --- Temperature (°C ↔ °F) ---

    fun celsiusToFahrenheit(c: Double): Double = (c * 9.0 / 5.0) + 32.0

    fun fahrenheitToCelsius(f: Double): Double = (f - 32.0) * 5.0 / 9.0

    fun formatTemperature(c: Double, unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> String.format(Locale.US, "%.1f °C", c)
        UnitSystem.IMPERIAL -> String.format(Locale.US, "%.1f °F", celsiusToFahrenheit(c))
    }
}
