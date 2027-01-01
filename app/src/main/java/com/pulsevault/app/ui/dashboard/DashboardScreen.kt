package com.pulsevault.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.pulsevault.app.ui.theme.TabularNumberStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.DailyScoreResult
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.domain.scoring.ScoreComponentDelta
import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.PermissionStatus
import com.pulsevault.app.ui.theme.HairlineBorder
import com.pulsevault.app.ui.theme.StatusAmber
import com.pulsevault.app.ui.theme.StatusGreen
import com.pulsevault.app.ui.theme.StatusRed
import com.pulsevault.app.ui.theme.TealAccent
import com.pulsevault.app.ui.theme.TextMuted
import com.pulsevault.app.ui.theme.TextPrimary
import com.pulsevault.app.ui.theme.TextSecondary
import com.pulsevault.app.viewmodel.AiUiState
import com.pulsevault.app.viewmodel.ConnectionState
import com.pulsevault.app.viewmodel.DashboardUiState
import com.pulsevault.app.viewmodel.activeTelemetry
import com.pulsevault.app.viewmodel.activeTrendHistory
import com.pulsevault.app.viewmodel.connectionState
import com.pulsevault.app.viewmodel.lastSyncInstant
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SYNC_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
private val READING_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    aiUiState: AiUiState,
    requiredPermissions: Set<String>,
    permissionStatuses: List<PermissionStatus>,
    onSyncNow: () -> Unit,
    onGenerateInsight: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateProvider: () -> Unit,
    modifier: Modifier = Modifier
) {
    val connectionState = uiState.connectionState(requiredPermissions)
    val lastSync = uiState.lastSyncInstant()
    val isBusy = uiState is DashboardUiState.CheckingSdk || uiState is DashboardUiState.Loading
    val grantedByMetric = remember(permissionStatuses) {
        permissionStatuses.associate { it.metric to it.isGranted }
    }
    val telemetry = uiState.activeTelemetry()
    val trendHistory = uiState.activeTrendHistory()
    val isFromCache = (uiState as? DashboardUiState.Ready)?.isFromCache == true

    val hasMissingPermissions = when (uiState) {
        is DashboardUiState.PermissionsRequired -> true
        is DashboardUiState.Ready -> !uiState.grantedPermissions.containsAll(requiredPermissions)
        is DashboardUiState.Error -> uiState.grantedPermissions.size < requiredPermissions.size
        else -> false
    }

    val useSettingsFallback = when (uiState) {
        is DashboardUiState.PermissionsRequired -> uiState.settingsFallbackRequired
        is DashboardUiState.Ready -> uiState.settingsFallbackRequired
        else -> false
    }

    var showScoreDrivers by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StatusHeaderBar(
                connectionState = connectionState,
                lastSync = lastSync,
                snapshotDate = telemetry?.date ?: LocalDate.now(),
                isFromCache = isFromCache
            )
        }

        item {
            ActionControls(
                uiState = uiState,
                isBusy = isBusy,
                hasMissingPermissions = hasMissingPermissions,
                useSettingsFallback = useSettingsFallback,
                onSyncNow = onSyncNow,
                onRequestPermissions = onRequestPermissions,
                onOpenSettings = onOpenSettings,
                onUpdateProvider = onUpdateProvider
            )
        }

        if (uiState is DashboardUiState.SdkUnavailable) {
            item {
                DiagnosticBanner(
                    title = "HEALTH CONNECT UNAVAILABLE",
                    body = "This device does not support Health Connect. Android 14+ includes it natively; Android 9–13 requires the Health Connect app.",
                    accent = StatusRed
                )
            }
        } else if (uiState is DashboardUiState.UpdateRequired) {
            item {
                DiagnosticBanner(
                    title = "PROVIDER UPDATE REQUIRED",
                    body = "Update the Health Connect provider to continue reading local biometric records.",
                    accent = StatusAmber
                )
            }
        } else if (uiState is DashboardUiState.Error) {
            item {
                DiagnosticBanner(
                    title = "SYNC ERROR",
                    body = uiState.message,
                    accent = StatusRed
                )
            }
        } else if (uiState is DashboardUiState.PermissionsRequired && useSettingsFallback) {
            item {
                DiagnosticBanner(
                    title = "SYSTEM SETTINGS REQUIRED",
                    body = "The permission dialog was dismissed twice. Android requires granting access manually inside Health Connect settings.",
                    accent = StatusAmber
                )
            }
        }

        if (isBusy && telemetry == null) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HairlineBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = TealAccent
                        )
                        Text(
                            text = "Reading encrypted local vault and checking Health Connect…",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item {
            ScoreSummarySection(
                score = telemetry?.score,
                showDrivers = showScoreDrivers,
                onToggleDrivers = { showScoreDrivers = !showScoreDrivers }
            )
        }

        item {
            InsightsCard(
                aiUiState = aiUiState,
                hasTelemetry = telemetry != null,
                onGenerateInsight = onGenerateInsight
            )
        }

        item {
            SectionHeader(text = "DAILY TELEMETRY · READ-ONLY")
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "HEART RATE",
                    display = buildHeartRateDisplay(
                        isGranted = grantedByMetric[BiometricMetric.HEART_RATE] == true,
                        telemetry = telemetry
                    )
                )
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "RESTING HR",
                    display = buildRestingHrDisplay(
                        isGranted = grantedByMetric[BiometricMetric.RESTING_HEART_RATE] == true ||
                            grantedByMetric[BiometricMetric.HEART_RATE] == true,
                        telemetry = telemetry
                    )
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    title = "STEPS",
                    display = buildStepsDisplay(
                        isGranted = grantedByMetric[BiometricMetric.STEPS] == true,
                        telemetry = telemetry
                    )
                )
                if (com.pulsevault.app.BuildConfig.INCLUDE_SPO2_AND_BP) {
                    MetricCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        title = "SPO₂",
                        display = buildSpo2Display(
                            isGranted = grantedByMetric[BiometricMetric.SPO2] == true,
                            telemetry = telemetry
                        )
                    )
                }
            }
        }

        item {
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                title = "SLEEP",
                display = buildSleepDisplay(
                    isGranted = grantedByMetric[BiometricMetric.SLEEP] == true,
                    telemetry = telemetry
                )
            )
        }

        item {
            MetricCard(
                modifier = Modifier.fillMaxWidth(),
                title = "EXERCISE",
                display = buildExerciseDisplay(
                    isGranted = grantedByMetric[BiometricMetric.EXERCISE] == true,
                    telemetry = telemetry
                )
            )
        }

        if (com.pulsevault.app.BuildConfig.INCLUDE_SPO2_AND_BP) {
            item {
                MetricCard(
                    modifier = Modifier.fillMaxWidth(),
                    title = "BLOOD PRESSURE",
                    display = buildBloodPressureDisplay(
                        isGranted = grantedByMetric[BiometricMetric.BLOOD_PRESSURE] == true,
                        telemetry = telemetry
                    )
                )
            }
        }

        item {
            TrendChartSection(
                trendHistory = trendHistory,
                baselineRestingHrBpm = telemetry?.score?.baseline?.restingHr?.mean
            )
        }
    }
}

