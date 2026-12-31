package com.pulsevault.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.pulsevault.app.MainActivity
import com.pulsevault.app.R
import com.pulsevault.app.domain.wellness.WellnessIntelligence
import java.util.Locale

class RecoverySnapshotWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetDataLoader.load(context)
        val res = data.resources
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetPalette.Background)
                    .cornerRadius(20.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp)
            ) {
                // Header row: localized title + status pill
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = res.getString(R.string.widget_recovery_label),
                        style = TextStyle(
                            color = ColorProvider(WidgetPalette.OnLavender),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (!data.isLocked) {
                        val statusText = if (data.isCalibrating) {
                            res.getString(R.string.widget_calibrating_fmt, data.baselineDaysAvailable)
                        } else {
                            res.getString(R.string.widget_ready)
                        }
                        Box(
                            modifier = GlanceModifier
                                .background(WidgetPalette.FrostedSurface)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = statusText,
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.OnLavender),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                if (data.isLocked) {
                    Text(
                        text = res.getString(R.string.widget_locked_message),
                        style = TextStyle(
                            color = ColorProvider(WidgetPalette.OnLavender),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                } else {
                    val recText = data.recoveryScore?.let { "$it%" }
                        ?: res.getString(R.string.widget_calibrating_fmt, data.baselineDaysAvailable)
                    val recSize = if (data.recoveryScore != null) 30.sp else 18.sp
                    val rhrText = data.restingHrBpm?.let { String.format(Locale.US, "%.1f bpm", it) } ?: "—"

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = recText,
                            style = TextStyle(
                                color = ColorProvider(WidgetPalette.OnLavender),
                                fontSize = recSize,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = res.getString(R.string.home_rhr_label),
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.OnLavenderMuted),
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = rhrText,
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.OnLavender),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    // Balanced frosted footer bar for Sleep Need / Debt
                    val needText = res.getString(
                        R.string.widget_sleep_need_short,
                        WellnessIntelligence.formatDurationHm(data.sleepNeedMinutes)
                    )
                    val debtText = res.getString(
                        R.string.widget_sleep_debt_short,
                        WellnessIntelligence.formatDurationHm(data.sleepDebtMinutes)
                    )
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(WidgetPalette.FrostedSurface)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = needText,
                            style = TextStyle(
                                color = ColorProvider(WidgetPalette.OnLavender),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Text(
                            text = debtText,
                            style = TextStyle(
                                color = ColorProvider(WidgetPalette.OnLavenderMuted),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

class RecoverySnapshotWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecoverySnapshotWidget()
}
