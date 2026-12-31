package com.pulsevault.app.data

import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.model.DailyBiometricSnapshot
import java.time.LocalDate

enum class HealthSdkStatus {
    AVAILABLE,
    UNAVAILABLE,
    UPDATE_REQUIRED
}

/**
 * Hardware-abstraction boundary for biometric data buses.
 * Future local SQLCipher cache or Wear OS sensor bridges can implement this interface
 * without changing ViewModel or UI code.
 */
interface HealthDataSource {
    fun checkSdkStatus(): HealthSdkStatus
    fun requiredPermissions(): Set<String>
    fun metricPermissionMap(): Map<BiometricMetric, String>
    suspend fun getGrantedPermissions(): Result<Set<String>>
    suspend fun readDailySnapshot(date: LocalDate): Result<DailyBiometricSnapshot>
}
