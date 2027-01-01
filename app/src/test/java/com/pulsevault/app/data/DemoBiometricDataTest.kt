package com.pulsevault.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.time.LocalDate

class DemoBiometricDataTest {

    private val today = LocalDate.of(2026, 12, 30)

    @Test
    fun build_localizesMealsAndExerciseAcrossAllSupportedLanguages() {
        val en = DemoBiometricData.build(today, waterGoalMl = 2000, includeSpo2AndBp = true, languageTag = "en")
        val fr = DemoBiometricData.build(today, waterGoalMl = 2000, includeSpo2AndBp = true, languageTag = "fr")
        val es = DemoBiometricData.build(today, waterGoalMl = 2000, includeSpo2AndBp = true, languageTag = "es")
        val de = DemoBiometricData.build(today, waterGoalMl = 2000, includeSpo2AndBp = true, languageTag = "de")

        val enBreakfast = en.foodByDate.getValue(today).entries.first()
        val frBreakfast = fr.foodByDate.getValue(today).entries.first()
        val esBreakfast = es.foodByDate.getValue(today).entries.first()
        val deBreakfast = de.foodByDate.getValue(today).entries.first()

        assertEquals("Oatmeal & berries", enBreakfast.name)
        assertEquals("Flocons d'avoine et baies", frBreakfast.name)
        assertEquals("Avena y frutos rojos", esBreakfast.name)
        assertEquals("Haferflocken & Beeren", deBreakfast.name)

        assertEquals("1 bol", frBreakfast.servingLabel)
        assertEquals("1 Schüssel", deBreakfast.servingLabel)
        assertNotEquals(en.todayTelemetry.latestExerciseLabel, fr.todayTelemetry.latestExerciseLabel)
        assertNotEquals(en.todayTelemetry.latestExerciseLabel, es.todayTelemetry.latestExerciseLabel)
        assertNotEquals(en.todayTelemetry.latestExerciseLabel, de.todayTelemetry.latestExerciseLabel)
    }

    @Test
    fun build_handlesRegionSuffixAndUnknownLocaleFallback() {
        val frCa = DemoBiometricData.build(today, waterGoalMl = 2000, includeSpo2AndBp = false, languageTag = "fr-CA")
        val unknown = DemoBiometricData.build(today, waterGoalMl = 2000, includeSpo2AndBp = false, languageTag = "ja-JP")

        assertEquals("Flocons d'avoine et baies", frCa.foodByDate.getValue(today).entries.first().name)
        assertEquals("Oatmeal & berries", unknown.foodByDate.getValue(today).entries.first().name)
    }
}