@Composable
private fun InsightsCard(
    aiUiState: AiUiState,
    hasTelemetry: Boolean,
    onGenerateInsight: () -> Unit
) {
    val badgeColor = when (aiUiState.activeBadge.label) {
        "LOCAL RULE" -> StatusGreen
        "LOCAL OLLAMA" -> TealAccent
        else -> StatusAmber
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "INSIGHTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = aiUiState.activeBadge.label,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            when {
                aiUiState.insightError != null -> Text(
                    text = aiUiState.insightError,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = StatusRed
                )
                aiUiState.insightText != null -> Text(
                    text = aiUiState.insightText,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    lineHeight = 18.sp
                )
                else -> Text(
                    text = "On-demand summary from anonymized daily metrics only. Never sent automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }

            OutlinedButton(
                onClick = onGenerateInsight,
                enabled = hasTelemetry && !aiUiState.isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (hasTelemetry) TealAccent.copy(alpha = 0.6f) else HairlineBorder)
            ) {
                if (aiUiState.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = TealAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "GENERATING...",
                        style = MaterialTheme.typography.labelSmall,
                        color = TealAccent
                    )
                } else {
                    Text(
                        text = "Generate insight",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (hasTelemetry) TextPrimary else TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreSummarySection(
    score: DailyScoreResult?,
    showDrivers: Boolean,
    onToggleDrivers: () -> Unit
) {
    val isCalibrating = score?.baseline?.status == BaselineStatus.CALIBRATING
    val days = score?.baseline?.daysAvailable ?: 0
    val minDays = score?.baseline?.minDaysRequired ?: 3

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SCORES · 14D BASELINE",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            if (score != null) {
                Text(
                    text = if (showDrivers) "HIDE DRIVERS ▲" else "SCORE DRIVERS ▼",
                    style = MaterialTheme.typography.labelSmall,
                    color = TealAccent,
                    modifier = Modifier.clickable(onClick = onToggleDrivers)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScoreCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                title = "RECOVERY",
                value = when {
                    score?.recoveryScore != null -> "${score.recoveryScore}"
                    else -> "—"
                },
                unit = if (score?.recoveryScore != null) "%" else null,
                subtitle = when {
                    score == null -> "Sync to score"
                    isCalibrating -> "Calibrating ($days/$minDays)"
                    score.recoveryScore == null -> "Needs data"
                    else -> "${score.baseline.daysAvailable}d baseline"
                },
                accent = when {
                    isCalibrating -> StatusAmber
                    score?.recoveryScore == null -> TextMuted
                    score.recoveryScore >= 70 -> StatusGreen
                    score.recoveryScore >= 45 -> StatusAmber
                    else -> StatusRed
                }
            )
            ScoreCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                title = "SLEEP",
                value = score?.sleepScore?.toString() ?: "—",
                unit = if (score?.sleepScore != null) "%" else null,
                subtitle = when {
                    score == null -> "Sync to score"
                    score.sleepScore == null -> "No sleep"
                    else -> "Dur + stages"
                },
                accent = when {
                    score?.sleepScore == null -> TextMuted
                    score.sleepScore >= 75 -> StatusGreen
                    score.sleepScore >= 50 -> StatusAmber
                    else -> StatusRed
                }
            )
            ScoreCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                title = "DAILY LOAD",
                value = score?.strainScore?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                unit = if (score?.strainScore != null) "/100" else null,
                subtitle = when {
                    score == null -> "Sync to score"
                    score.strainScore == null -> "No load"
                    else -> "HRR cardio load"
                },
                accent = if (score?.strainScore != null) TealAccent else TextMuted
            )
        }

        if (showDrivers && score != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DriverGroup("RECOVERY FACTORS", score.explanation.recoveryFactors)
                    HorizontalDivider(color = HairlineBorder)
                    DriverGroup("SLEEP FACTORS", score.explanation.sleepFactors)
                    HorizontalDivider(color = HairlineBorder)
                    DriverGroup("STRAIN FACTORS", score.explanation.strainFactors)
                }
            }
        }
    }
}

