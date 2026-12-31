package com.pulsevault.app.domain.ai

/**
 * Strictly anonymized daily biometric summary containing ONLY allow-listed numeric
 * metrics and baseline status.
 *
 * Excluded by design: names, emails, device IDs, dates, epoch timestamps, GPS coordinates,
 * exercise titles, notes, and Health Connect metadata.
 */
data class AnonymizedBiometricPayload(
    val recoveryScore: Int? = null,
    val sleepScore: Int? = null,
    val strainScore: Double? = null,
    val derivedRestingHrBpm: Double? = null,
    val reportedRestingHrBpm: Double? = null,
    val baselineRestingHrBpm: Double? = null,
    val sleepDurationMinutes: Long? = null,
    val sleepDeepMinutes: Long? = null,
    val sleepRemMinutes: Long? = null,
    val stepsCount: Long? = null,
    val exerciseMinutes: Long? = null,
    val spo2Percentage: Double? = null,
    val baselineStatus: String = "CALIBRATING",
    val daysAvailable: Int = 0,
    val scoreDriversSummary: List<String> = emptyList()
)
