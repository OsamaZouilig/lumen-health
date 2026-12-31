package com.pulsevault.app.data.settings

import android.content.Context
import androidx.compose.runtime.Immutable
import com.pulsevault.app.core.units.UnitSystem
import com.pulsevault.app.domain.nutrition.ActivityLevel
import com.pulsevault.app.domain.nutrition.BiologicalSex
import com.pulsevault.app.domain.nutrition.NutritionGoal
import com.pulsevault.app.domain.nutrition.NutritionProfile
import com.pulsevault.app.model.DailyWaterSummary

enum class AppThemeMode(val label: String) {
    LAVENDER_LIGHT("Lavender"),
    DARK_MINIMAL("Dark")
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    EN("en"),
    FR("fr"),
    ES("es"),
    DE("de")
}

@Immutable
data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.LAVENDER_LIGHT,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val blockScreenshots: Boolean = false,
    val appLockEnabled: Boolean = false,
    val allowWidgetsWhileLocked: Boolean = false,
    val adultAttestationAccepted: Boolean = false,
    val hideCalorieAndWeightTargets: Boolean = false,
    val dailyWaterGoalMl: Int = DailyWaterSummary.DEFAULT_GOAL_ML,
    val nutritionProfile: NutritionProfile = NutritionProfile()
)

interface AppSettingsStore {
    fun load(): AppSettings
    fun save(settings: AppSettings)
    fun clear()
}

class InMemoryAppSettingsStore(
    private var current: AppSettings = AppSettings()
) : AppSettingsStore {
    override fun load(): AppSettings = current
    override fun save(settings: AppSettings) {
        current = settings
    }
    override fun clear() {
        current = AppSettings()
    }
}

