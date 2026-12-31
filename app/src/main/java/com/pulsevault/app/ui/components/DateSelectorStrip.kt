package com.pulsevault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Compact lavender date selector header + horizontal day-chip strip synced with
 * Home and Health [androidx.compose.foundation.pager.HorizontalPager].
 */
@Composable
fun DateSelectorStrip(
    selectedDate: LocalDate,
    today: LocalDate,
    availableDates: List<LocalDate>,
    datesWithData: Set<LocalDate>,
    locale: Locale,
    onSelectDate: (LocalDate) -> Unit,
    onSelectToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val fullDateFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEE, MMM d", locale)
    }
    val dowFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEE", locale)
    }
    val selectedIndex = remember(availableDates, selectedDate) {
        availableDates.indexOf(selectedDate).coerceAtLeast(0)
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedIndex - 3).coerceAtLeast(0)
    )

    LaunchedEffect(selectedIndex, availableDates.size) {
        if (availableDates.isNotEmpty()) {
            val target = (selectedIndex - 3).coerceIn(0, availableDates.lastIndex)
            listState.animateScrollToItem(target)
        }
    }

    val isToday = selectedDate == today
    val canGoPrev = selectedIndex > 0
    val canGoNext = selectedIndex < availableDates.lastIndex
    val todayLabel = lString(R.string.date_today)
    val headerText = if (isToday) {
        "$todayLabel · ${selectedDate.format(fullDateFormatter)}"
    } else {
        selectedDate.format(fullDateFormatter)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1: Compact < date > bar + one-tap Today pill when browsing past days
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                color = palette.onGradientPillBg,
                shape = RoundedCornerShape(50),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clickable(enabled = canGoPrev) {
                                if (canGoPrev) onSelectDate(availableDates[selectedIndex - 1])
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = lString(R.string.date_prev_cd),
                            tint = if (canGoPrev) {
                                palette.onGradientPrimary
                            } else {
                                palette.onGradientSecondary.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = headerText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.onGradientPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clickable(enabled = canGoNext) {
                                if (canGoNext) onSelectDate(availableDates[selectedIndex + 1])
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = lString(R.string.date_next_cd),
                            tint = if (canGoNext) {
                                palette.onGradientPrimary
                            } else {
                                palette.onGradientSecondary.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (!isToday) {
                Surface(
                    modifier = Modifier.clickable(onClick = onSelectToday),
                    color = palette.cardSurface,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Row 2: Horizontal scrollable week/history day chips with stored-data dot indicator
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(
                items = availableDates,
                key = { it.toEpochDay() },
                contentType = { "dayChip" }
            ) { date ->
                val isSelected = date == selectedDate
                val hasData = date in datesWithData
                val chipBg = if (isSelected) palette.cardSurface else Color.White.copy(alpha = 0.14f)
                val chipBorder = if (isSelected) {
                    Color.Transparent
                } else {
                    Color.White.copy(alpha = 0.22f)
                }
                val dowColor = if (isSelected) palette.inkSecondary else palette.onGradientSecondary
                val numColor = if (isSelected) palette.inkPrimary else palette.onGradientPrimary
                val dotColor = if (isSelected) palette.accent else Color.White

                Surface(
                    modifier = Modifier
                        .width(46.dp)
                        .clickable { onSelectDate(date) },
                    color = chipBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.5.dp, chipBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = date.format(dowFormatter).trimEnd('.').take(3),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = dowColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = TabularNumberStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = numColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .background(
                                    color = if (hasData) dotColor else Color.Transparent,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

/**
 * Honest calm empty state shown when browsing a historical date that has no stored
 * snapshot in the encrypted Room database.
 */
@Composable
fun EmptyHistoryDayCard(
    onJumpToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = lString(R.string.date_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = lString(R.string.date_empty_body),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onJumpToToday,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = lString(R.string.date_jump_today),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
