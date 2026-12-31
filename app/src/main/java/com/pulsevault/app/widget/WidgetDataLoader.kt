package com.pulsevault.app.widget

import android.content.Context
import android.content.res.Resources
import androidx.compose.ui.graphics.Color
import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.core.units.UnitSystem
import com.pulsevault.app.data.local.PulseVaultDatabase
import com.pulsevault.app.data.settings.SharedPrefsAppSettingsStore
import com.pulsevault.app.domain.nutrition.NutritionCalculator
import com.pulsevault.app.domain.nutrition.NutritionProfile
import com.pulsevault.app.domain.wellness.WellnessIntelligence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class WidgetSnapshot(
    val isLocked: Boolean,
    val unitSystem: UnitSystem,
    val resources: Resources,
    val recoveryScore: Int? = null,
    val restingHrBpm: Double? = null,
    val sleepNeedMinutes: Int = WellnessIntelligence.DEFAULT_BASE_SLEEP_MINUTES,
    val sleepDebtMinutes: Int = 0,
    val baselineDaysAvailable: Int = 0,
    val isCalibrating: Boolean = true,
    val waterIntakeMl: Int = 0,
    val waterGoalMl: Int = 2000,
    val stepsCount: Long? = null,
    val hideCalorieTargets: Boolean = false,
    val caloriesConsumed: Int = 0,
    val caloriesTarget: Int = 2000,
    val strainScore: Double? = null
)

object WidgetPalette {
    val Background = Color(0xFF8B68A8)
    val CardSurface = Color(0xFFFFFFFF)
    val InkPrimary = Color(0xFF2B2333)
    val InkSecondary = Color(0xFF6E6478)
    val Accent = Color(0xFF7F569C)
    val StepsBar = Color(0xFF7F569C)
    val CaloriesBar = Color(0xFFC86D98)
    val OnLavender = Color(0xFFFFFFFF)
    val OnLavenderMuted = Color(0xFFF1EBF6)
    val PillBg = Color(0xFFEDE4F5)
    val TrackBg = Color(0xFFE7DFEF)
    val FrostedSurface = Color(0x33FFFFFF)
}

object WidgetDataLoader {
    suspend fun load(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val settings = SharedPrefsAppSettingsStore(appContext).load()
        val res = LocaleHelper.localizedResources(appContext, settings.language)
        val isLocked = settings.appLockEnabled && !settings.allowWidgetsWhileLocked
        if (isLocked) {
            return@withContext WidgetSnapshot(
                isLocked = true,
                unitSystem = settings.unitSystem,
                resources = res
            )
        }

        val today = LocalDate.now()
        val todayIso = today.toString()
        val dao = try {
            PulseVaultDatabase.getInstance(appContext).pulseVaultDao()
        } catch (_: com.pulsevault.app.data.local.KeystoreKeyLostException) {
            return@withContext WidgetSnapshot(
                isLocked = true,
                unitSystem = settings.unitSystem,
                resources = res
            )
        }

        val snap = dao.getSnapshot(todayIso) ?: dao.getLatestSnapshot()
        val score = snap?.let { dao.getScore(it.date) }
        val priorSleeps = dao.getSnapshotsBetween(
            today.minusDays(7).toString(),
            today.minusDays(1).toString()
        ).mapNotNull { it.sleepDurationMinutes }

        val sleepNeed = WellnessIntelligence.calculateSleepNeed(
            baselineSleepMinutes = score?.baselineSleepMinutes,
            todayStrainScore = score?.strainScore,
            prior7DaySleepMinutes = priorSleeps
        )

        val localWater = dao.getWaterEntriesForDate(todayIso).sumOf { it.amountMl.coerceAtLeast(0) }
        val hcWater = dao.getSnapshot(todayIso)?.healthConnectWaterMl ?: 0
        val caloriesConsumed = dao.getFoodLogsForDate(todayIso).sumOf { it.calories.coerceAtLeast(0) }
        val nutritionProfile = dao.getNutritionProfile()?.toDomain() ?: NutritionProfile()
        val targets = NutritionCalculator.calculateTargets(nutritionProfile)

        val daysAvailable = score?.baselineDaysAvailable ?: 0
        val isCalibrating = score?.baselineStatus != "READY"

        WidgetSnapshot(
            isLocked = false,
            unitSystem = settings.unitSystem,
            resources = res,
            recoveryScore = score?.recoveryScore,
            restingHrBpm = snap?.reportedRestingHrBpm ?: snap?.derivedRestingHrBpm,
            sleepNeedMinutes = sleepNeed.recommendedMinutes,
            sleepDebtMinutes = sleepNeed.sleepDebtMinutes,
            baselineDaysAvailable = daysAvailable,
            isCalibrating = isCalibrating,
            waterIntakeMl = localWater + hcWater,
            waterGoalMl = settings.dailyWaterGoalMl,
            stepsCount = snap?.stepsCount,
            hideCalorieTargets = settings.hideCalorieAndWeightTargets,
            caloriesConsumed = caloriesConsumed,
            caloriesTarget = targets.targetCaloriesKcal,
            strainScore = score?.strainScore
        )
    }
}
