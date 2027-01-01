package com.pulsevault.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.model.DailyTrendPoint
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class TrendWindow(val days: Int) {
    DAYS_7(7),
    DAYS_14(14)
}

@Composable
private fun TrendWindow.localizedLabel(): String = when (this) {
    TrendWindow.DAYS_7 -> lString(R.string.trend_window_7d)
    TrendWindow.DAYS_14 -> lString(R.string.trend_window_14d)
}

private enum class TrendMetric(val isBar: Boolean) {
    RHR(isBar = false),
    SLEEP(isBar = true),
    STEPS(isBar = true),
    STRAIN(isBar = false)
}

@Composable
private fun TrendMetric.localizedLabel(): String = when (this) {
    TrendMetric.RHR -> lString(R.string.trend_metric_rhr)
    TrendMetric.SLEEP -> lString(R.string.trend_metric_sleep)
    TrendMetric.STEPS -> lString(R.string.trend_metric_steps)
    TrendMetric.STRAIN -> lString(R.string.trend_metric_strain)
}

private val DATE_LABEL_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")

@Composable
fun TrendChartSection(
    trendHistory: List<DailyTrendPoint>,
    baselineRestingHrBpm: Double?,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    var selectedWindow by remember { mutableStateOf(TrendWindow.DAYS_7) }
    var selectedMetric by remember { mutableStateOf(TrendMetric.RHR) }

    val windowPoints = remember(trendHistory, selectedWindow) {
        trendHistory.takeLast(selectedWindow.days)
    }
    val values: List<Double?> = remember(windowPoints, selectedMetric) {
        windowPoints.map { point ->
            when (selectedMetric) {
                TrendMetric.RHR -> point.restingHrBpm
                TrendMetric.SLEEP -> point.sleepMinutes?.let { it / 60.0 }
                TrendMetric.STEPS -> point.stepsCount?.toDouble()
                TrendMetric.STRAIN -> point.strainScore
            }
        }
    }
    val nonNullValues = values.filterNotNull()
    val seriesColor = when (selectedMetric) {
        TrendMetric.RHR -> palette.accent
        TrendMetric.SLEEP -> palette.ringCardio
        TrendMetric.STEPS -> palette.ringFlexibility
        TrendMetric.STRAIN -> palette.hrActiveBar
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lString(R.string.trend_title_fmt, windowPoints.size, selectedWindow.days),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 2,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrendWindow.entries.forEach { window ->
                        SmallToggleChip(
                            label = window.localizedLabel(),
                            selected = selectedWindow == window,
                            onClick = { selectedWindow = window }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TrendMetric.entries.forEach { metric ->
                    SmallToggleChip(
                        label = metric.localizedLabel(),
                        selected = selectedMetric == metric,
                        onClick = { selectedMetric = metric }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (nonNullValues.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = lString(R.string.trend_empty_fmt, selectedMetric.localizedLabel()),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkMuted
                    )
                }
            } else {
                val rawMin = nonNullValues.minOrNull() ?: 0.0
                val rawMax = nonNullValues.maxOrNull() ?: 1.0
                val minVal = if (selectedMetric.isBar) 0.0 else (rawMin - 2.0).coerceAtLeast(0.0)
                val maxVal = when {
                    selectedMetric == TrendMetric.STRAIN -> maxOf(100.0, rawMax)
                    maxOf(rawMax, baselineRestingHrBpm ?: 0.0) <= minVal -> minVal + 10.0
                    selectedMetric == TrendMetric.RHR && baselineRestingHrBpm != null ->
                        maxOf(rawMax, baselineRestingHrBpm) + 2.0
                    else -> rawMax * 1.1
                }
                val baselineLine = if (selectedMetric == TrendMetric.RHR) baselineRestingHrBpm else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = lString(R.string.trend_max_fmt, formatAxisValue(selectedMetric, rawMax)),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (baselineLine != null) {
                        Text(
                            text = lString(R.string.trend_base_fmt, baselineLine),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        Text(
                            text = lString(R.string.trend_min_fmt, formatAxisValue(selectedMetric, rawMin)),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val gridColor = palette.hairline
                val baseLineColor = palette.accent.copy(alpha = 0.55f)
                val isBarChart = selectedMetric.isBar
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val padY = 6.dp.toPx()
                            val plotH = (h - padY * 2).coerceAtLeast(1f)
                            val span = (maxVal - minVal).coerceAtLeast(1e-6)
                            val gridStrokeWidth = 1.dp.toPx()
                            val gridYs = floatArrayOf(padY, padY + 0.5f * plotH, padY + plotH)

                            fun yFor(v: Double): Float {
                                val norm = ((v - minVal) / span).coerceIn(0.0, 1.0)
                                return (h - padY - norm * plotH).toFloat()
                            }

                            val baseY = baselineLine?.let { yFor(it) }
                            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                            val count = values.size

                            val bars = if (isBarChart) {
                                val slotWidth = w / maxOf(count, 1)
                                val barWidth = (slotWidth * 0.52f).coerceAtMost(24.dp.toPx())
                                val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
                                val bottomY = h - padY
                                values.mapIndexedNotNull { index, value ->
                                    value?.let {
                                        val topY = yFor(it)
                                        Triple(
                                            Offset(index * slotWidth + (slotWidth - barWidth) / 2f, topY),
                                            Size(barWidth, (bottomY - topY).coerceAtLeast(3f)),
                                            corner
                                        )
                                    }
                                }
                            } else {
                                emptyList()
                            }

                            val linePath = Path()
                            val points = ArrayList<Offset>(count)
                            val lineStroke = Stroke(
                                width = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                            val dotRadius = 4.dp.toPx()
                            if (!isBarChart) {
                                val stepX = if (count <= 1) 0f else w / (count - 1)
                                var started = false
                                values.forEachIndexed { index, value ->
                                    if (value != null) {
                                        val x = if (count <= 1) w / 2f else index * stepX
                                        val y = yFor(value)
                                        points.add(Offset(x, y))
                                        if (!started) {
                                            linePath.moveTo(x, y)
                                            started = true
                                        } else {
                                            linePath.lineTo(x, y)
                                        }
                                    }
                                }
                            }

                            onDrawBehind {
                                for (gy in gridYs) {
                                    drawLine(
                                        color = gridColor,
                                        start = Offset(0f, gy),
                                        end = Offset(w, gy),
                                        strokeWidth = gridStrokeWidth
                                    )
                                }
                                if (baseY != null) {
                                    drawLine(
                                        color = baseLineColor,
                                        start = Offset(0f, baseY),
                                        end = Offset(w, baseY),
                                        strokeWidth = gridStrokeWidth,
                                        pathEffect = dashEffect
                                    )
                                }
                                if (isBarChart) {
                                    for ((topLeft, barSize, corner) in bars) {
                                        drawRoundRect(
                                            color = seriesColor,
                                            topLeft = topLeft,
                                            size = barSize,
                                            cornerRadius = corner
                                        )
                                    }
                                } else {
                                    if (points.size >= 2) {
                                        drawPath(path = linePath, color = seriesColor, style = lineStroke)
                                    }
                                    for (pt in points) {
                                        drawCircle(color = seriesColor, radius = dotRadius, center = pt)
                                    }
                                }
                            }
                        }
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = windowPoints.firstOrNull()?.date?.format(DATE_LABEL_FORMATTER) ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    if (windowPoints.size < 2) {
                        Text(
                            text = lString(R.string.trend_sync_daily),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    } else {
                        Text(
                            text = windowPoints.lastOrNull()?.date?.format(DATE_LABEL_FORMATTER) ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val bgColor = if (selected) palette.accentContainer else Color.Transparent
    val borderColor = if (selected) palette.accent.copy(alpha = 0.5f) else palette.hairline
    val textColor = if (selected) palette.accent else palette.inkSecondary

    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = label,
            style = TabularNumberStyle.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 11.sp
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

private fun formatAxisValue(metric: TrendMetric, value: Double): String = when (metric) {
    TrendMetric.RHR -> String.format(Locale.US, "%.1f bpm", value)
    TrendMetric.SLEEP -> String.format(Locale.US, "%.1f h", value)
    TrendMetric.STEPS -> String.format(Locale.US, "%.0f", value)
    TrendMetric.STRAIN -> String.format(Locale.US, "%.1f", value)
}