@Composable
private fun ScoreCard(
    title: String,
    value: String,
    unit: String?,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = TabularNumberStyle.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp
                    ),
                    color = accent,
                    maxLines = 1
                )
                if (unit != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = unit,
                        style = TabularNumberStyle.copy(fontSize = 10.sp),
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 3.dp),
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = TabularNumberStyle.copy(
                    fontSize = 9.5.sp,
                    lineHeight = 12.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (subtitle.startsWith("Calibrating")) StatusAmber else TextMuted
            )
        }
    }
}

@Composable
private fun DriverGroup(title: String, factors: List<ScoreComponentDelta>) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        factors.forEach { delta ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${delta.factor}: ${delta.actualValue}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Text(
                    text = delta.deltaText,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun StatusHeaderBar(
    connectionState: ConnectionState,
    lastSync: Instant?,
    snapshotDate: LocalDate,
    isFromCache: Boolean
) {
    val dotColor = when (connectionState) {
        ConnectionState.CONNECTED -> StatusGreen
        ConnectionState.PARTIAL_ACCESS,
        ConnectionState.UPDATE_REQUIRED -> StatusAmber
        ConnectionState.DISCONNECTED -> StatusRed
    }
    val syncLabel = remember(lastSync, isFromCache) {
        if (lastSync == null) {
            "SYNC: —"
        } else {
            val base = "SYNC: ${SYNC_TIME_FORMATTER.format(lastSync.atZone(ZoneId.systemDefault()))}"
            if (isFromCache) "$base · CACHED" else base
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(dotColor, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = connectionState.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$snapshotDate · $syncLabel",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionControls(
    uiState: DashboardUiState,
    isBusy: Boolean,
    hasMissingPermissions: Boolean,
    useSettingsFallback: Boolean,
    onSyncNow: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateProvider: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onSyncNow,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SYNCING...",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = "Sync now",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (uiState is DashboardUiState.UpdateRequired) {
            OutlinedButton(
                onClick = onUpdateProvider,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, StatusAmber)
            ) {
                Text(
                    text = "Update Health Connect",
                    style = MaterialTheme.typography.titleSmall,
                    color = StatusAmber
                )
            }
        } else if (hasMissingPermissions) {
            OutlinedButton(
                onClick = if (useSettingsFallback) onOpenSettings else onRequestPermissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, HairlineBorder)
            ) {
                Text(
                    text = if (useSettingsFallback) {
                        "Open Health Connect Settings"
                    } else {
                        "Grant / Manage permissions"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
            }
        }
    }
}

@Composable
private fun DiagnosticBanner(
    title: String,
    body: String,
    accent: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        modifier = Modifier.padding(top = 4.dp)
    )
}

private data class MetricCardDisplay(
    val value: String,
    val unit: String?,
    val subtitle: String,
    val muted: Boolean,
    val badge: String? = null
)

@Composable
private fun MetricCard(
    title: String,
    display: MetricCardDisplay,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = display.value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (display.muted) TextMuted else TextPrimary
                )
                if (display.unit != null && !display.muted) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = display.unit,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }
            if (display.badge != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = TealAccent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, TealAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = display.badge,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TealAccent,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = display.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

private fun buildHeartRateDisplay(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    if (!isGranted && telemetry?.latestHrBpm == null) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    val latest = telemetry?.latestHrBpm
        ?: return MetricCardDisplay("—", null, "No data", muted = true)
    val avgText = telemetry.avgHrBpm?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
    return MetricCardDisplay(
        value = latest.toString(),
        unit = "bpm",
        subtitle = "MIN ${telemetry.minHrBpm ?: "—"} · AVG $avgText · MAX ${telemetry.maxHrBpm ?: "—"} (n=${telemetry.hrSampleCount})",
        muted = false
    )
}

private fun buildRestingHrDisplay(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    val reported = telemetry?.reportedRestingHrBpm
    val derived = telemetry?.derivedRestingHrBpm
    val source = telemetry?.restingHrSource

    if (!isGranted && reported == null && derived == null) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    val effective = reported ?: derived
        ?: return MetricCardDisplay("—", null, "No data", muted = true)

    val isDerived = reported == null && derived != null
    val badge = if (isDerived) {
        source?.tag ?: RestingHrSource.DERIVED_SLEEP_P10.tag
    } else {
        null
    }
    val subtitle = when {
        reported != null && derived != null ->
            String.format(Locale.US, "Reported (P10: %.1f)", derived)
        reported != null -> "Reported by Health Connect"
        else -> "From raw HR samples"
    }
    return MetricCardDisplay(
        value = String.format(Locale.US, "%.1f", effective),
        unit = "bpm",
        subtitle = subtitle,
        muted = false,
        badge = badge
    )
}

private fun buildStepsDisplay(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    if (!isGranted && telemetry?.stepsCount == null) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    val steps = telemetry?.stepsCount
        ?: return MetricCardDisplay("—", null, "No data", muted = true)
    val formatted = NumberFormat.getIntegerInstance(Locale.US).format(steps)
    return MetricCardDisplay(
        value = formatted,
        unit = "steps",
        subtitle = "Aggregated total",
        muted = false
    )
}

private fun buildSpo2Display(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    if (!isGranted && telemetry?.spo2Percentage == null) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    val spo2 = telemetry?.spo2Percentage
        ?: return MetricCardDisplay("—", null, "No data", muted = true)
    return MetricCardDisplay(
        value = String.format(Locale.US, "%.1f", spo2),
        unit = "%",
        subtitle = "Latest saturation",
        muted = false
    )
}

private fun buildSleepDisplay(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    if (!isGranted && telemetry?.sleepDurationMinutes == null) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    val minutes = telemetry?.sleepDurationMinutes
        ?: return MetricCardDisplay("—", null, "No data", muted = true)
    val stages = telemetry.sleepStages
    val detail = if (stages != null && stages.hasStages) {
        "Deep ${stages.deepMinutes}m · REM ${stages.remMinutes}m · Light ${stages.lightMinutes}m"
    } else {
        "${telemetry.sleepSessionCount} session(s) · no stage breakdown"
    }
    return MetricCardDisplay(
        value = formatDurationMinutes(minutes),
        unit = null,
        subtitle = detail,
        muted = false
    )
}

private fun buildExerciseDisplay(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    if (!isGranted && telemetry?.exerciseMinutes == null) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    val minutes = telemetry?.exerciseMinutes
        ?: return MetricCardDisplay("—", null, "No data", muted = true)
    val label = telemetry.latestExerciseLabel ?: "Session"
    return MetricCardDisplay(
        value = formatDurationMinutes(minutes),
        unit = null,
        subtitle = "${telemetry.exerciseSessionCount} session(s) · Latest: $label",
        muted = false
    )
}

private fun buildBloodPressureDisplay(
    isGranted: Boolean,
    telemetry: DailyTelemetryRecord?
): MetricCardDisplay {
    val sys = telemetry?.latestSystolicMmHg
    val dia = telemetry?.latestDiastolicMmHg
    if (!isGranted && (sys == null || dia == null)) {
        return MetricCardDisplay("—", null, "Permission off", muted = true)
    }
    if (sys == null || dia == null) {
        return MetricCardDisplay("—", null, "No data", muted = true)
    }
    val timeText = telemetry.latestBpEpochMs?.let {
        READING_TIME_FORMATTER.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
    } ?: "—"
    return MetricCardDisplay(
        value = String.format(Locale.US, "%.0f/%.0f", sys, dia),
        unit = "mmHg",
        subtitle = "Latest at $timeText (n=${telemetry.bpReadingCount})",
        muted = false
    )
}

private fun formatDurationMinutes(totalMinutes: Long): String {
    val safe = totalMinutes.coerceAtLeast(0L)
    val hours = safe / 60
    val minutes = safe % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
