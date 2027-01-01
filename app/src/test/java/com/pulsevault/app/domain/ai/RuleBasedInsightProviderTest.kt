package com.pulsevault.app.domain.ai

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleBasedInsightProviderTest {

    private val samplePayload = AnonymizedBiometricPayload(
        recoveryScore = 74,
        sleepScore = 82,
        strainScore = 8.4,
        derivedRestingHrBpm = 56.2,
        baselineRestingHrBpm = 58.0,
        sleepDurationMinutes = 450L,
        sleepDeepMinutes = 80L,
        sleepRemMinutes = 95L,
        stepsCount = 6500L,
        exerciseMinutes = 30L,
        spo2Percentage = 97.5,
        baselineStatus = "READY",
        daysAvailable = 7
    )

    @Test
    fun generateInsight_returnsEnglishAndFrenchOutputs() = runTest {
        val provider = RuleBasedInsightProvider()

        val en = provider.generateInsight(samplePayload, languageTag = "en")
        assertTrue(en.isSuccess)
        assertTrue(en.getOrThrow().contains("Recovery 74/100"))
        assertTrue(en.getOrThrow().contains("Daily Load 8.4/100"))

        val fr = provider.generateInsight(samplePayload, languageTag = "fr")
        assertTrue(fr.isSuccess)
        assertTrue(fr.getOrThrow().contains("Récupération 74/100"))
        assertTrue(fr.getOrThrow().contains("Charge quotidienne 8.4/100"))
        assertTrue(fr.getOrThrow().contains("Sommeil 82/100"))

        val es = provider.generateInsight(samplePayload, languageTag = "es")
        assertTrue(es.isSuccess)
        assertTrue(es.getOrThrow().contains("Recuperación 74/100"))
        assertTrue(es.getOrThrow().contains("Carga diaria 8.4/100"))

        val de = provider.generateInsight(samplePayload, languageTag = "de")
        assertTrue(de.isSuccess)
        assertTrue(de.getOrThrow().contains("Erholung 74/100"))
        assertTrue(de.getOrThrow().contains("Tagesbelastung 8.4/100"))
    }

    @Test
    fun sendFollowUp_refusesHonestlyOfflineInEnAndFr() = runTest {
        val provider = RuleBasedInsightProvider()

        val en = provider.sendFollowUp(samplePayload, emptyList(), "Can I run?", languageTag = "en")
        assertTrue(en.isFailure)
        assertTrue(en.exceptionOrNull() is UnsupportedOperationException)
        assertTrue(en.exceptionOrNull()?.message.orEmpty().contains("BYOK"))

        val fr = provider.sendFollowUp(samplePayload, emptyList(), "Puis-je courir ?", languageTag = "fr")
        assertTrue(fr.isFailure)
        assertTrue(fr.exceptionOrNull() is UnsupportedOperationException)
        assertTrue(fr.exceptionOrNull()?.message.orEmpty().contains("BYOK"))
    }
}