class SharedPrefsAppSettingsStore(context: Context) : AppSettingsStore {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun load(): AppSettings {
        val modeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.LAVENDER_LIGHT.name)
        val mode = AppThemeMode.entries.firstOrNull { it.name == modeName }
            ?: AppThemeMode.LAVENDER_LIGHT
        val languageName = prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.name)
        val language = AppLanguage.entries.firstOrNull { it.name == languageName }
            ?: AppLanguage.SYSTEM
        val unitName = prefs.getString(KEY_UNIT_SYSTEM, UnitSystem.METRIC.name)
        val unitSystem = UnitSystem.entries.firstOrNull { it.name == unitName }
            ?: UnitSystem.METRIC
        val goal = prefs.getInt(KEY_WATER_GOAL_ML, DailyWaterSummary.DEFAULT_GOAL_ML)
            .coerceIn(500, 10_000)

        val sex = BiologicalSex.entries.firstOrNull {
            it.name == prefs.getString(KEY_NUT_SEX, BiologicalSex.UNSPECIFIED.name)
        } ?: BiologicalSex.UNSPECIFIED
        val activity = ActivityLevel.entries.firstOrNull {
            it.name == prefs.getString(KEY_NUT_ACTIVITY, ActivityLevel.MODERATE.name)
        } ?: ActivityLevel.MODERATE
        val nutGoal = NutritionGoal.entries.firstOrNull {
            it.name == prefs.getString(KEY_NUT_GOAL, NutritionGoal.MAINTAIN.name)
        } ?: NutritionGoal.MAINTAIN
        val age = if (prefs.contains(KEY_NUT_AGE)) prefs.getInt(KEY_NUT_AGE, 0).takeIf { it > 0 } else null
        val height = if (prefs.contains(KEY_NUT_HEIGHT)) prefs.getFloat(KEY_NUT_HEIGHT, 0f).takeIf { it > 0f } else null
        val weight = if (prefs.contains(KEY_NUT_WEIGHT)) prefs.getFloat(KEY_NUT_WEIGHT, 0f).takeIf { it > 0f } else null

        val profile = NutritionProfile(
            sex = sex,
            ageYears = age,
            heightCm = height,
            weightKg = weight,
            activityLevel = activity,
            goal = nutGoal,
            useManualTargets = prefs.getBoolean(KEY_NUT_MANUAL, false),
            manualCaloriesKcal = prefs.getInt(KEY_NUT_MANUAL_CAL, NutritionProfile.DEFAULT_CALORIES_KCAL).coerceIn(800, 10_000),
            manualProteinG = prefs.getInt(KEY_NUT_MANUAL_P, NutritionProfile.DEFAULT_PROTEIN_G).coerceIn(0, 600),
            manualCarbsG = prefs.getInt(KEY_NUT_MANUAL_C, NutritionProfile.DEFAULT_CARBS_G).coerceIn(0, 1200),
            manualFatG = prefs.getInt(KEY_NUT_MANUAL_F, NutritionProfile.DEFAULT_FAT_G).coerceIn(0, 400),
            proteinPct = prefs.getInt(KEY_NUT_PCT_P, NutritionProfile.DEFAULT_PROTEIN_PCT).coerceIn(0, 100),
            carbsPct = prefs.getInt(KEY_NUT_PCT_C, NutritionProfile.DEFAULT_CARBS_PCT).coerceIn(0, 100),
            fatPct = prefs.getInt(KEY_NUT_PCT_F, NutritionProfile.DEFAULT_FAT_PCT).coerceIn(0, 100)
        )

        return AppSettings(
            themeMode = mode,
            language = language,
            unitSystem = unitSystem,
            blockScreenshots = prefs.getBoolean(KEY_BLOCK_SCREENSHOTS, false),
            appLockEnabled = prefs.getBoolean(KEY_APP_LOCK, false),
            allowWidgetsWhileLocked = prefs.getBoolean(KEY_ALLOW_WIDGETS_LOCKED, false),
            adultAttestationAccepted = prefs.getBoolean(KEY_ADULT_ATTESTATION, false),
            hideCalorieAndWeightTargets = prefs.getBoolean(KEY_HIDE_CALORIES, false),
            dailyWaterGoalMl = goal,
            nutritionProfile = profile
        )
    }

    override fun save(settings: AppSettings) {
        val p = settings.nutritionProfile
        val editor = prefs.edit()
            .putString(KEY_THEME_MODE, settings.themeMode.name)
            .putString(KEY_LANGUAGE, settings.language.name)
            .putString(KEY_UNIT_SYSTEM, settings.unitSystem.name)
            .putBoolean(KEY_BLOCK_SCREENSHOTS, settings.blockScreenshots)
            .putBoolean(KEY_APP_LOCK, settings.appLockEnabled)
            .putBoolean(KEY_ALLOW_WIDGETS_LOCKED, settings.allowWidgetsWhileLocked)
            .putBoolean(KEY_ADULT_ATTESTATION, settings.adultAttestationAccepted)
            .putBoolean(KEY_HIDE_CALORIES, settings.hideCalorieAndWeightTargets)
            .putInt(KEY_WATER_GOAL_ML, settings.dailyWaterGoalMl.coerceIn(500, 10_000))
            .putString(KEY_NUT_SEX, p.sex.name)
            .putString(KEY_NUT_ACTIVITY, p.activityLevel.name)
            .putString(KEY_NUT_GOAL, p.goal.name)
            .putBoolean(KEY_NUT_MANUAL, p.useManualTargets)
            .putInt(KEY_NUT_MANUAL_CAL, p.manualCaloriesKcal.coerceIn(800, 10_000))
            .putInt(KEY_NUT_MANUAL_P, p.manualProteinG.coerceIn(0, 600))
            .putInt(KEY_NUT_MANUAL_C, p.manualCarbsG.coerceIn(0, 1200))
            .putInt(KEY_NUT_MANUAL_F, p.manualFatG.coerceIn(0, 400))
            .putInt(KEY_NUT_PCT_P, p.proteinPct.coerceIn(0, 100))
            .putInt(KEY_NUT_PCT_C, p.carbsPct.coerceIn(0, 100))
            .putInt(KEY_NUT_PCT_F, p.fatPct.coerceIn(0, 100))

        if (p.ageYears != null) editor.putInt(KEY_NUT_AGE, p.ageYears) else editor.remove(KEY_NUT_AGE)
        if (p.heightCm != null) editor.putFloat(KEY_NUT_HEIGHT, p.heightCm) else editor.remove(KEY_NUT_HEIGHT)
        if (p.weightKg != null) editor.putFloat(KEY_NUT_WEIGHT, p.weightKg) else editor.remove(KEY_NUT_WEIGHT)
        editor.apply()
    }

    override fun clear() {
        prefs.edit().clear().commit()
        runCatching { appContext.deleteSharedPreferences(PREFS_NAME) }
    }

    companion object {
        private const val PREFS_NAME = "pulsevault_app_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_LANGUAGE = "app_language"
        private const val KEY_UNIT_SYSTEM = "unit_system"
        private const val KEY_BLOCK_SCREENSHOTS = "block_screenshots"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_ALLOW_WIDGETS_LOCKED = "allow_widgets_locked"
        private const val KEY_ADULT_ATTESTATION = "adult_attestation_accepted"
        private const val KEY_HIDE_CALORIES = "hide_calorie_weight_targets"
        private const val KEY_WATER_GOAL_ML = "daily_water_goal_ml"

        private const val KEY_NUT_SEX = "nut_sex"
        private const val KEY_NUT_AGE = "nut_age"
        private const val KEY_NUT_HEIGHT = "nut_height_cm"
        private const val KEY_NUT_WEIGHT = "nut_weight_kg"
        private const val KEY_NUT_ACTIVITY = "nut_activity"
        private const val KEY_NUT_GOAL = "nut_goal"
        private const val KEY_NUT_MANUAL = "nut_manual"
        private const val KEY_NUT_MANUAL_CAL = "nut_manual_cal"
        private const val KEY_NUT_MANUAL_P = "nut_manual_p"
        private const val KEY_NUT_MANUAL_C = "nut_manual_c"
        private const val KEY_NUT_MANUAL_F = "nut_manual_f"
        private const val KEY_NUT_PCT_P = "nut_pct_p"
        private const val KEY_NUT_PCT_C = "nut_pct_c"
        private const val KEY_NUT_PCT_F = "nut_pct_f"

        fun readLanguage(context: Context): AppLanguage {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val name = prefs.getString(KEY_LANGUAGE, AppLanguage.SYSTEM.name)
            return AppLanguage.entries.firstOrNull { it.name == name } ?: AppLanguage.SYSTEM
        }
    }
}
