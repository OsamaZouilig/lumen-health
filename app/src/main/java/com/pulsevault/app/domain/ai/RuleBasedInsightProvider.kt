package com.pulsevault.app.domain.ai

import java.util.Locale

/**
 * Default offline insight generator. Makes zero network calls and produces deterministic
 * engineering summaries strictly from Phase 2 score deltas and anonymized numeric fields.
 * Supports EN, FR, ES, and DE.
 */
class RuleBasedInsightProvider : HealthInsightProvider {
    override val id: String = "rule_based"
    override val displayName: String = "Offline Rule-Based"
    override val isLocal: Boolean = true

    override suspend fun generateInsight(
        context: AnonymizedBiometricPayload,
        languageTag: String
    ): Result<String> {
        val lang = languageTag.take(2).lowercase(Locale.ROOT)
        val text = when (lang) {
            "fr" -> buildFrenchInsight(context)
            "es" -> buildSpanishInsight(context)
            "de" -> buildGermanInsight(context)
            else -> buildEnglishInsight(context)
        }
        return Result.success(text)
    }

    override suspend fun sendFollowUp(
        context: AnonymizedBiometricPayload,
        history: List<InsightChatMessage>,
        userMessage: String,
        languageTag: String
    ): Result<String> {
        val message = when (languageTag.take(2).lowercase(Locale.ROOT)) {
            "fr" -> "Le mode Règles locales n'effectue aucun appel réseau. Activez BYOK / Ollama local dans les paramètres de confidentialité pour poser des questions de suivi."
            "es" -> "El modo de reglas locales no realiza llamadas de red. Activa BYOK / Ollama local en los ajustes de privacidad para enviar preguntas de seguimiento."
            "de" -> "Der lokale Regelmodus führt keine Netzwerkaufrufe aus. Aktiviere BYOK / Lokales Ollama in den Datenschutzeinstellungen für Rückfragen."
            else -> "Offline Rule-Based mode makes zero network calls. Switch to BYOK / Local Ollama in Privacy settings to send free-text follow-up questions."
        }
        return Result.failure(UnsupportedOperationException(message))
    }

    private fun buildEnglishInsight(context: AnonymizedBiometricPayload): String {
        val lines = mutableListOf<String>()
        val effectiveRhr = context.reportedRestingHrBpm ?: context.derivedRestingHrBpm
        val rhrTag = if (context.reportedRestingHrBpm != null) "reported" else "derived P10"

        if (context.baselineStatus != "READY") {
            lines += "Baseline calibrating (${context.daysAvailable}/3 prior days stored). " +
                "Recovery percentage will activate once 3 days of history exist."
        } else {
            context.recoveryScore?.let { recovery ->
                val band = when {
                    recovery >= 70 -> "High readiness"
                    recovery >= 45 -> "Moderate readiness"
                    else -> "Low readiness — favor lighter output"
                }
                val rhrDetail = if (effectiveRhr != null && context.baselineRestingHrBpm != null) {
                    val delta = effectiveRhr - context.baselineRestingHrBpm
                    val sign = if (delta >= 0.0) "+" else ""
                    String.format(Locale.US, " RHR %.1f bpm (%s, %s%.1f vs %.1f base).", effectiveRhr, rhrTag, sign, delta, context.baselineRestingHrBpm)
                } else ""
                lines += "Recovery $recovery/100 ($band).$rhrDetail"
            }
        }

        if (context.sleepDurationMinutes != null) {
            val h = context.sleepDurationMinutes / 60L
            val m = context.sleepDurationMinutes % 60L
            val stageText = if (context.sleepDeepMinutes != null && context.sleepRemMinutes != null) {
                " Deep ${context.sleepDeepMinutes}m, REM ${context.sleepRemMinutes}m."
            } else " Stage breakdown unavailable (duration-only scoring)."
            val scoreText = context.sleepScore?.let { "Sleep $it/100 · " } ?: ""
            lines += "${scoreText}${h}h ${m}m total.$stageText"
        } else {
            lines += "No sleep duration recorded for this snapshot."
        }

        context.spo2Percentage?.let { lines += String.format(Locale.US, "SpO₂ reading: %.1f%%.", it) }
        context.strainScore?.let { strain ->
            val stepsText = context.stepsCount?.let { "$it steps" } ?: "steps n/a"
            val exText = context.exerciseMinutes?.let { "${it}m exercise" } ?: "exercise n/a"
            lines += String.format(Locale.US, "Daily Load %.1f/100 (%s, %s).", strain, stepsText, exText)
        }
        return lines.joinToString("\n")
    }

