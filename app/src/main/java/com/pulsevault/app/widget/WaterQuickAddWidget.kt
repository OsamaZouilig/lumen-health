package com.pulsevault.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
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
import com.pulsevault.app.core.units.UnitFormatter
import com.pulsevault.app.data.local.PulseVaultDatabase
import com.pulsevault.app.data.local.WaterIntakeEntity
import com.pulsevault.app.data.settings.SharedPrefsAppSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class QuickAddWaterActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val settings = SharedPrefsAppSettingsStore(appContext).load()
            if (settings.appLockEnabled && !settings.allowWidgetsWhileLocked) return@withContext
            val (smallAddMl, _) = UnitFormatter.quickAddAmountsMl(settings.unitSystem)
            val dao = try {
                PulseVaultDatabase.getInstance(appContext).pulseVaultDao()
            } catch (_: com.pulsevault.app.data.local.KeystoreKeyLostException) {
                return@withContext
            }
            dao.insertWaterEntry(
                WaterIntakeEntity(
                    date = LocalDate.now().toString(),
                    amountMl = smallAddMl,
                    loggedEpochMs = System.currentTimeMillis(),
                    source = "WIDGET"
                )
            )
            WidgetRefreshHelper.refreshAll(appContext)
        }
    }
}

class WaterQuickAddWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = WidgetDataLoader.load(context)
        val res = data.resources
        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(WidgetPalette.CardSurface)
                    .cornerRadius(20.dp)
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp)
            ) {
                val safeGoal = data.waterGoalMl.coerceAtLeast(1)
                val progress = (data.waterIntakeMl.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)
                val pct = (progress * 100f).toInt()

                // Header row: localized title + percentage pill
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = res.getString(R.string.widget_water_label),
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
                                text = "$pct%",
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.Accent),
                                    fontSize = 11.sp,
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
                    val valueStr = UnitFormatter.formatWater(data.waterIntakeMl, data.unitSystem)
                    val goalStr = UnitFormatter.formatWater(data.waterGoalMl, data.unitSystem)
                    val (addLabel, _) = UnitFormatter.quickAddLabels(data.unitSystem)

                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = valueStr,
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.InkPrimary),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = " / $goalStr",
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.InkSecondary),
                                    fontSize = 12.sp
                                ),
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = GlanceModifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = progress,
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .cornerRadius(4.dp),
                            color = ColorProvider(WidgetPalette.Accent),
                            backgroundColor = ColorProvider(WidgetPalette.TrackBg)
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = res.getString(R.string.widget_water_goal_short, goalStr),
                            style = TextStyle(
                                color = ColorProvider(WidgetPalette.InkSecondary),
                                fontSize = 11.sp
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Box(
                            modifier = GlanceModifier
                                .background(WidgetPalette.PillBg)
                                .cornerRadius(16.dp)
                                .clickable(actionRunCallback<QuickAddWaterActionCallback>())
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = addLabel,
                                style = TextStyle(
                                    color = ColorProvider(WidgetPalette.Accent),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

class WaterQuickAddWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WaterQuickAddWidget()
}
