package com.pulsevault.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.domain.wellness.DailyJournal
import com.pulsevault.app.domain.wellness.JournalHabit
import com.pulsevault.app.domain.wellness.SleepNeedResult
import com.pulsevault.app.domain.wellness.WeeklyCardioPointsResult
import com.pulsevault.app.domain.wellness.WellnessIntelligence
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle

@Composable
fun SleepNeedCard(
    sleepNeed: SleepNeedResult,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = lString(R.string.sleep_need_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 2,
                        softWrap = true
                    )
                    Text(
                        text = "${lString(R.string.sleep_debt_label)}: ${WellnessIntelligence.formatDurationHm(sleepNeed.sleepDebtMinutes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sleepNeed.sleepDebtMinutes >= 45) palette.warningText else palette.inkMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = WellnessIntelligence.formatDurationHm(sleepNeed.recommendedMinutes),
                        style = TabularNumberStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = palette.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                    SleepNeedRow(lString(R.string.sleep_need_base), WellnessIntelligence.formatDurationHm(sleepNeed.baseNeedMinutes))
                    SleepNeedRow(lString(R.string.sleep_need_strain), "+${sleepNeed.strainBonusMinutes}m")
                    SleepNeedRow(lString(R.string.sleep_need_debt), "+${sleepNeed.sleepDebtMinutes}m")
                    SleepNeedRow(lString(R.string.sleep_need_nap), "−${sleepNeed.napCreditMinutes}m")
                }
            }
        }
    }
}

@Composable
private fun SleepNeedRow(label: String, value: String) {
    val palette = LocalPulseVaultColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        Text(
            text = value,
            style = TabularNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = palette.inkPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun WeeklyCardioPointsCard(
    result: WeeklyCardioPointsResult,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    var expanded by remember { mutableStateOf(true) }
    val target = result.targetPoints.coerceAtLeast(1)
    val frac = (result.totalPoints.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val animFrac = animateFloatAsState(targetValue = frac, animationSpec = tween(350), label = "cardioPts")

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = lString(R.string.cardio_points_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 2,
                        softWrap = true
                    )
                    Text(
                        text = lString(R.string.cardio_points_active_days, result.activeDaysCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 2,
                        softWrap = true
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = lString(R.string.cardio_points_fmt, result.totalPoints, target),
                        style = TabularNumberStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                        contentDescription = null,
                        tint = palette.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val trackColor = palette.hairline
                    val c1 = palette.ringCardio
                    val c2 = palette.accent
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .drawWithCache {
                                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                                val brush = Brush.horizontalGradient(listOf(c1, c2))
                                onDrawBehind {
                                    drawRoundRect(color = trackColor, size = size, cornerRadius = corner)
                                    val w = (size.width * animFrac.value).coerceIn(0f, size.width)
                                    if (w > 0f) {
                                        drawRoundRect(brush = brush, size = Size(w, size.height), cornerRadius = corner)
                                    }
                                }
                            }
                    )

                    if (result.dailyPoints.isNotEmpty()) {
                        val maxDay = maxOf(
                            result.dailyPoints.maxOfOrNull { it.second } ?: 1,
                            WellnessIntelligence.MAX_DAILY_CARDIO_POINTS
                        ).toFloat()
                        val barColor = palette.ringCardio
                        val emptyColor = palette.hairline
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .drawWithCache {
                                    val count = result.dailyPoints.size
                                    val slotW = size.width / maxOf(count, 1)
                                    val barW = (slotW * 0.50f).coerceAtMost(20.dp.toPx())
                                    val corner = CornerRadius(barW / 2f, barW / 2f)
                                    val specs = result.dailyPoints.mapIndexed { idx, (_, pts) ->
                                        val h = if (pts > 0) {
                                            (size.height * (pts / maxDay)).coerceAtLeast(4.dp.toPx())
                                        } else {
                                            4.dp.toPx()
                                        }
                                        Triple(
                                            Offset(idx * slotW + (slotW - barW) / 2f, size.height - h),
                                            Size(barW, h),
                                            if (pts > 0) barColor else emptyColor
                                        )
                                    }
                                    onDrawBehind {
                                        for ((tl, sz, col) in specs) {
                                            drawRoundRect(color = col, topLeft = tl, size = sz, cornerRadius = corner)
                                        }
                                    }
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BehaviorJournalCard(
    journal: DailyJournal,
    onToggleHabit: (JournalHabit) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    var expanded by remember { mutableStateOf(true) }
    val habits = JournalHabit.entries

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = lString(R.string.journal_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 2,
                        softWrap = true
                    )
                    Text(
                        text = lString(R.string.journal_count_fmt, journal.completedHabits.size, habits.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                    contentDescription = null,
                    tint = palette.inkMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    habits.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { habit ->
                                val active = habit in journal.completedHabits
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onToggleHabit(habit) },
                                    color = if (active) palette.accentContainer else palette.cardSubtle,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        0.5.dp,
                                        if (active) palette.accent else palette.hairline
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = habit.localizedLabel(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (active) palette.accent else palette.inkSecondary,
                                            maxLines = 2,
                                            softWrap = true
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = lString(R.string.emergency_footer_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun JournalHabit.localizedLabel(): String = when (this) {
    JournalHabit.CAFFEINE_AFTER_2PM -> lString(R.string.journal_caffeine)
    JournalHabit.LATE_MEAL -> lString(R.string.journal_late_meal)
    JournalHabit.ALCOHOL -> lString(R.string.journal_alcohol)
    JournalHabit.CREATINE -> lString(R.string.journal_creatine)
    JournalHabit.COLD_EXPOSURE -> lString(R.string.journal_cold)
    JournalHabit.EVENING_STRETCH -> lString(R.string.journal_stretch)
}
