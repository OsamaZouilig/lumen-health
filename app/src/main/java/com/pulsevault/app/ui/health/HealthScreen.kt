package com.pulsevault.app.ui.health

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.core.i18n.localizedTag
import com.pulsevault.app.data.settings.AppLanguage
import com.pulsevault.app.domain.nutrition.NutritionTargets
import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.ScoreComponentDelta
import com.pulsevault.app.domain.wellness.DailyCardioInput
import com.pulsevault.app.domain.wellness.DailyJournal
import com.pulsevault.app.domain.wellness.JournalHabit
import com.pulsevault.app.domain.wellness.WellnessIntelligence
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.DailyTelemetryRecord
import com.pulsevault.app.model.DailyTrendPoint
import com.pulsevault.app.ui.components.AiInsightsSheet
import com.pulsevault.app.ui.components.AiSparkleIcon
import com.pulsevault.app.ui.components.BehaviorJournalCard
import com.pulsevault.app.ui.components.CalculationExplanation
import com.pulsevault.app.ui.components.DateSelectorStrip
import com.pulsevault.app.ui.components.EmptyHistoryDayCard
import com.pulsevault.app.ui.components.NutritionDetailCard
import com.pulsevault.app.ui.components.SleepNeedCard
import com.pulsevault.app.ui.components.WeeklyCardioPointsCard
import com.pulsevault.app.ui.dashboard.TrendChartSection
import com.pulsevault.app.ui.theme.CardDisplayStyle
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import com.pulsevault.app.viewmodel.AiUiState
import com.pulsevault.app.viewmodel.DashboardUiState
import com.pulsevault.app.viewmodel.DayHistoryState
import com.pulsevault.app.viewmodel.activeTelemetry
import com.pulsevault.app.viewmodel.activeTrendHistory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class ActivityRing {
    CARDIO,
    STRENGTH,
    FLEXIBILITY
}

@Composable
private fun ActivityRing.localizedLabel(): String = when (this) {
    ActivityRing.CARDIO -> lString(R.string.health_ring_cardio)
    ActivityRing.STRENGTH -> lString(R.string.health_ring_strength)
    ActivityRing.FLEXIBILITY -> lString(R.string.health_ring_flexibility)
}

