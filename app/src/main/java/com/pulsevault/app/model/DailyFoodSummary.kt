package com.pulsevault.app.model

import androidx.compose.runtime.Immutable
import com.pulsevault.app.domain.nutrition.MealType
import java.time.LocalDate

@Immutable
data class FoodLogItem(
    val id: Long,
    val date: LocalDate,
    val mealType: MealType,
    val name: String,
    val calories: Int,
    val proteinG: Float,
    val carbsG: Float,
    val fatG: Float,
    val servingLabel: String? = null,
    val timestampMs: Long
)

@Immutable
data class RecentFoodTemplate(
    val name: String,
    val mealType: MealType,
    val calories: Int,
    val proteinG: Float,
    val carbsG: Float,
    val fatG: Float,
    val servingLabel: String? = null
)

@Immutable
data class DailyFoodSummary(
    val date: LocalDate,
    val entries: List<FoodLogItem> = emptyList()
) {
    val totalCalories: Int
        get() = entries.sumOf { it.calories.coerceAtLeast(0) }

    val totalProteinG: Float
        get() = entries.sumOf { it.proteinG.coerceAtLeast(0f).toDouble() }.toFloat()

    val totalCarbsG: Float
        get() = entries.sumOf { it.carbsG.coerceAtLeast(0f).toDouble() }.toFloat()

    val totalFatG: Float
        get() = entries.sumOf { it.fatG.coerceAtLeast(0f).toDouble() }.toFloat()

    fun entriesForMeal(mealType: MealType): List<FoodLogItem> =
        entries.filter { it.mealType == mealType }
}
