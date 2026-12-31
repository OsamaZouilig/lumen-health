package com.pulsevault.app.viewmodel

import androidx.compose.runtime.Immutable
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.DailyTrendPoint
import java.time.Instant

enum class ConnectionState(val label: String) {
    CONNECTED("CONNECTED"),
    PARTIAL_ACCESS("PARTIAL ACCESS"),
    DISCONNECTED("DISCONNECTED"),
    UPDATE_REQUIRED("UPDATE REQUIRED")
}

@Immutable
sealed interface DashboardUiState {
    data object CheckingSdk : DashboardUiState

    data object SdkUnavailable : DashboardUiState

    data object UpdateRequired : DashboardUiState

    @Immutable
    data class PermissionsRequired(
        val requiredPermissions: Set<String>,
        val grantedPermissions: Set<String> = emptySet(),
        val settingsFallbackRequired: Boolean = false,
        val cachedTelemetry: DailyTelemetryRecord? = null,
        val trendHistory: List<DailyTrendPoint> = emptyList()
    ) : DashboardUiState

    @Immutable
    data class Loading(
        val grantedPermissions: Set<String> = emptySet(),
        val lastSyncTimestamp: Instant? = null,
        val cachedTelemetry: DailyTelemetryRecord? = null,
        val trendHistory: List<DailyTrendPoint> = emptyList()
    ) : DashboardUiState

    @Immutable
    data class Ready(
        val telemetry: DailyTelemetryRecord?,
        val trendHistory: List<DailyTrendPoint> = emptyList(),
        val grantedPermissions: Set<String>,
        val lastSyncTimestamp: Instant?,
        val settingsFallbackRequired: Boolean = false,
        val isFromCache: Boolean = false
    ) : DashboardUiState

    @Immutable
    data class Error(
        val message: String,
        val grantedPermissions: Set<String> = emptySet(),
        val lastSyncTimestamp: Instant? = null,
        val cachedTelemetry: DailyTelemetryRecord? = null,
        val trendHistory: List<DailyTrendPoint> = emptyList()
    ) : DashboardUiState
}

fun DashboardUiState.grantedPermissionsSet(): Set<String> = when (this) {
    is DashboardUiState.CheckingSdk,
    is DashboardUiState.SdkUnavailable,
    is DashboardUiState.UpdateRequired -> emptySet()
    is DashboardUiState.PermissionsRequired -> grantedPermissions
    is DashboardUiState.Loading -> grantedPermissions
    is DashboardUiState.Ready -> grantedPermissions
    is DashboardUiState.Error -> grantedPermissions
}

fun DashboardUiState.lastSyncInstant(): Instant? = when (this) {
    is DashboardUiState.Loading -> lastSyncTimestamp
    is DashboardUiState.Ready -> lastSyncTimestamp
    is DashboardUiState.Error -> lastSyncTimestamp
    is DashboardUiState.PermissionsRequired -> cachedTelemetry?.lastSyncedInstant
    else -> null
}

fun DashboardUiState.activeTelemetry(): DailyTelemetryRecord? = when (this) {
    is DashboardUiState.Ready -> telemetry
    is DashboardUiState.Loading -> cachedTelemetry
    is DashboardUiState.Error -> cachedTelemetry
    is DashboardUiState.PermissionsRequired -> cachedTelemetry
    else -> null
}

fun DashboardUiState.activeTrendHistory(): List<DailyTrendPoint> = when (this) {
    is DashboardUiState.Ready -> trendHistory
    is DashboardUiState.Loading -> trendHistory
    is DashboardUiState.Error -> trendHistory
    is DashboardUiState.PermissionsRequired -> trendHistory
    else -> emptyList()
}

fun DashboardUiState.connectionState(requiredPermissions: Set<String>): ConnectionState {
    val granted = grantedPermissionsSet()
    return when (this) {
        is DashboardUiState.UpdateRequired -> ConnectionState.UPDATE_REQUIRED
        is DashboardUiState.SdkUnavailable,
        is DashboardUiState.CheckingSdk -> ConnectionState.DISCONNECTED
        is DashboardUiState.PermissionsRequired -> {
            if (granted.isEmpty()) ConnectionState.DISCONNECTED else ConnectionState.PARTIAL_ACCESS
        }
        is DashboardUiState.Loading,
        is DashboardUiState.Ready,
        is DashboardUiState.Error -> {
            when {
                granted.isEmpty() -> ConnectionState.DISCONNECTED
                requiredPermissions.isNotEmpty() && granted.containsAll(requiredPermissions) ->
                    ConnectionState.CONNECTED
                else -> ConnectionState.PARTIAL_ACCESS
            }
        }
    }
}
