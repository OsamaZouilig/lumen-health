package com.pulsevault.app.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.pulsevault.app.R
import com.pulsevault.app.data.settings.AppLanguage
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.model.BiometricMetric
import java.util.Locale

/**
 * Zero-dependency locale resolution + Compose [Resources] provider.
 * Keeps `LocalContext.current` as the genuine Activity so BiometricPrompt, SAF launchers,
 * and startActivity intents never break while allowing instant in-app EN/FR switching.
 */
object LocaleHelper {

    fun resolveEffectiveLanguageTag(
        language: AppLanguage,
        systemLocale: Locale = Locale.getDefault()
    ): String = when (language) {
        AppLanguage.FR -> "fr"
        AppLanguage.ES -> "es"
        AppLanguage.DE -> "de"
        AppLanguage.EN -> "en"
        AppLanguage.SYSTEM -> when (systemLocale.language.lowercase(Locale.ROOT)) {
            "fr" -> "fr"
            "es" -> "es"
            "de" -> "de"
            else -> "en"
        }
    }

    fun resolveLocale(
        language: AppLanguage,
        systemLocale: Locale = Locale.getDefault()
    ): Locale = when (language) {
        AppLanguage.FR -> Locale.FRENCH
        AppLanguage.ES -> Locale.forLanguageTag("es")
        AppLanguage.DE -> Locale.GERMAN
        AppLanguage.EN -> Locale.ENGLISH
        AppLanguage.SYSTEM -> systemLocale
    }

    fun wrapContext(base: Context, language: AppLanguage): Context {
        if (language == AppLanguage.SYSTEM) return base
        val targetLocale = Locale.forLanguageTag(language.tag)
        val config = Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        config.setLocales(LocaleList(targetLocale))
        return base.createConfigurationContext(config)
    }

    fun localizedResources(context: Context, language: AppLanguage): Resources {
        return if (language == AppLanguage.SYSTEM) {
            context.resources
        } else {
            wrapContext(context, language).resources
        }
    }
}

val LocalLocalizedResources = compositionLocalOf<Resources> {
    error("LocalLocalizedResources not provided")
}

@Composable
fun lString(@StringRes id: Int): String = LocalLocalizedResources.current.getString(id)

@Composable
fun lString(@StringRes id: Int, vararg formatArgs: Any): String =
    LocalLocalizedResources.current.getString(id, *formatArgs)

@Composable
fun BiometricMetric.localizedName(): String = when (this) {
    BiometricMetric.HEART_RATE -> lString(R.string.metric_heart_rate)
    BiometricMetric.RESTING_HEART_RATE -> lString(R.string.metric_resting_hr)
    BiometricMetric.SLEEP -> lString(R.string.metric_sleep)
    BiometricMetric.STEPS -> lString(R.string.metric_steps)
    BiometricMetric.EXERCISE -> lString(R.string.metric_exercise)
    BiometricMetric.SPO2 -> lString(R.string.metric_spo2)
    BiometricMetric.BLOOD_PRESSURE -> lString(R.string.metric_blood_pressure)
}

fun RestingHrSource.localizedTag(resources: Resources): String = when (this) {
    RestingHrSource.REPORTED -> resources.getString(R.string.rhr_source_reported)
    RestingHrSource.DERIVED_SLEEP_P10 -> resources.getString(R.string.rhr_source_derived_sleep)
    RestingHrSource.DERIVED_DAY_P10 -> resources.getString(R.string.rhr_source_derived_day)
}

@Composable
fun RestingHrSource.localizedTag(): String = localizedTag(LocalLocalizedResources.current)
