package com.pulsevault.app

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.LocaleHelper
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.core.security.BiometricLockHelper
import com.pulsevault.app.data.local.KeystoreExceptionClassifier
import com.pulsevault.app.data.local.PulseVaultDatabase
import com.pulsevault.app.data.settings.AppThemeMode
import com.pulsevault.app.data.settings.SharedPrefsAppSettingsStore
import com.pulsevault.app.ui.PulseVaultApp
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.PulseVaultTheme
import com.pulsevault.app.viewmodel.DashboardViewModel

class MainActivity : FragmentActivity() {

    private val dashboardViewModel: DashboardViewModel by viewModels {
        DashboardViewModel.factory(applicationContext)
    }

    override fun attachBaseContext(newBase: Context) {
        val language = SharedPrefsAppSettingsStore.readLanguage(newBase)
        super.attachBaseContext(LocaleHelper.wrapContext(newBase, language))
    }

    override fun onStop() {
        super.onStop()
        com.pulsevault.app.widget.WidgetRefreshHelper.refreshAllAsync(applicationContext)
    }

    private fun checkDatabaseKeyLost(): Boolean {
        return runCatching {
            PulseVaultDatabase.getInstance(applicationContext)
        }.exceptionOrNull()?.let { error ->
            KeystoreExceptionClassifier.isKeyLoss(error)
        } ?: false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            var keystoreLost by remember { mutableStateOf(checkDatabaseKeyLost()) }
            val fallbackSettings = remember { SharedPrefsAppSettingsStore(applicationContext).load() }

            if (keystoreLost) {
                val localizedResources = remember(fallbackSettings.language) {
                    LocaleHelper.localizedResources(this@MainActivity, fallbackSettings.language)
                }
                CompositionLocalProvider(LocalLocalizedResources provides localizedResources) {
                    PulseVaultTheme(themeMode = fallbackSettings.themeMode) {
                        KeystoreRecoveryScreen(
                            onResetDatabase = {
                                PulseVaultDatabase.resetCorruptedDatabase(applicationContext)
                                keystoreLost = checkDatabaseKeyLost()
                            }
                        )
                    }
                }
                return@setContent
            }

            MainActivityContent(
                activity = this@MainActivity,
                dashboardViewModel = dashboardViewModel,
                onUpdateEdgeToEdge = { isDark ->
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = if (isDark) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        }
                    )
                }
            )
        }
    }
}

@Composable
private fun MainActivityContent(
    activity: FragmentActivity,
    dashboardViewModel: DashboardViewModel,
    onUpdateEdgeToEdge: (Boolean) -> Unit
) {
    val appSettings by dashboardViewModel.appSettings.collectAsStateWithLifecycle()
    val localizedResources = remember(appSettings.language) {
        LocaleHelper.localizedResources(activity, appSettings.language)
    }
    var isUnlocked by remember { mutableStateOf(!appSettings.appLockEnabled) }
    var lockError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(appSettings.blockScreenshots) {
        if (appSettings.blockScreenshots) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    LaunchedEffect(appSettings.themeMode) {
        onUpdateEdgeToEdge(appSettings.themeMode == AppThemeMode.DARK_MINIMAL)
    }

    LaunchedEffect(appSettings.appLockEnabled) {
        if (!appSettings.appLockEnabled) {
            isUnlocked = true
            lockError = null
        } else if (!isUnlocked) {
            BiometricLockHelper.authenticate(
                activity = activity,
                title = localizedResources.getString(R.string.biometric_prompt_title),
                subtitle = localizedResources.getString(R.string.biometric_prompt_subtitle),
                onSuccess = {
                    isUnlocked = true
                    lockError = null
                },
                onFailure = { message ->
                    lockError = message
                }
            )
        }
    }

    CompositionLocalProvider(LocalLocalizedResources provides localizedResources) {
        PulseVaultTheme(themeMode = appSettings.themeMode) {
            if (appSettings.appLockEnabled && !isUnlocked) {
                val palette = LocalPulseVaultColors.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(palette.gradientStops)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = lString(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = palette.onGradientPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = lockError ?: lString(R.string.lock_subtitle_default),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onGradientSecondary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                BiometricLockHelper.authenticate(
                                    activity = activity,
                                    title = localizedResources.getString(R.string.biometric_prompt_title),
                                    subtitle = localizedResources.getString(R.string.biometric_prompt_subtitle),
                                    onSuccess = {
                                        isUnlocked = true
                                        lockError = null
                                    },
                                    onFailure = { message -> lockError = message }
                                )
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.cardSurface,
                                contentColor = palette.inkPrimary
                            )
                        ) {
                            Text(
                                text = lString(R.string.lock_unlock_button),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else if (!appSettings.adultAttestationAccepted) {
                AdultAttestationScreen(
                    onAccept = dashboardViewModel::acceptAdultAttestation
                )
            } else {
                PulseVaultApp(viewModel = dashboardViewModel)
            }
        }
    }
}

@Composable
private fun KeystoreRecoveryScreen(onResetDatabase: () -> Unit) {
    val palette = LocalPulseVaultColors.current
    var showConfirmDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBrush)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.cardSurface,
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = lString(R.string.app_name),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = lString(R.string.keystore_recovery_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = lString(R.string.keystore_recovery_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                Button(
                    onClick = { showConfirmDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(
                        text = lString(R.string.keystore_recovery_button),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = palette.cardSurface,
            title = {
                Text(
                    text = lString(R.string.keystore_reset_confirm_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = lString(R.string.keystore_reset_confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onResetDatabase()
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.dangerText,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(
                        text = lString(R.string.keystore_reset_confirm_action),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text(
                        text = lString(R.string.common_cancel),
                        color = palette.inkSecondary
                    )
                }
            }
        )
    }
}

@Composable
private fun AdultAttestationScreen(onAccept: () -> Unit) {
    val palette = LocalPulseVaultColors.current
    var checked by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.backgroundBrush)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.cardSurface,
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = lString(R.string.app_name),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = lString(R.string.attestation_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = lString(R.string.attestation_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { checked = it }
                    )
                    Text(
                        text = lString(R.string.attestation_checkbox),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary,
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp)
                    )
                }
                Button(
                    onClick = onAccept,
                    enabled = checked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = androidx.compose.ui.graphics.Color.White
                    )
                ) {
                    Text(
                        text = lString(R.string.attestation_continue),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    text = lString(R.string.emergency_footer_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
            }
        }
    }
}