private val BP_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun HealthScreen(
    uiState: DashboardUiState,
    dayHistoryState: DayHistoryState,
    hideCalorieTargets: Boolean,
    nutritionTargets: NutritionTargets,
    appLanguage: AppLanguage,
    aiUiState: AiUiState,
    onSelectDate: (LocalDate) -> Unit,
    onSelectToday: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenAddFood: () -> Unit,
    onOpenNutritionTargets: () -> Unit,
    onDeleteFood: (Long, LocalDate) -> Unit,
    onToggleJournalHabit: (LocalDate, JournalHabit) -> Unit,
    onGenerateInsight: () -> Unit,
    onSendFollowUp: (String) -> Unit,
    onClearInsightSession: () -> Unit,
    onShowExplanation: (CalculationExplanation) -> Unit,
    modifier: Modifier = Modifier,
    applyTopStatusBarPadding: Boolean = true
) {
    val palette = LocalPulseVaultColors.current
    val localizedRes = LocalLocalizedResources.current
    val displayLocale = remember(appLanguage) { LocaleHelper.resolveLocale(appLanguage) }
    val trendHistory = uiState.activeTrendHistory()
    val isBusy = uiState is DashboardUiState.CheckingSdk || uiState is DashboardUiState.Loading
    val statusBarTop = if (applyTopStatusBarPadding) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }

    var showInsightsSheet by remember { mutableStateOf(false) }

    val availableDates = dayHistoryState.availableDates
    val selectedIndex = remember(availableDates, dayHistoryState.selectedDate) {
        availableDates.indexOf(dayHistoryState.selectedDate).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = selectedIndex,
        pageCount = { availableDates.size.coerceAtLeast(1) }
    )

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

    val selectedTelemetry = dayHistoryState.selectedSnapshot
        ?: if (dayHistoryState.isViewingToday) uiState.activeTelemetry()?.takeIf { it.date == dayHistoryState.today } else null

    if (showInsightsSheet) {
        AiInsightsSheet(
            aiUiState = aiUiState,
            hasTelemetry = selectedTelemetry != null,
            onGenerateInsight = onGenerateInsight,
            onSendFollowUp = onSendFollowUp,
            onClearSession = onClearInsightSession,
            onDismiss = { showInsightsSheet = false }
        )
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
                        text = lString(R.string.health_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.onGradientPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .size(42.dp)
                            .clickable { showInsightsSheet = true },
                        color = palette.onGradientPillBg,
                        shape = CircleShape,
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AiSparkleIcon(
                                tint = palette.onGradientPrimary,
                                contentDescription = lString(R.string.cd_ai_insights),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(42.dp)
                            .clickable(enabled = !isBusy, onClick = onSyncNow),
                        color = palette.onGradientPillBg,
                        shape = CircleShape,
                        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.onGradientPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = lString(R.string.cd_sync_wearable),
                                    tint = palette.onGradientPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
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

        // Swipeable daily Health views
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
            val pageFood = dayHistoryState.foodByDate[pageDate]
                ?: DailyFoodSummary(date = pageDate)
            val pageJournal = dayHistoryState.journalByDate[pageDate]
                ?: DailyJournal(dateIso = pageDate.toString())

            HealthDayPage(
                pageDate = pageDate,
                isToday = isToday,
                telemetry = pageTelemetry,
                foodSummary = pageFood,
                journal = pageJournal,
                snapshotsByDate = dayHistoryState.snapshotsByDate,
                hideCalorieTargets = hideCalorieTargets,
                nutritionTargets = nutritionTargets,
                trendHistory = trendHistory,
                localizedRes = localizedRes,
                onSelectToday = onSelectToday,
                onOpenAddFood = onOpenAddFood,
                onOpenNutritionTargets = onOpenNutritionTargets,
                onDeleteFood = { id -> onDeleteFood(id, pageDate) },
                onToggleJournalHabit = { habit -> onToggleJournalHabit(pageDate, habit) },
                onShowExplanation = onShowExplanation
            )
        }
    }
}