    private fun buildFrenchInsight(context: AnonymizedBiometricPayload): String {
        val lines = mutableListOf<String>()
        val effectiveRhr = context.reportedRestingHrBpm ?: context.derivedRestingHrBpm
        val rhrTag = if (context.reportedRestingHrBpm != null) "déclarée" else "dérivée P10"

        if (context.baselineStatus != "READY") {
            lines += "Base en cours de calibrage (${context.daysAvailable}/3 jours précédents enregistrés). " +
                "Le score de récupération s'activera dès 3 jours d'historique."
        } else {
            context.recoveryScore?.let { recovery ->
                val band = when {
                    recovery >= 70 -> "Bonne disponibilité"
                    recovery >= 45 -> "Disponibilité modérée"
                    else -> "Disponibilité faible — privilégiez un effort léger"
                }
                val rhrDetail = if (effectiveRhr != null && context.baselineRestingHrBpm != null) {
                    val delta = effectiveRhr - context.baselineRestingHrBpm
                    val sign = if (delta >= 0.0) "+" else ""
                    String.format(Locale.US, " FC repos %.1f bpm (%s, %s%.1f vs base %.1f).", effectiveRhr, rhrTag, sign, delta, context.baselineRestingHrBpm)
                } else ""
                lines += "Récupération $recovery/100 ($band).$rhrDetail"
            }
        }

        if (context.sleepDurationMinutes != null) {
            val h = context.sleepDurationMinutes / 60L
            val m = context.sleepDurationMinutes % 60L
            val stageText = if (context.sleepDeepMinutes != null && context.sleepRemMinutes != null) {
                " Profond ${context.sleepDeepMinutes} min, REM ${context.sleepRemMinutes} min."
            } else " Détail des phases indisponible (score basé sur la durée)."
            val scoreText = context.sleepScore?.let { "Sommeil $it/100 · " } ?: ""
            lines += "${scoreText}${h}h ${m}m au total.$stageText"
        } else {
            lines += "Aucune durée de sommeil enregistrée pour cette journée."
        }

        context.spo2Percentage?.let { lines += String.format(Locale.US, "Mesure SpO₂ : %.1f %%.", it) }
        context.strainScore?.let { strain ->
            val stepsText = context.stepsCount?.let { "$it pas" } ?: "pas n/d"
            val exText = context.exerciseMinutes?.let { "${it} min d'exercice" } ?: "exercice n/d"
            lines += String.format(Locale.US, "Charge quotidienne %.1f/100 (%s, %s).", strain, stepsText, exText)
        }
        return lines.joinToString("\n")
    }

