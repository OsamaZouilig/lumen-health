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
import androidx.glance.appwidget.LinearProgressIndicator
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
import java.text.NumberFormat
import java.util.Locale

class DailySummaryWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetDataLoader.load(context)
        val res = data.resources
        val nf = NumberFormat.getIntegerInstance(Locale.US)
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetPalette.CardSurface)
                    .cornerRadius(20.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp)
            ) {
                val strainText = data.strainScore?.let { String.format(Locale.US, "%.1f/100", it) } ?: "—"

                // Header row: localized title + strain pill
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = res.getString(R.string.widget_daily_label),
                        style = TextStyle(
                            color = ColorProvider(WidgetPalette.Accent),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (!data.isLocked) {
                        Box(
                            modifier = GlanceModifier
                                .background(WidgetPalette.PillBg)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = res.getString(R.string.widget_strain_short, strainText),
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.Accent),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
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
                            color = ColorProvider(WidgetPalette.InkPrimary),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Spacer(modifier = GlanceModifier.defaultWeight())
                } else {
                    val steps = data.stepsCount ?: 0L
                    val stepsGoal = 8_000f
                    val stepsProgress = (steps.toFloat() / stepsGoal).coerceIn(0f, 1f)
                    val stepsLabel = data.stepsCount?.let { nf.format(it) } ?: "—"

                    val kcalTarget = data.caloriesTarget.coerceAtLeast(1)
                    val kcalProgress = (data.caloriesConsumed.toFloat() / kcalTarget.toFloat()).coerceIn(0f, 1f)
                    val kcalText = "${nf.format(data.caloriesConsumed)} / ${nf.format(kcalTarget)} kcal"

                    // Steps section + progress bar
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = res.getString(R.string.metric_steps),
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.InkSecondary),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Text(
                                text = "$stepsLabel / 8,000",
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.InkPrimary),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = stepsProgress,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .cornerRadius(3.dp),
                            color = ColorProvider(WidgetPalette.StepsBar),
                            backgroundColor = ColorProvider(WidgetPalette.TrackBg)
                        )
                    }

                    if (!data.hideCalorieTargets) {
                        Spacer(modifier = GlanceModifier.defaultWeight())

                        // Calories section + progress bar
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = res.getString(R.string.widget_calories_label),
                                    style = TextStyle(
                                        color = ColorProvider(WidgetPalette.InkSecondary),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    maxLines = 1,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                                Text(
                                    text = kcalText,
                                    style = TextStyle(
                                        color = ColorProvider(WidgetPalette.InkPrimary),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = kcalProgress,
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .cornerRadius(3.dp),
                                color = ColorProvider(WidgetPalette.CaloriesBar),
                                backgroundColor = ColorProvider(WidgetPalette.TrackBg)
                            )
                        }
                    }
                }
            }
        }
    }
}

class DailySummaryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailySummaryWidget()
}