@Composable
private fun HealthDayPage(
    pageDate: LocalDate,
    isToday: Boolean,
    telemetry: DailyTelemetryRecord?,
    foodSummary: DailyFoodSummary,
    journal: DailyJournal,
    snapshotsByDate: Map<LocalDate, DailyTelemetryRecord>,
    hideCalorieTargets: Boolean,
    nutritionTargets: NutritionTargets,
    trendHistory: List<DailyTrendPoint>,
    localizedRes: android.content.res.Resources,
    onSelectToday: () -> Unit,
    onOpenAddFood: () -> Unit,
    onOpenNutritionTargets: () -> Unit,
    onDeleteFood: (Long) -> Unit,
    onToggleJournalHabit: (JournalHabit) -> Unit,
    onShowExplanation: (CalculationExplanation) -> Unit
) {
    val palette = LocalPulseVaultColors.current
    var selectedRing by remember { mutableStateOf(ActivityRing.CARDIO) }

    val sleepNeed = remember(pageDate, telemetry, snapshotsByDate) {
        val priorSleeps = (1L..7L).mapNotNull { offset ->
            snapshotsByDate[pageDate.minusDays(offset)]?.sleepDurationMinutes
        }
        WellnessIntelligence.calculateSleepNeed(
            baselineSleepMinutes = telemetry?.score?.baseline?.sleepMinutes?.mean,
            todayStrainScore = telemetry?.score?.strainScore,
            prior7DaySleepMinutes = priorSleeps
        )
    }

    val cardioPoints = remember(pageDate, snapshotsByDate) {
        val inputs = (6L downTo 0L).map { offset ->
            val d = pageDate.minusDays(offset)
            val snap = snapshotsByDate[d]
            DailyCardioInput(
                dateIso = d.toString(),
                strainScore = snap?.score?.strainScore,
                exerciseMinutes = snap?.exerciseMinutes,
                stepsCount = snap?.stepsCount
            )
        }
        WellnessIntelligence.calculateWeeklyCardioPoints(inputs)
    }

    val score = telemetry?.score
    val strainValue = score?.strainScore
    val strainBand = when {
        strainValue == null -> lString(R.string.health_strain_awaiting)
        strainValue < 35.0 -> lString(R.string.health_strain_light)
        strainValue < 70.0 -> lString(R.string.health_strain_moderate)
        else -> lString(R.string.health_strain_high)
    }

    val cardioPct = remember(strainValue) {
        val s = strainValue ?: return@remember 0
        s.roundToInt().coerceIn(0, 100)
    }
    val strengthPct = remember(telemetry?.exerciseMinutes) {
        val exMin = telemetry?.exerciseMinutes ?: 0L
        ((exMin / 60.0) * 100.0).roundToInt().coerceIn(0, 100)
    }
    val flexibilityPct = remember(score?.sleepScore) {
        score?.sleepScore?.coerceIn(0, 100) ?: 0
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
            item(key = "health_empty_$pageDate", contentType = "emptyDay") {
                EmptyHistoryDayCard(onJumpToToday = onSelectToday)
            }
            if (!hideCalorieTargets) {
                item(key = "health_nutrition_$pageDate", contentType = "nutritionCard") {
                    NutritionDetailCard(
                        foodSummary = foodSummary,
                        targets = nutritionTargets,
                        onLogFood = onOpenAddFood,
                        onEditTargets = onOpenNutritionTargets,
                        onDeleteFood = onDeleteFood
                    )
                }
            }
            item(key = "health_cardio_$pageDate", contentType = "cardioPoints") {
                WeeklyCardioPointsCard(result = cardioPoints)
            }
            item(key = "health_journal_$pageDate", contentType = "journal") {
                BehaviorJournalCard(journal = journal, onToggleHabit = onToggleJournalHabit)
            }
            item(key = "health_trends_$pageDate", contentType = "trends") {
                TrendChartSection(
                    trendHistory = trendHistory,
                    baselineRestingHrBpm = null
                )
            }
            return@LazyColumn
        }

        // Heart Activity + Concentric Body Activity Rings Card
        item(key = "health_activity_$pageDate", contentType = "activityCard") {
            val explainStrain = remember(telemetry, localizedRes, onShowExplanation) {
                {
                    onShowExplanation(
                        CalculationExplanation(
                            title = localizedRes.getString(R.string.explain_strain_title),
                            liveValue = strainValue?.let {
                                String.format(Locale.US, "%.1f / 100", it)
                            } ?: "—",
                            formulaSummary = localizedRes.getString(R.string.explain_strain_formula),
                            baselineStatus = score?.baseline?.status ?: BaselineStatus.CALIBRATING,
                            baselineDaysAvailable = score?.baseline?.daysAvailable ?: 0,
                            lastSynced = telemetry?.lastSyncedInstant,
                            factors = score?.explanation?.strainFactors.orEmpty()
                        )
                    )
                }
            }
            val explainRings = remember(telemetry, selectedRing, cardioPct, strengthPct, flexibilityPct, localizedRes, onShowExplanation) {
                {
                    onShowExplanation(
                        CalculationExplanation(
                            title = localizedRes.getString(R.string.explain_rings_title),
                            liveValue = when (selectedRing) {
                                ActivityRing.CARDIO -> "$cardioPct%"
                                ActivityRing.STRENGTH -> "$strengthPct%"
                                ActivityRing.FLEXIBILITY -> "$flexibilityPct%"
                            },
                            formulaSummary = localizedRes.getString(R.string.explain_rings_formula),
                            baselineStatus = score?.baseline?.status ?: BaselineStatus.CALIBRATING,
                            baselineDaysAvailable = score?.baseline?.daysAvailable ?: 0,
                            lastSynced = telemetry?.lastSyncedInstant,
                            factors = listOf(
                                ScoreComponentDelta(
                                    localizedRes.getString(R.string.health_ring_cardio),
                                    "$cardioPct%",
                                    "100 max",
                                    strainValue?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                    0.0
                                ),
                                ScoreComponentDelta(
                                    localizedRes.getString(R.string.health_ring_strength),
                                    "$strengthPct%",
                                    localizedRes.getString(R.string.health_ring_target_strength),
                                    "${telemetry?.exerciseMinutes ?: 0}m",
                                    0.0
                                ),
                                ScoreComponentDelta(
                                    localizedRes.getString(R.string.health_ring_flexibility),
                                    "$flexibilityPct%",
                                    localizedRes.getString(R.string.health_ring_target_flex),
                                    score?.sleepScore?.let { "$it%" } ?: "—",
                                    0.0
                                )
                            )
                        )
                    )
                }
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
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Heart Activity (Daily Load)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = lString(R.string.health_heart_activity),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.inkPrimary,
                                    maxLines = 2,
                                    softWrap = true,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = lString(R.string.cd_explain_heart_activity),
                                    tint = palette.inkMuted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable(onClick = explainStrain)
                                )
                            }

                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = strainValue?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                    style = CardDisplayStyle,
                                    color = palette.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.alignByBaseline()
                                )
                                if (strainValue != null) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "/ 100",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.alignByBaseline()
                                    )
                                }
                            }
                        }
                        Text(
                            text = lString(R.string.health_strain_scale_fmt, strainBand),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            softWrap = true,
                            maxLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    HeartActivityBubbleTracks(
                        restingBpm = telemetry?.effectiveRestingHrBpm,
                        avgBpm = telemetry?.avgHrBpm,
                        maxBpm = telemetry?.maxHrBpm?.toDouble()
                    )

                    HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

                    // Body Activity Concentric Rings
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
                                text = lString(R.string.health_body_activity),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = lString(R.string.cd_explain_body_activity),
                                tint = palette.inkMuted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable(onClick = explainRings)
                            )
                        }
                        Text(
                            text = selectedRing.localizedLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.size(192.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BodyActivityRingsCanvas(
                                cardioTarget = cardioPct / 100f,
                                strengthTarget = strengthPct / 100f,
                                flexTarget = flexibilityPct / 100f,
                                trackColor = palette.hairline,
                                cardioColor = palette.ringCardio,
                                strengthColor = palette.ringStrength,
                                flexColor = palette.ringFlexibility,
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val centerPct = when (selectedRing) {
                                    ActivityRing.CARDIO -> cardioPct
                                    ActivityRing.STRENGTH -> strengthPct
                                    ActivityRing.FLEXIBILITY -> flexibilityPct
                                }
                                Text(
                                    text = "$centerPct%",
                                    style = TabularNumberStyle.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 26.sp
                                    ),
                                    color = palette.inkPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = selectedRing.localizedLabel(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RingLegendChip(
                            label = lString(R.string.health_ring_cardio),
                            pct = cardioPct,
                            color = palette.ringCardio,
                            selected = selectedRing == ActivityRing.CARDIO,
                            onClick = { selectedRing = ActivityRing.CARDIO },
                            modifier = Modifier.weight(1f)
                        )
                        RingLegendChip(
                            label = lString(R.string.health_ring_strength),
                            pct = strengthPct,
                            color = palette.ringStrength,
                            selected = selectedRing == ActivityRing.STRENGTH,
                            onClick = { selectedRing = ActivityRing.STRENGTH },
                            modifier = Modifier.weight(1f)
                        )
                        RingLegendChip(
                            label = lString(R.string.health_ring_flex_short),
                            pct = flexibilityPct,
                            color = palette.ringFlexibility,
                            selected = selectedRing == ActivityRing.FLEXIBILITY,
                            onClick = { selectedRing = ActivityRing.FLEXIBILITY },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Compact Wellness Status Rows Card
        item(key = "health_rows_$pageDate", contentType = "wellnessRows") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                shadowElevation = if (palette.isDark) 0.dp else 2.dp,
                border = BorderStroke(0.5.dp, palette.hairline)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    WellnessRow(
                        label = lString(R.string.health_sleep_row),
                        value = telemetry?.sleepDurationMinutes?.let { "${it / 60}h ${it % 60}m" } ?: "—",
                        detail = telemetry?.sleepStages?.takeIf { it.hasStages }?.let {
                            lString(R.string.health_sleep_stages_fmt, it.deepMinutes, it.remMinutes)
                        } ?: lString(R.string.health_no_stages)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = palette.hairline, thickness = 0.5.dp)
                    WellnessRow(
                        label = lString(R.string.health_rhr_row),
                        value = telemetry?.effectiveRestingHrBpm?.let {
                            String.format(Locale.US, "%.1f bpm", it)
                        } ?: "—",
                        detail = telemetry?.restingHrSource?.localizedTag() ?: lString(R.string.health_awaiting_samples)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = palette.hairline, thickness = 0.5.dp)
                    val bp = if (telemetry?.latestSystolicMmHg != null && telemetry.latestDiastolicMmHg != null) {
                        String.format(Locale.US, "%.0f/%.0f mmHg", telemetry.latestSystolicMmHg, telemetry.latestDiastolicMmHg)
                    } else "—"
                    val bpTime = telemetry?.latestBpEpochMs?.let {
                        lString(
                            R.string.health_bp_latest_fmt,
                            BP_TIME_FORMATTER.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
                        )
                    } ?: lString(R.string.health_no_readings)
                    WellnessRow(label = lString(R.string.health_bp_row), value = bp, detail = bpTime)
                }
            }
        }

        item(key = "health_sleep_need_$pageDate", contentType = "sleepNeed") {
            SleepNeedCard(sleepNeed = sleepNeed)
        }

        item(key = "health_cardio_$pageDate", contentType = "cardioPoints") {
            WeeklyCardioPointsCard(result = cardioPoints)
        }

        item(key = "health_journal_$pageDate", contentType = "journal") {
            BehaviorJournalCard(journal = journal, onToggleHabit = onToggleJournalHabit)
        }

        if (!hideCalorieTargets) {
            item(key = "health_nutrition_$pageDate", contentType = "nutritionCard") {
                NutritionDetailCard(
                    foodSummary = foodSummary,
                    targets = nutritionTargets,
                    onLogFood = onOpenAddFood,
                    onEditTargets = onOpenNutritionTargets,
                    onDeleteFood = onDeleteFood
                )
            }
        }

        item(key = "health_trends_$pageDate", contentType = "trends") {
            TrendChartSection(
                trendHistory = trendHistory,
                baselineRestingHrBpm = score?.baseline?.restingHr?.mean
            )
        }
    }
}

