package com.pulsevault.app.model

import androidx.compose.runtime.Immutable

enum class BiometricMetric(
    val displayName: String,
    val unit: String
) {
    HEART_RATE(displayName = "Heart Rate", unit = "bpm"),
    RESTING_HEART_RATE(displayName = "Resting HR", unit = "bpm"),
    SLEEP(displayName = "Sleep", unit = "h m"),
    STEPS(displayName = "Steps", unit = "steps"),
    EXERCISE(displayName = "Exercise", unit = "min"),
    SPO2(displayName = "Blood Oxygen (SpO₂)", unit = "%"),
    BLOOD_PRESSURE(displayName = "Blood Pressure", unit = "mmHg")
}

@Immutable
data class PermissionStatus(
    val metric: BiometricMetric,
    val permissionId: String,
    val isGranted: Boolean
)
