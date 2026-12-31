package com.pulsevault.app.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.core.units.UnitFormatter
import com.pulsevault.app.core.units.UnitSystem
import com.pulsevault.app.data.settings.AppLanguage
import com.pulsevault.app.domain.nutrition.NutritionTargets
import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.domain.scoring.ScoreComponentDelta
import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.DailyWaterSummary
import com.pulsevault.app.model.PermissionStatus
import com.pulsevault.app.ui.components.CalculationExplanation
import com.pulsevault.app.ui.components.DateSelectorStrip
import com.pulsevault.app.ui.components.EmptyHistoryDayCard
import com.pulsevault.app.ui.components.HomeNutritionSummaryCard
import com.pulsevault.app.ui.theme.CardDisplayStyle
import com.pulsevault.app.ui.theme.HeroDisplayStyle
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import com.pulsevault.app.viewmodel.DashboardUiState
import com.pulsevault.app.viewmodel.DayHistoryState
import com.pulsevault.app.viewmodel.activeTelemetry
import com.pulsevault.app.viewmodel.activeTrendHistory
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: DashboardUiState,
    dayHistoryState: DayHistoryState,
    waterGoalMl: Int,
    unitSystem: UnitSystem,
    hideCalorieTargets: Boolean,
    nutritionTargets: NutritionTargets,
    appLanguage: AppLanguage,
    requiredPermissions: Set<String>,
    permissionStatuses: List<PermissionStatus>,
    onSelectDate: (LocalDate) -> Unit,
    onSelectToday: () -> Unit,
    onSyncNow: () -> Unit,
    onLogWater: (Int, LocalDate) -> Unit,
    onUndoWater: (LocalDate) -> Unit,
    onUpdateWaterGoal: (Int) -> Unit,
    onOpenAddFood: () -> Unit,
    onOpenNutritionTargets: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateProvider: () -> Unit,
    onShowExplanation: (CalculationExplanation) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val localizedRes = LocalLocalizedResources.current
    val displayLocale = remember(appLanguage) { LocaleHelper.resolveLocale(appLanguage) }
    val isBusy = uiState is DashboardUiState.CheckingSdk || uiState is DashboardUiState.Loading
    val trendHistory = uiState.activeTrendHistory()
    val grantedByMetric = remember(permissionStatuses) {
        permissionStatuses.associate { it.metric to it.isGranted }
    }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val availableDates = dayHistoryState.availableDates
    val selectedIndex = remember(availableDates, dayHistoryState.selectedDate) {
        availableDates.indexOf(dayHistoryState.selectedDate).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { availableDates.size.coerceAtLeast(1) }
    )

    // Keep HorizontalPager synced bidirectionally with ViewModel selectedDate.
    LaunchedEffect(pagerState.settledPage, availableDates) {
        val pageDate = availableDates.getOrNull(pagerState.settledPage)
        if (pageDate != null && pageDate != dayHistoryState.selectedDate) {
            onSelectDate(pageDate)
        }
    }
    LaunchedEffect(selectedIndex) {
        if (pagerState.currentPage != selectedIndex && selectedIndex in 0 until pagerState.pageCount) {
            pagerState.animateScrollToPage(selectedIndex)
        }
    }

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
    val streakDays = remember(trendHistory) {
        trendHistory.count { (it.stepsCount ?: 0L) > 0L }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundBrush)
            .padding(top = statusBarTop + 12.dp)
    ) {
        // Pinned Header + Date Selector Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = lString(R.string.app_name),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onGradientSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = lString(R.string.home_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.onGradientPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Surface(
                    modifier = Modifier.clickable(enabled = !isBusy, onClick = onSyncNow),
                    color = palette.onGradientPillBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = palette.onGradientPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = lString(R.string.cd_sync_now),
                                tint = palette.onGradientPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = when {
                                !dayHistoryState.isViewingToday -> lString(R.string.home_sync_today)
                                streakDays > 0 -> lString(R.string.home_sync_streak, streakDays)
                                else -> lString(R.string.home_sync)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onGradientPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            DateSelectorStrip(
                selectedDate = dayHistoryState.selectedDate,
                today = dayHistoryState.today,
                availableDates = availableDates,
                datesWithData = dayHistoryState.datesWithData,
                locale = displayLocale,
                onSelectDate = onSelectDate,
                onSelectToday = onSelectToday
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Swipeable daily snapshots (HorizontalPager synced with DateSelectorStrip)
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { index -> availableDates.getOrNull(index)?.toEpochDay() ?: index.toLong() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { pageIndex ->
            val pageDate = availableDates.getOrNull(pageIndex) ?: dayHistoryState.today
            val isToday = pageDate == dayHistoryState.today
            val pageTelemetry = dayHistoryState.snapshotsByDate[pageDate]
                ?: if (isToday) uiState.activeTelemetry()?.takeIf { it.date == pageDate } else null
            val pageWater = dayHistoryState.waterByDate[pageDate]
                ?: DailyWaterSummary(date = pageDate, goalMl = waterGoalMl)
            val pageFood = dayHistoryState.foodByDate[pageDate]
                ?: DailyFoodSummary(date = pageDate)

            HomeDayPage(
                pageDate = pageDate,
                isToday = isToday,
                uiState = uiState,
                telemetry = pageTelemetry,
                waterSummary = pageWater,
                unitSystem = unitSystem,
                hideCalorieTargets = hideCalorieTargets,
                foodSummary = pageFood,
                nutritionTargets = nutritionTargets,
                grantedByMetric = grantedByMetric,
                hasMissingPermissions = hasMissingPermissions,
                useSettingsFallback = useSettingsFallback,
                localizedRes = localizedRes,
                onSelectToday = onSelectToday,
                onSyncNow = onSyncNow,
                onLogWater = { ml -> onLogWater(ml, pageDate) },
                onUndoWater = { onUndoWater(pageDate) },
                onUpdateWaterGoal = onUpdateWaterGoal,
                onOpenAddFood = onOpenAddFood,
                onOpenNutritionTargets = onOpenNutritionTargets,
                onRequestPermissions = onRequestPermissions,
                onOpenSettings = onOpenSettings,
                onUpdateProvider = onUpdateProvider,
                onShowExplanation = onShowExplanation
            )
        }
    }
}

@Composable
private fun HomeDayPage(
    pageDate: LocalDate,
    isToday: Boolean,
    uiState: DashboardUiState,
    telemetry: DailyTelemetryRecord?,
    waterSummary: DailyWaterSummary,
    unitSystem: UnitSystem,
    hideCalorieTargets: Boolean,
    foodSummary: DailyFoodSummary,
    nutritionTargets: NutritionTargets,
    grantedByMetric: Map<BiometricMetric, Boolean>,
    hasMissingPermissions: Boolean,
    useSettingsFallback: Boolean,
    localizedRes: android.content.res.Resources,
    onSelectToday: () -> Unit,
    onSyncNow: () -> Unit,
    onLogWater: (Int) -> Unit,
    onUndoWater: () -> Unit,
    onUpdateWaterGoal: (Int) -> Unit,
    onOpenAddFood: () -> Unit,
    onOpenNutritionTargets: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenSettings: () -> Unit,
    onUpdateProvider: () -> Unit,
    onShowExplanation: (CalculationExplanation) -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    val stepsSeries = remember(telemetry) {
        val raw = telemetry?.hourlyCumulativeSteps.orEmpty()
        when {
            raw.isNotEmpty() -> raw
            telemetry?.stepsCount != null && telemetry.stepsCount > 0L -> {
                val total = telemetry.stepsCount
                List(24) { h -> ((total * (h + 1)) / 24L) }
            }
            else -> emptyList()
        }
    }
    val stepsTotal = telemetry?.stepsCount ?: 0L
    val stepsStatus = when {
        telemetry?.stepsCount == null -> lString(R.string.home_status_waiting)
        stepsTotal >= 7500L -> lString(R.string.home_status_on_track)
        stepsTotal >= 3000L -> lString(R.string.home_status_building)
        else -> lString(R.string.home_status_low_activity)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 6.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!isToday && telemetry == null) {
            item(key = "empty_$pageDate", contentType = "emptyDay") {
                EmptyHistoryDayCard(onJumpToToday = onSelectToday)
            }
            item(key = "water_$pageDate", contentType = "waterCard") {
                WaterTrackerCard(
                    waterSummary = waterSummary,
                    unitSystem = unitSystem,
                    onLogWater = onLogWater,
                    onUndoWater = onUndoWater,
                    onUpdateGoal = onUpdateWaterGoal
                )
            }
            if (!hideCalorieTargets) {
                item(key = "nutrition_$pageDate", contentType = "nutritionCard") {
                    HomeNutritionSummaryCard(
                        foodSummary = foodSummary,
                        targets = nutritionTargets,
                        onLogFood = onOpenAddFood,
                        onEditTargets = onOpenNutritionTargets
                    )
                }
            }
            return@LazyColumn
        }

        // Hero Cumulative Steps + Cached Stepped-Line Area Chart
        item(key = "steps_$pageDate", contentType = "stepsHero") {
            Column(modifier = Modifier.fillMaxWidth()) {
                val formattedSteps = if (telemetry?.stepsCount != null) {
                    nf.format(stepsTotal)
                } else {
                    "—"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    ) {
                        Text(
                            text = formattedSteps,
                            style = HeroDisplayStyle,
                            color = palette.onGradientPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lString(R.string.home_steps_unit),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onGradientSecondary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = stepsStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onGradientPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                StepsSteppedAreaChart(
                    cumulativeSteps = stepsSeries,
                    calloutText = stepsStatus,
                    lineColor = Color.White,
                    fillTop = Color.White.copy(alpha = 0.34f),
                    fillBottom = Color.White.copy(alpha = 0.02f),
                    labelColor = palette.onGradientSecondary
                )
            }
        }

        // Action notices only appear on Today.
        if (isToday) {
            if (uiState is DashboardUiState.SdkUnavailable) {
                item(key = "notice_unavail", contentType = "notice") {
                    ActionNoticeCard(
                        title = lString(R.string.notice_hc_unavailable_title),
                        body = lString(R.string.notice_hc_unavailable_body),
                        actionLabel = null,
                        onAction = {}
                    )
                }
            } else if (uiState is DashboardUiState.UpdateRequired) {
                item(key = "notice_update", contentType = "notice") {
                    ActionNoticeCard(
                        title = lString(R.string.notice_update_title),
                        body = lString(R.string.notice_update_body),
                        actionLabel = lString(R.string.notice_update_action),
                        onAction = onUpdateProvider
                    )
                }
            } else if (uiState is DashboardUiState.Error) {
                item(key = "notice_error", contentType = "notice") {
                    ActionNoticeCard(
                        title = lString(R.string.notice_sync_error_title),
                        body = uiState.message,
                        actionLabel = lString(R.string.notice_retry_sync),
                        onAction = onSyncNow
                    )
                }
            } else if (hasMissingPermissions) {
                item(key = "notice_perms", contentType = "notice") {
                    ActionNoticeCard(
                        title = if (useSettingsFallback) {
                            lString(R.string.notice_grant_settings_title)
                        } else {
                            lString(R.string.notice_connect_title)
                        },
                        body = if (useSettingsFallback) {
                            lString(R.string.notice_grant_settings_body)
                        } else {
                            lString(R.string.notice_connect_body)
                        },
                        actionLabel = if (useSettingsFallback) {
                            lString(R.string.notice_open_settings)
                        } else {
                            lString(R.string.notice_grant_manage)
                        },
                        onAction = if (useSettingsFallback) onOpenSettings else onRequestPermissions
                    )
                }
            }
        }

        // Full-width Heart Rate Card with Cached Vertical-Bar Waveform Chart
        item(key = "hr_$pageDate", contentType = "hrCard") {
            val explainRhr = remember(telemetry, localizedRes, onShowExplanation) {
                {
                    val effectiveRhr = telemetry?.effectiveRestingHrBpm
                    val sourceLabel = telemetry?.restingHrSource?.tag ?: "—"
                    onShowExplanation(
                        CalculationExplanation(
                            title = localizedRes.getString(R.string.explain_rhr_title),
                            liveValue = effectiveRhr?.let { String.format(Locale.US, "%.1f bpm", it) } ?: "—",
                            formulaSummary = localizedRes.getString(R.string.explain_rhr_formula),
                            baselineStatus = telemetry?.score?.baseline?.status ?: BaselineStatus.CALIBRATING,
                            baselineDaysAvailable = telemetry?.score?.baseline?.daysAvailable ?: 0,
                            lastSynced = telemetry?.lastSyncedInstant,
                            factors = listOf(
                                ScoreComponentDelta(
                                    localizedRes.getString(R.string.explain_rhr_source),
                                    sourceLabel,
                                    localizedRes.getString(R.string.explain_rhr_preferred),
                                    sourceLabel,
                                    0.0
                                ),
                                ScoreComponentDelta(
                                    localizedRes.getString(R.string.explain_rhr_samples),
                                    "${telemetry?.hrSampleCount ?: 0}",
                                    localizedRes.getString(R.string.explain_rhr_min_samples),
                                    "MIN ${telemetry?.minHrBpm ?: "—"} / MAX ${telemetry?.maxHrBpm ?: "—"}",
                                    0.0
                                )
                            )
                        )
                    )
                }
            }
            HeartRateWaveformCard(
                telemetry = telemetry,
                isGranted = grantedByMetric[BiometricMetric.HEART_RATE] == true ||
                    grantedByMetric[BiometricMetric.RESTING_HEART_RATE] == true,
                onExplain = explainRhr
            )
        }

        // Bottom 2-Column Equal-Height Grid (fixed height avoids IntrinsicSize.Min double measure)
        item(key = "grid_$pageDate", contentType = "compactGrid") {
            val explainDailyScore = remember(telemetry, localizedRes, onShowExplanation) {
                {
                    val score = telemetry?.score
                    val isCalibrating = score?.baseline?.status == BaselineStatus.CALIBRATING
                    val title = if (isCalibrating) {
                        localizedRes.getString(R.string.home_sleep_score)
                    } else {
                        localizedRes.getString(R.string.explain_recovery_title)
                    }
                    val valText = if (isCalibrating) {
                        score?.sleepScore?.let { "$it%" } ?: "—"
                    } else {
                        score?.recoveryScore?.let { "$it%" } ?: "—"
                    }
                    val formula = if (isCalibrating) {
                        localizedRes.getString(R.string.explain_sleep_formula)
                    } else {
                        localizedRes.getString(R.string.explain_recovery_formula)
                    }
                    val factors = if (isCalibrating) {
                        score?.explanation?.sleepFactors.orEmpty()
                    } else {
                        score?.explanation?.recoveryFactors.orEmpty()
                    }
                    onShowExplanation(
                        CalculationExplanation(
                            title = title,
                            liveValue = valText,
                            formulaSummary = formula,
                            baselineStatus = score?.baseline?.status ?: BaselineStatus.CALIBRATING,
                            baselineDaysAvailable = score?.baseline?.daysAvailable ?: 0,
                            lastSynced = telemetry?.lastSyncedInstant,
                            factors = factors
                        )
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SpO2CompactCard(
                    telemetry = telemetry,
                    isGranted = grantedByMetric[BiometricMetric.SPO2] == true,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
                DailyScoreCompactCard(
                    telemetry = telemetry,
                    onExplain = explainDailyScore,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                )
            }
        }

        // Water / Hydration Tracking Card (draw-phase animated bar)
        item(key = "water_$pageDate", contentType = "waterCard") {
            WaterTrackerCard(
                waterSummary = waterSummary,
                unitSystem = unitSystem,
                onLogWater = onLogWater,
                onUndoWater = onUndoWater,
                onUpdateGoal = onUpdateWaterGoal
            )
        }

        if (!hideCalorieTargets) {
            item(key = "nutrition_$pageDate", contentType = "nutritionCard") {
                HomeNutritionSummaryCard(
                    foodSummary = foodSummary,
                    targets = nutritionTargets,
                    onLogFood = onOpenAddFood,
                    onEditTargets = onOpenNutritionTargets
                )
            }
        }
    }
}

@Composable
private fun WaterTrackerCard(
    waterSummary: DailyWaterSummary,
    unitSystem: UnitSystem,
    onLogWater: (Int) -> Unit,
    onUndoWater: () -> Unit,
    onUpdateGoal: (Int) -> Unit
) {
    val palette = LocalPulseVaultColors.current
    var showGoalDialog by remember { mutableStateOf(false) }
    // Keep State<Float> (no delegation here) so animation reads happen strictly inside draw phase.
    val progressState = animateFloatAsState(
        targetValue = waterSummary.progressFraction,
        animationSpec = tween(durationMillis = 320),
        label = "waterProgress"
    )
    val presets = remember(unitSystem) { UnitFormatter.waterGoalPresetsMl(unitSystem) }
    val (quickSmallMl, quickLargeMl) = remember(unitSystem) { UnitFormatter.quickAddAmountsMl(unitSystem) }
    val (quickSmallLabel, quickLargeLabel) = remember(unitSystem) { UnitFormatter.quickAddLabels(unitSystem) }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(lString(R.string.water_goal_dialog_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (goalMl, goalLabel) ->
                        val selected = kotlin.math.abs(waterSummary.goalMl - goalMl) < 40
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    onUpdateGoal(goalMl)
                                    showGoalDialog = false
                                },
                            color = if (selected) palette.accentContainer else palette.cardSubtle,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.5.dp, if (selected) palette.accent else palette.hairline)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = goalLabel,
                                    style = TabularNumberStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) palette.accent else palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGoalDialog = false }) {
                    Text(lString(R.string.common_close), color = palette.inkSecondary, maxLines = 1, softWrap = false)
                }
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lString(R.string.water_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Surface(
                    modifier = Modifier.clickable { showGoalDialog = true },
                    color = palette.cardSubtle,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(0.5.dp, palette.hairline)
                ) {
                    Text(
                        text = lString(
                            R.string.water_goal_fmt_unit,
                            UnitFormatter.formatWater(waterSummary.goalMl, unitSystem)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = UnitFormatter.formatWaterValue(waterSummary.totalIntakeMl, unitSystem),
                        style = CardDisplayStyle,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "/ ${UnitFormatter.formatWater(waterSummary.goalMl, unitSystem)}",
                        style = TabularNumberStyle.copy(fontSize = 13.sp),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                }
                Text(
                    text = "${(waterSummary.progressFraction * 100f).toInt()}%",
                    style = TabularNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            if (waterSummary.healthConnectIntakeMl > 0) {
                Text(
                    text = lString(
                        R.string.water_hc_included_unit,
                        UnitFormatter.formatWater(waterSummary.healthConnectIntakeMl, unitSystem)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Draw-phase progress bar (zero recompositions or relayout during animation)
            val trackColor = palette.hairline
            val startColor = palette.accent
            val endColor = palette.ringFlexibility
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .drawWithCache {
                        val corner = CornerRadius(size.height / 2f, size.height / 2f)
                        val fillBrush = Brush.horizontalGradient(listOf(startColor, endColor))
                        onDrawBehind {
                            drawRoundRect(color = trackColor, size = size, cornerRadius = corner)
                            val w = (size.width * progressState.value).coerceIn(0f, size.width)
                            if (w > 0f) {
                                drawRoundRect(
                                    brush = fillBrush,
                                    size = Size(w, size.height),
                                    cornerRadius = corner
                                )
                            }
                        }
                    }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickWaterButton(
                    label = quickSmallLabel,
                    enabled = true,
                    primary = true,
                    onClick = { onLogWater(quickSmallMl) },
                    modifier = Modifier.weight(1f)
                )
                QuickWaterButton(
                    label = quickLargeLabel,
                    enabled = true,
                    primary = true,
                    onClick = { onLogWater(quickLargeMl) },
                    modifier = Modifier.weight(1f)
                )
                QuickWaterButton(
                    label = lString(R.string.water_undo),
                    enabled = waterSummary.entryCount > 0,
                    primary = false,
                    onClick = onUndoWater,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }
    }
}

@Composable
private fun QuickWaterButton(
    label: String,
    enabled: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val bg = when {
        !enabled -> palette.cardSubtle.copy(alpha = 0.6f)
        primary -> palette.accentContainer
        else -> palette.cardSubtle
    }
    val fg = when {
        !enabled -> palette.inkMuted.copy(alpha = 0.55f)
        primary -> palette.accent
        else -> palette.inkSecondary
    }
    Surface(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.5.dp, if (enabled && primary) palette.accent.copy(alpha = 0.4f) else palette.hairline)
    ) {
        Box(
            modifier = Modifier.padding(vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun StepsSteppedAreaChart(
    cumulativeSteps: List<Long>,
    calloutText: String,
    lineColor: Color,
    fillTop: Color,
    fillBottom: Color,
    labelColor: Color
) {
    val hasSteps = remember(cumulativeSteps) { cumulativeSteps.any { it > 0L } }
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(136.dp)
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val w = size.width
                        val h = size.height
                        val topPad = 14.dp.toPx()
                        val bottomPad = 6.dp.toPx()
                        val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)

                        val series = if (cumulativeSteps.isNotEmpty()) cumulativeSteps else List(24) { 0L }
                        val maxVal = maxOf(series.maxOrNull() ?: 0L, 100L).toFloat()
                        val count = series.size
                        val stepX = if (count <= 1) w else w / (count - 1).toFloat()

                        fun yFor(v: Long): Float =
                            h - bottomPad - (v.toFloat() / maxVal).coerceIn(0f, 1f) * plotH

                        val linePath = Path()
                        val areaPath = Path()
                        val firstY = yFor(series.first())
                        linePath.moveTo(0f, firstY)
                        areaPath.moveTo(0f, h - bottomPad)
                        areaPath.lineTo(0f, firstY)

                        var lastX = 0f
                        var lastY = firstY
                        for (i in 1 until count) {
                            val x = i * stepX
                            val y = yFor(series[i])
                            linePath.lineTo(x, lastY)
                            linePath.lineTo(x, y)
                            areaPath.lineTo(x, lastY)
                            areaPath.lineTo(x, y)
                            lastX = x
                            lastY = y
                        }
                        areaPath.lineTo(lastX, h - bottomPad)
                        areaPath.close()

                        val fillBrush = Brush.verticalGradient(
                            colors = listOf(fillTop, fillBottom),
                            startY = topPad,
                            endY = h
                        )
                        val stroke = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                        val markerIndex = series.indexOfLast { it > 0L }.takeIf { it >= 0 } ?: (count / 2)
                        val markerCenter = Offset(markerIndex * stepX, yFor(series[markerIndex]))
                        val haloColor = Color.White.copy(alpha = 0.28f)
                        val haloRadius = 10.dp.toPx()
                        val dotRadius = 4.5.dp.toPx()

                        onDrawBehind {
                            drawPath(path = areaPath, brush = fillBrush)
                            drawPath(path = linePath, color = lineColor, style = stroke)
                            drawCircle(color = haloColor, radius = haloRadius, center = markerCenter)
                            drawCircle(color = Color.White, radius = dotRadius, center = markerCenter)
                        }
                    }
            )

            if (hasSteps) {
                Surface(
                    color = Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 4.dp)
                ) {
                    Text(
                        text = calloutText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(lString(R.string.home_time_12am), style = MaterialTheme.typography.labelSmall, color = labelColor, maxLines = 1, softWrap = false)
            Text(lString(R.string.home_time_3pm), style = MaterialTheme.typography.labelSmall, color = labelColor, maxLines = 1, softWrap = false)
            Text(lString(R.string.home_time_12am), style = MaterialTheme.typography.labelSmall, color = labelColor, maxLines = 1, softWrap = false)
        }
    }
}

private data class WaveformBarSpec(
    val topLeft: Offset,
    val size: Size,
    val corner: CornerRadius,
    val color: Color
)

@Composable
private fun HeartRateWaveformCard(
    telemetry: DailyTelemetryRecord?,
    isGranted: Boolean,
    onExplain: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val latestBpm = telemetry?.latestHrBpm
    val effectiveRhr = telemetry?.effectiveRestingHrBpm
    val isDerivedRhr = telemetry?.reportedRestingHrBpm == null && telemetry?.derivedRestingHrBpm != null
    val rhrTag = telemetry?.restingHrSource?.tag ?: RestingHrSource.DERIVED_SLEEP_P10.tag
    val waveform = telemetry?.hrWaveformBpm.orEmpty()

    val samples = remember(waveform, latestBpm) {
        if (waveform.size >= 8) {
            waveform
        } else {
            val barCount = 28
            List(barCount) { i ->
                when {
                    latestBpm == null -> 55
                    i in (barCount / 3)..(barCount * 2 / 3) -> 78 + (i % 5) * 6
                    else -> 60 + (i % 4) * 3
                }
            }
        }
    }
    val waveformStats = remember(samples) {
        val minBpm = (samples.minOrNull() ?: 50) - 8
        val maxBpm = (samples.maxOrNull() ?: 120) + 6
        val span = (maxBpm - minBpm).coerceAtLeast(10).toFloat()
        val avg = samples.average()
        val peak = avg + (maxBpm - avg) * 0.25
        Triple(minBpm, span, avg to peak)
    }

    val isHealthyHr = latestBpm != null && latestBpm in 45L..100L
    val hrPillText = when {
        !isGranted && latestBpm == null -> lString(R.string.home_hr_off)
        latestBpm == null -> lString(R.string.home_hr_no_data)
        isHealthyHr -> lString(R.string.home_hr_healthy)
        else -> lString(R.string.home_hr_active)
    }
    val hrPillBg = if (isHealthyHr) palette.positiveBg else palette.cardSubtle
    val hrPillFg = if (isHealthyHr) palette.positiveText else palette.inkSecondary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = lString(R.string.home_heart_rate),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = lString(R.string.cd_explain_rhr),
                        tint = palette.inkMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable(onClick = onExplain)
                    )
                }
                Surface(color = hrPillBg, shape = RoundedCornerShape(50)) {
                    Text(
                        text = hrPillText,
                        style = MaterialTheme.typography.labelSmall,
                        color = hrPillFg,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = latestBpm?.toString() ?: "—",
                        style = CardDisplayStyle,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "bpm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = lString(R.string.home_rhr_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = effectiveRhr?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                            style = TabularNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            color = palette.inkPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "bpm",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                    if (isDerivedRhr) {
                        Text(
                            text = rhrTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            val tailColor = palette.hrTailBar
            val midColor = palette.hrMidBar
            val activeColor = palette.hrActiveBar
            val hasData = latestBpm != null
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .drawWithCache {
                        val (minBpm, span, thresholds) = waveformStats
                        val (avg, peakThreshold) = thresholds
                        val slotW = size.width / samples.size.toFloat()
                        val barW = (slotW * 0.48f).coerceAtLeast(3.dp.toPx())
                        val corner = CornerRadius(barW / 2f, barW / 2f)
                        val bars = ArrayList<WaveformBarSpec>(samples.size)
                        samples.forEachIndexed { idx, bpm ->
                            val frac = ((bpm - minBpm) / span).coerceIn(0.18f, 1f)
                            val barH = size.height * frac
                            val left = idx * slotW + (slotW - barW) / 2f
                            val top = size.height - barH
                            val color = when {
                                !hasData -> tailColor
                                bpm >= peakThreshold -> activeColor
                                bpm >= avg -> midColor
                                else -> tailColor
                            }
                            bars.add(WaveformBarSpec(Offset(left, top), Size(barW, barH), corner, color))
                        }
                        onDrawBehind {
                            for (bar in bars) {
                                drawRoundRect(
                                    color = bar.color,
                                    topLeft = bar.topLeft,
                                    size = bar.size,
                                    cornerRadius = bar.corner
                                )
                            }
                        }
                    }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lString(
                        R.string.home_hr_summary,
                        telemetry?.minHrBpm?.toString() ?: "—",
                        telemetry?.avgHrBpm?.let { String.format(Locale.US, "%.0f", it) } ?: "—",
                        telemetry?.maxHrBpm?.toString() ?: "—"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Text(
                    text = "n=${telemetry?.hrSampleCount ?: 0}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun SpO2CompactCard(
    telemetry: DailyTelemetryRecord?,
    isGranted: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val spo2 = telemetry?.spo2Percentage
    Surface(
        modifier = modifier,
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = lString(R.string.home_blood_oxygen),
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = spo2?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                    style = CardDisplayStyle,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline()
                )
                if (spo2 != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
            Text(
                text = when {
                    !isGranted && spo2 == null -> lString(R.string.home_permission_off)
                    spo2 == null -> lString(R.string.home_hr_no_data)
                    else -> lString(R.string.home_wellness_spo2)
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyScoreCompactCard(
    telemetry: DailyTelemetryRecord?,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val score = telemetry?.score
    val isCalibrating = score?.baseline?.status == BaselineStatus.CALIBRATING
    val displayTitle = if (isCalibrating) lString(R.string.home_sleep_score) else lString(R.string.home_daily_score)
    val numeric = if (isCalibrating) score?.sleepScore else score?.recoveryScore
    val subtitle = when {
        score == null -> lString(R.string.home_sync_to_score)
        isCalibrating -> lString(R.string.home_calibrating_fmt, score.baseline.daysAvailable)
        numeric == null -> lString(R.string.home_needs_data)
        else -> lString(R.string.home_baseline_days_fmt, score.baseline.daysAvailable)
    }

    Surface(
        modifier = modifier,
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 4.dp)
                )
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = lString(R.string.cd_explain_daily_score),
                    tint = palette.inkMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onExplain)
                )
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = numeric?.toString() ?: "—",
                    style = CardDisplayStyle,
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline()
                )
                if (numeric != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (isCalibrating) palette.warningText else palette.inkMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActionNoticeCard(
    title: String,
    body: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.cardSurface.copy(alpha = 0.96f),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
            if (actionLabel != null) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    modifier = Modifier.height(38.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