/**
 * Keeps animated ring State<Float> objects isolated and reads `.value` strictly inside
 * `onDrawBehind` so animations never trigger recomposition of the parent Health card.
 */
@Composable
private fun BodyActivityRingsCanvas(
    cardioTarget: Float,
    strengthTarget: Float,
    flexTarget: Float,
    trackColor: Color,
    cardioColor: Color,
    strengthColor: Color,
    flexColor: Color,
    modifier: Modifier = Modifier
) {
    val animCardio = animateFloatAsState(cardioTarget, tween(420), label = "cardioRing")
    val animStrength = animateFloatAsState(strengthTarget, tween(420), label = "strengthRing")
    val animFlex = animateFloatAsState(flexTarget, tween(420), label = "flexRing")

    Spacer(
        modifier = modifier.drawWithCache {
            val strokePx = 10.dp.toPx()
            val gapPx = 5.dp.toPx()
            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val insets = floatArrayOf(0f, strokePx + gapPx, (strokePx + gapPx) * 2f)
            val topLefts = Array(3) { i ->
                val d = (size.minDimension - strokePx - insets[i] * 2f).coerceAtLeast(16f)
                Offset((size.width - d) / 2f, (size.height - d) / 2f)
            }
            val sizes = Array(3) { i ->
                val d = (size.minDimension - strokePx - insets[i] * 2f).coerceAtLeast(16f)
                Size(d, d)
            }
            val colors = arrayOf(cardioColor, strengthColor, flexColor)

            onDrawBehind {
                val fracs = floatArrayOf(animCardio.value, animStrength.value, animFlex.value)
                for (i in 0..2) {
                    drawArc(
                        color = trackColor,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLefts[i],
                        size = sizes[i],
                        style = stroke
                    )
                    if (fracs[i] > 0f) {
                        drawArc(
                            color = colors[i],
                            startAngle = 135f,
                            sweepAngle = (270f * fracs[i]).coerceIn(6f, 270f),
                            useCenter = false,
                            topLeft = topLefts[i],
                            size = sizes[i],
                            style = stroke
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun HeartActivityBubbleTracks(
    restingBpm: Double?,
    avgBpm: Double?,
    maxBpm: Double?
) {
    val palette = LocalPulseVaultColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BubbleTrackRow(label = lString(R.string.health_track_resting), valueBpm = restingBpm, dotColor = palette.ringFlexibility, minBpm = 40.0, maxBpm = 180.0)
        BubbleTrackRow(label = lString(R.string.health_track_average), valueBpm = avgBpm, dotColor = palette.accent, minBpm = 40.0, maxBpm = 180.0)
        BubbleTrackRow(label = lString(R.string.health_track_workout), valueBpm = maxBpm, dotColor = palette.hrActiveBar, minBpm = 40.0, maxBpm = 180.0)
    }
}

@Composable
private fun BubbleTrackRow(
    label: String,
    valueBpm: Double?,
    dotColor: Color,
    minBpm: Double,
    maxBpm: Double
) {
    val palette = LocalPulseVaultColors.current
    val trackColor = palette.hairline
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(64.dp)
        )
        Spacer(
            modifier = Modifier
                .weight(1f)
                .height(18.dp)
                .drawWithCache {
                    val midY = size.height / 2f
                    val trackWidth = 6.dp.toPx()
                    val haloColor = dotColor.copy(alpha = 0.25f)
                    val haloR = 9.dp.toPx()
                    val dotR = 5.dp.toPx()
                    val dotCenter = valueBpm?.let {
                        val frac = ((it - minBpm) / (maxBpm - minBpm)).coerceIn(0.05, 0.95).toFloat()
                        Offset(frac * size.width, midY)
                    }
                    onDrawBehind {
                        drawLine(
                            color = trackColor,
                            start = Offset(0f, midY),
                            end = Offset(size.width, midY),
                            strokeWidth = trackWidth,
                            cap = StrokeCap.Round
                        )
                        if (dotCenter != null) {
                            drawCircle(color = haloColor, radius = haloR, center = dotCenter)
                            drawCircle(color = dotColor, radius = dotR, center = dotCenter)
                        }
                    }
                }
        )
        Text(
            text = valueBpm?.let { String.format(Locale.US, "%.0f bpm", it) } ?: "—",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkPrimary,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 64.dp)
        )
    }
}

@Composable
private fun RingLegendChip(
    label: String,
    pct: Int,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) palette.cardSubtle else Color.Transparent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, if (selected) color.copy(alpha = 0.65f) else palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "$pct%",
                style = TabularNumberStyle.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.inkPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun WellnessRow(
    label: String,
    value: String,
    detail: String
) {
    val palette = LocalPulseVaultColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary, maxLines = 1, softWrap = false)
            Text(text = detail, style = MaterialTheme.typography.labelSmall, color = palette.inkMuted, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = value,
            style = TabularNumberStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = palette.inkPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}
