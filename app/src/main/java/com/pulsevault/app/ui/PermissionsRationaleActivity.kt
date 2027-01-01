package com.pulsevault.app.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.core.i18n.localizedName
import com.pulsevault.app.data.settings.SharedPrefsAppSettingsStore
import com.pulsevault.app.model.BiometricMetric
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.PulseVaultTheme

/**
 * Required rationale screen launched by Health Connect on Android 13 and below
 * (`ACTION_SHOW_PERMISSIONS_RATIONALE`) and via `ViewPermissionUsageActivity`
 * alias on Android 14+ (`VIEW_PERMISSION_USAGE`).
 */
class PermissionsRationaleActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val language = SharedPrefsAppSettingsStore.readLanguage(newBase)
        super.attachBaseContext(LocaleHelper.wrapContext(newBase, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings = remember { SharedPrefsAppSettingsStore(this).load() }
            val localizedResources = remember(settings.language) {
                LocaleHelper.localizedResources(this@PermissionsRationaleActivity, settings.language)
            }
            CompositionLocalProvider(LocalLocalizedResources provides localizedResources) {
                PulseVaultTheme(themeMode = settings.themeMode) {
                    RationaleContent(onClose = { finish() })
                }
            }
        }
    }
}

@Composable
private fun RationaleContent(onClose: () -> Unit) {
    val palette = LocalPulseVaultColors.current
    Scaffold(modifier = Modifier.fillMaxSize(), containerColor = Color.Transparent) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(palette.gradientStops))
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = lString(R.string.rationale_title),
                style = MaterialTheme.typography.titleLarge,
                color = palette.onGradientPrimary
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.warningBg,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = lString(R.string.not_medical_device_short),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.warningText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = lString(R.string.rationale_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, palette.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = lString(R.string.rationale_guarantees_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.inkPrimary
                    )
                    Text(lString(R.string.rationale_guarantee_1), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    Text(lString(R.string.rationale_guarantee_2), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    Text(lString(R.string.rationale_guarantee_3), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    Text(lString(R.string.rationale_guarantee_4), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    Text(lString(R.string.rationale_guarantee_5), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, palette.hairline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(lString(R.string.rationale_data_types_title), style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                    Spacer(modifier = Modifier.height(2.dp))
                    BiometricMetric.entries
                        .filter { metric ->
                            com.pulsevault.app.BuildConfig.INCLUDE_SPO2_AND_BP ||
                                (metric != BiometricMetric.SPO2 && metric != BiometricMetric.BLOOD_PRESSURE)
                        }
                        .forEach { metric ->
                        Text(
                            text = "• ${metric.localizedName()} (${metric.unit})",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.cardSurface,
                    contentColor = palette.inkPrimary
                )
            ) {
                Text(lString(R.string.common_close_button), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