    private fun buildSpanishInsight(context: AnonymizedBiometricPayload): String {
        val lines = mutableListOf<String>()
        val effectiveRhr = context.reportedRestingHrBpm ?: context.derivedRestingHrBpm
        val rhrTag = if (context.reportedRestingHrBpm != null) "registrada" else "derivada P10"

        if (context.baselineStatus != "READY") {
            lines += "Línea base calibrándose (${context.daysAvailable}/3 días previos guardados). " +
                "La recuperación se activará al alcanzar 3 días de historial."
        } else {
            context.recoveryScore?.let { recovery ->
                val band = when {
                    recovery >= 70 -> "Alta preparación"
                    recovery >= 45 -> "Preparación moderada"
                    else -> "Preparación baja — prioriza actividad ligera"
                }
                val rhrDetail = if (effectiveRhr != null && context.baselineRestingHrBpm != null) {
                    val delta = effectiveRhr - context.baselineRestingHrBpm
                    val sign = if (delta >= 0.0) "+" else ""
                    String.format(Locale.US, " FC reposo %.1f bpm (%s, %s%.1f vs base %.1f).", effectiveRhr, rhrTag, sign, delta, context.baselineRestingHrBpm)
                } else ""
                lines += "Recuperación $recovery/100 ($band).$rhrDetail"
            }
        }

        if (context.sleepDurationMinutes != null) {
            val h = context.sleepDurationMinutes / 60L
            val m = context.sleepDurationMinutes % 60L
            val stageText = if (context.sleepDeepMinutes != null && context.sleepRemMinutes != null) {
                " Profundo ${context.sleepDeepMinutes} min, REM ${context.sleepRemMinutes} min."
            } else " Sin desglose de fases (puntuación solo por duración)."
            val scoreText = context.sleepScore?.let { "Sueño $it/100 · " } ?: ""
            lines += "${scoreText}${h}h ${m}m en total.$stageText"
        } else {
            lines += "Sin duración de sueño registrada en este día."
        }

        context.spo2Percentage?.let { lines += String.format(Locale.US, "Lectura SpO₂: %.1f%%.", it) }
        context.strainScore?.let { strain ->
            val stepsText = context.stepsCount?.let { "$it pasos" } ?: "pasos n/d"
            val exText = context.exerciseMinutes?.let { "${it} min ejercicio" } ?: "ejercicio n/d"
            lines += String.format(Locale.US, "Carga diaria %.1f/100 (%s, %s).", strain, stepsText, exText)
        }
        return lines.joinToString("\n")
    }

    private fun buildGermanInsight(context: AnonymizedBiometricPayload): String {
        val lines = mutableListOf<String>()
        val effectiveRhr = context.reportedRestingHrBpm ?: context.derivedRestingHrBpm
        val rhrTag = if (context.reportedRestingHrBpm != null) "gemeldet" else "abgeleitet P10"

        if (context.baselineStatus != "READY") {
            lines += "Basiswert wird kalibriert (${context.daysAvailable}/3 Vortage gespeichert). " +
                "Die Erholung wird ab 3 Tagen Verlauf aktiviert."
        } else {
            context.recoveryScore?.let { recovery ->
                val band = when {
                    recovery >= 70 -> "Hohe Bereitschaft"
                    recovery >= 45 -> "Mittlere Bereitschaft"
                    else -> "Niedrige Bereitschaft — leichte Belastung bevorzugen"
                }
                val rhrDetail = if (effectiveRhr != null && context.baselineRestingHrBpm != null) {
                    val delta = effectiveRhr - context.baselineRestingHrBpm
                    val sign = if (delta >= 0.0) "+" else ""
                    String.format(Locale.US, " Ruhepuls %.1f bpm (%s, %s%.1f vs. Basis %.1f).", effectiveRhr, rhrTag, sign, delta, context.baselineRestingHrBpm)
                } else ""
                lines += "Erholung $recovery/100 ($band).$rhrDetail"
            }
        }

        if (context.sleepDurationMinutes != null) {
            val h = context.sleepDurationMinutes / 60L
            val m = context.sleepDurationMinutes % 60L
            val stageText = if (context.sleepDeepMinutes != null && context.sleepRemMinutes != null) {
                " Tief ${context.sleepDeepMinutes} Min., REM ${context.sleepRemMinutes} Min."
            } else " Keine Schlafphasen verfügbar (reine Dauerwertung)."
            val scoreText = context.sleepScore?.let { "Schlaf $it/100 · " } ?: ""
            lines += "${scoreText}${h}h ${m}m gesamt.$stageText"
        } else {
            lines += "Keine Schlafdauer für diesen Tag erfasst."
        }

        context.spo2Percentage?.let { lines += String.format(Locale.US, "SpO₂-Wert: %.1f %%.", it) }
        context.strainScore?.let { strain ->
            val stepsText = context.stepsCount?.let { "$it Schritte" } ?: "Schritte n. v."
            val exText = context.exerciseMinutes?.let { "${it} Min. Training" } ?: "Training n. v."
            lines += String.format(Locale.US, "Tagesbelastung %.1f/100 (%s, %s).", strain, stepsText, exText)
        }
        return lines.joinToString("\n")
    }
}
