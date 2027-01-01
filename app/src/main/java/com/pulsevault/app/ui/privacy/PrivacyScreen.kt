package com.pulsevault.app.ui.privacy

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.BuildConfig
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.core.i18n.localizedName
import com.pulsevault.app.core.units.UnitSystem
import com.pulsevault.app.data.local.BackupBundle
import com.pulsevault.app.data.local.EncryptedZipBackupManager
import com.pulsevault.app.data.settings.AppLanguage
import java.io.File
import com.pulsevault.app.data.settings.AppSettings
import com.pulsevault.app.data.settings.AppThemeMode
import com.pulsevault.app.domain.ai.AiBackendMode
import com.pulsevault.app.domain.ai.AiConfig
import com.pulsevault.app.domain.ai.ByokOpenAiProvider
import com.pulsevault.app.model.PermissionStatus
import com.pulsevault.app.ui.components.OpenSourceLicensesSheet
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import com.pulsevault.app.viewmodel.AiUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun PrivacyScreen(
    permissionStatuses: List<PermissionStatus>,
    aiUiState: AiUiState,
    appSettings: AppSettings,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateUnitSystem: (UnitSystem) -> Unit,
    onToggleBlockScreenshots: (Boolean) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleAllowWidgetsWhileLocked: (Boolean) -> Unit,
    onToggleHideCalorieTargets: (Boolean) -> Unit,
    onOpenNutritionTargets: () -> Unit,
    onExportJson: suspend () -> String,
    onExportCsv: suspend () -> String,
    onExportBackupBundle: suspend () -> BackupBundle,
    onRestoreBackupBundle: suspend (BackupBundle, Boolean) -> Result<Int>,
    isDemoMode: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    onSaveAiConfig: (AiConfig) -> Unit,
    onTestAiConnection: (AiConfig) -> Unit,
    onInspectOutgoingJson: () -> String,
    onManageAccess: () -> Unit,
    onDeleteAllData: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val context = LocalContext.current
    val localizedRes = LocalLocalizedResources.current
    val scope = rememberCoroutineScope()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showByokConsentDialog by remember { mutableStateOf(false) }
    var showLicensesSheet by remember { mutableStateOf(false) }
    var jsonPreviewText by remember { mutableStateOf<String?>(null) }
    var pendingUnencryptedExportType by remember { mutableStateOf<String?>(null) }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var backupPassword by remember { mutableStateOf("") }
    var backupPasswordConfirm by remember { mutableStateOf("") }
    var backupPasswordError by remember { mutableStateOf<String?>(null) }
    var pendingZipExportPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var restorePassword by remember { mutableStateOf("") }
    var restorePasswordError by remember { mutableStateOf<String?>(null) }
    var pendingRestoreBundle by remember { mutableStateOf<BackupBundle?>(null) }

    var draftMode by remember(aiUiState.config) { mutableStateOf(aiUiState.config.backendMode) }
    var draftOptIn by remember(aiUiState.config) { mutableStateOf(aiUiState.config.byokOptInEnabled) }
    var draftBaseUrl by remember(aiUiState.config) { mutableStateOf(aiUiState.config.baseUrl) }
    var draftModelName by remember(aiUiState.config) { mutableStateOf(aiUiState.config.modelName) }
    var draftApiKey by remember(aiUiState.config) { mutableStateOf(aiUiState.config.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    val draftConfig = AiConfig(
        backendMode = draftMode,
        byokOptInEnabled = draftOptIn,
        baseUrl = draftBaseUrl,
        modelName = draftModelName,
        apiKey = draftApiKey
    )
    val isCleartextHttp = draftBaseUrl.trim().lowercase().startsWith("http://")

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val payload = onExportJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
                onNotify(localizedRes.getString(R.string.snack_export_json_ok))
            } catch (e: Exception) {
                val detail = e.message ?: localizedRes.getString(R.string.snack_export_write_error)
                onNotify(localizedRes.getString(R.string.snack_export_failed, detail))
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val payload = onExportCsv()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }
                onNotify(localizedRes.getString(R.string.snack_export_csv_ok))
            } catch (e: Exception) {
                val detail = e.message ?: localizedRes.getString(R.string.snack_export_write_error)
                onNotify(localizedRes.getString(R.string.snack_export_failed, detail))
            }
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val pwd = pendingZipExportPassword
        pendingZipExportPassword = null
        if (uri == null || pwd == null) {
            pwd?.fill('\u0000')
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val tmpFile = File(context.cacheDir, "lumen_export_${System.currentTimeMillis()}.zip")
            try {
                val bundle = onExportBackupBundle()
                val res = withContext(Dispatchers.IO) {
                    EncryptedZipBackupManager.exportEncryptedZip(
                        bundle = bundle,
                        appVersion = BuildConfig.VERSION_NAME,
                        password = pwd,
                        outputFile = tmpFile
                    )
                }
                if (res.isSuccess) {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            tmpFile.inputStream().use { input -> input.copyTo(out) }
                        }
                    }
                    onNotify(localizedRes.getString(R.string.snack_backup_zip_ok))
                } else {
                    onNotify(res.exceptionOrNull()?.message ?: localizedRes.getString(R.string.snack_export_write_error))
                }
            } catch (e: Exception) {
                onNotify(localizedRes.getString(R.string.snack_export_failed, e.message ?: "error"))
            } finally {
                pwd.fill('\u0000')
                tmpFile.delete()
            }
        }
    }

    val openZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restorePassword = ""
            restorePasswordError = null
            pendingRestoreUri = uri
        }
    }

    if (showLicensesSheet) {
        OpenSourceLicensesSheet(onDismiss = { showLicensesSheet = false })
    }

    if (showBackupPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showBackupPasswordDialog = false
                backupPassword = ""
                backupPasswordConfirm = ""
                backupPasswordError = null
            },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(lString(R.string.backup_zip_dialog_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(lString(R.string.backup_zip_dialog_body), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    OutlinedTextField(
                        value = backupPassword,
                        onValueChange = { backupPassword = it; backupPasswordError = null },
                        label = { Text(lString(R.string.backup_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = backupPasswordConfirm,
                        onValueChange = { backupPasswordConfirm = it; backupPasswordError = null },
                        label = { Text(lString(R.string.backup_password_confirm_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (backupPasswordError != null) {
                        Text(backupPasswordError!!, style = MaterialTheme.typography.labelSmall, color = palette.dangerText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    when {
                        backupPassword.length < EncryptedZipBackupManager.MIN_PASSWORD_LENGTH ->
                            backupPasswordError = localizedRes.getString(R.string.backup_password_short_error)
                        backupPassword != backupPasswordConfirm ->
                            backupPasswordError = localizedRes.getString(R.string.backup_password_mismatch_error)
                        else -> {
                            pendingZipExportPassword = backupPassword.toCharArray()
                            showBackupPasswordDialog = false
                            backupPassword = ""
                            backupPasswordConfirm = ""
                            backupPasswordError = null
                            exportZipLauncher.launch("lumen-health-backup-${LocalDate.now()}.zip")
                        }
                    }
                }) {
                    Text(lString(R.string.backup_zip_continue), color = palette.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBackupPasswordDialog = false
                    backupPassword = ""
                    backupPasswordConfirm = ""
                    backupPasswordError = null
                }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }

    if (pendingRestoreUri != null) {
        AlertDialog(
            onDismissRequest = {
                pendingRestoreUri = null
                restorePassword = ""
                restorePasswordError = null
            },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(lString(R.string.restore_zip_dialog_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(lString(R.string.restore_zip_dialog_body), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it; restorePasswordError = null },
                        label = { Text(lString(R.string.backup_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (restorePasswordError != null) {
                        Text(restorePasswordError!!, style = MaterialTheme.typography.labelSmall, color = palette.dangerText)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingRestoreUri ?: return@TextButton
                    val pwd = restorePassword.toCharArray()
                    scope.launch {
                        val tmpFile = File(context.cacheDir, "lumen_restore_${System.currentTimeMillis()}.zip")
                        try {
                            withContext(Dispatchers.IO) {
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    tmpFile.outputStream().use { out -> input.copyTo(out) }
                                }
                            }
                            val res = withContext(Dispatchers.IO) {
                                EncryptedZipBackupManager.importEncryptedZip(tmpFile, pwd)
                            }
                            res.onSuccess { bundle ->
                                pendingRestoreUri = null
                                restorePassword = ""
                                restorePasswordError = null
                                pendingRestoreBundle = bundle
                            }.onFailure { err ->
                                restorePasswordError = err.message ?: localizedRes.getString(R.string.restore_wrong_password)
                            }
                        } finally {
                            pwd.fill('\u0000')
                            tmpFile.delete()
                        }
                    }
                }) {
                    Text(lString(R.string.restore_zip_unlock), color = palette.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingRestoreUri = null
                    restorePassword = ""
                    restorePasswordError = null
                }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }

    if (pendingRestoreBundle != null) {
        val bundle = pendingRestoreBundle!!
        AlertDialog(
            onDismissRequest = { pendingRestoreBundle = null },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(lString(R.string.restore_confirm_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        lString(R.string.restore_confirm_body_fmt, bundle.snapshots.size, bundle.waterEntries.size, bundle.foodLogs.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    Button(
                        onClick = {
                            pendingRestoreBundle = null
                            scope.launch {
                                onRestoreBackupBundle(bundle, true)
                                    .onSuccess { onNotify(localizedRes.getString(R.string.snack_restore_ok)) }
                                    .onFailure { onNotify(it.message ?: "Restore failed") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.dangerText, contentColor = Color.White)
                    ) {
                        Text(lString(R.string.restore_replace_action), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            pendingRestoreBundle = null
                            scope.launch {
                                onRestoreBackupBundle(bundle, false)
                                    .onSuccess { onNotify(localizedRes.getString(R.string.snack_restore_ok)) }
                                    .onFailure { onNotify(it.message ?: "Restore failed") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(lString(R.string.restore_merge_action), color = palette.accent, maxLines = 1)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingRestoreBundle = null }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }

    if (pendingUnencryptedExportType != null) {
        val kind = pendingUnencryptedExportType!!
        AlertDialog(
            onDismissRequest = { pendingUnencryptedExportType = null },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(lString(R.string.export_plain_warning_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary) },
            text = { Text(lString(R.string.export_plain_warning_body), style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    pendingUnencryptedExportType = null
                    if (kind == "json") {
                        exportJsonLauncher.launch("lumen-health-export-${LocalDate.now()}.json")
                    } else {
                        exportCsvLauncher.launch("lumen-health-export-${LocalDate.now()}.csv")
                    }
                }) {
                    Text(lString(R.string.export_plain_continue), color = palette.warningText, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnencryptedExportType = null }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }

    if (showByokConsentDialog) {
        AlertDialog(
            onDismissRequest = { showByokConsentDialog = false },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(lString(R.string.byok_optin_dialog_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            },
            text = {
                Text(
                    lString(R.string.byok_optin_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showByokConsentDialog = false
                    draftOptIn = true
                }) {
                    Text(lString(R.string.byok_optin_dialog_confirm), color = palette.accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showByokConsentDialog = false }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(lString(R.string.privacy_delete_dialog_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            },
            text = {
                Text(
                    lString(R.string.privacy_delete_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteAllData()
                }) {
                    Text(lString(R.string.privacy_delete_confirm), color = palette.dangerText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }

    if (jsonPreviewText != null) {
        AlertDialog(
            onDismissRequest = { jsonPreviewText = null },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(lString(R.string.privacy_json_preview_title), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        lString(
                            R.string.privacy_json_preview_body_fmt,
                            draftBaseUrl.ifBlank { lString(R.string.privacy_ai_endpoint_placeholder) }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        color = palette.cardSubtle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.hairline)
                    ) {
                        Text(
                            text = jsonPreviewText.orEmpty(),
                            style = TabularNumberStyle.copy(fontSize = 11.sp, lineHeight = 16.sp),
                            color = palette.accent,
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { jsonPreviewText = null }) {
                    Text(lString(R.string.common_close), color = palette.inkPrimary)
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(palette.backgroundBrush),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = statusBarTop + 14.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "privacy_header", contentType = "header") {
            Column {
                Text(
                    text = lString(R.string.app_name),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onGradientSecondary,
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = lString(R.string.privacy_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.onGradientPrimary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        item(key = "privacy_badges", contentType = "card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.warningBg,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = lString(R.string.not_medical_device_full),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = palette.warningText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    VerificationRow(lString(R.string.privacy_badge_network), lString(R.string.privacy_badge_network_val), palette.positiveText, palette.positiveBg)
                    HorizontalDivider(color = palette.hairline)
                    VerificationRow(lString(R.string.privacy_badge_telemetry), lString(R.string.privacy_badge_telemetry_val), palette.positiveText, palette.positiveBg)
                    HorizontalDivider(color = palette.hairline)
                    VerificationRow(lString(R.string.privacy_badge_storage), lString(R.string.privacy_badge_storage_val), palette.accent, palette.accentContainer)
                    HorizontalDivider(color = palette.hairline)
                    VerificationRow(lString(R.string.privacy_badge_backup), lString(R.string.privacy_badge_backup_val), palette.accent, palette.accentContainer)
                }
            }
        }

        // Appearance & Device Security Controls
        item(key = "privacy_appearance", contentType = "card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(lString(R.string.privacy_appearance_security), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(lString(R.string.privacy_language), style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PillChip(
                                label = lString(R.string.lang_system),
                                selected = appSettings.language == AppLanguage.SYSTEM,
                                onClick = { onUpdateLanguage(AppLanguage.SYSTEM) },
                                modifier = Modifier.weight(1f)
                            )
                            PillChip(
                                label = lString(R.string.lang_english),
                                selected = appSettings.language == AppLanguage.EN,
                                onClick = { onUpdateLanguage(AppLanguage.EN) },
                                modifier = Modifier.weight(1f)
                            )
                            PillChip(
                                label = lString(R.string.lang_french),
                                selected = appSettings.language == AppLanguage.FR,
                                onClick = { onUpdateLanguage(AppLanguage.FR) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PillChip(
                                label = lString(R.string.lang_spanish),
                                selected = appSettings.language == AppLanguage.ES,
                                onClick = { onUpdateLanguage(AppLanguage.ES) },
                                modifier = Modifier.weight(1f)
                            )
                            PillChip(
                                label = lString(R.string.lang_german),
                                selected = appSettings.language == AppLanguage.DE,
                                onClick = { onUpdateLanguage(AppLanguage.DE) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.hairline)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(lString(R.string.privacy_units), style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PillChip(
                                label = lString(R.string.unit_metric),
                                selected = appSettings.unitSystem == UnitSystem.METRIC,
                                onClick = { onUpdateUnitSystem(UnitSystem.METRIC) },
                                modifier = Modifier.weight(1f)
                            )
                            PillChip(
                                label = lString(R.string.unit_imperial),
                                selected = appSettings.unitSystem == UnitSystem.IMPERIAL,
                                onClick = { onUpdateUnitSystem(UnitSystem.IMPERIAL) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    HorizontalDivider(color = palette.hairline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(lString(R.string.privacy_theme), style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                val label = when (mode) {
                                    AppThemeMode.LAVENDER_LIGHT -> lString(R.string.theme_lavender)
                                    AppThemeMode.DARK_MINIMAL -> lString(R.string.theme_dark)
                                }
                                PillChip(
                                    label = label,
                                    selected = appSettings.themeMode == mode,
                                    onClick = { onUpdateThemeMode(mode) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.hairline)

                    SwitchSettingRow(
                        title = lString(R.string.privacy_flag_secure_title),
                        subtitle = lString(R.string.privacy_flag_secure_sub),
                        checked = appSettings.blockScreenshots,
                        onCheckedChange = onToggleBlockScreenshots
                    )

                    HorizontalDivider(color = palette.hairline)

                    SwitchSettingRow(
                        title = lString(R.string.privacy_app_lock_title),
                        subtitle = lString(R.string.privacy_app_lock_sub),
                        checked = appSettings.appLockEnabled,
                        onCheckedChange = onToggleAppLock
                    )

                    HorizontalDivider(color = palette.hairline)

                    SwitchSettingRow(
                        title = lString(R.string.privacy_widgets_locked_title),
                        subtitle = lString(R.string.privacy_widgets_locked_sub),
                        checked = appSettings.allowWidgetsWhileLocked,
                        onCheckedChange = onToggleAllowWidgetsWhileLocked
                    )

                    HorizontalDivider(color = palette.hairline)

                    SwitchSettingRow(
                        title = lString(R.string.privacy_hide_calories_title),
                        subtitle = lString(R.string.privacy_hide_calories_sub),
                        checked = appSettings.hideCalorieAndWeightTargets,
                        onCheckedChange = onToggleHideCalorieTargets
                    )

                    HorizontalDivider(color = palette.hairline)

                    SwitchSettingRow(
                        title = lString(R.string.demo_mode_title),
                        subtitle = lString(R.string.demo_mode_sub),
                        checked = isDemoMode,
                        onCheckedChange = onToggleDemoMode
                    )

                    if (!appSettings.hideCalorieAndWeightTargets) {
                        HorizontalDivider(color = palette.hairline)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenNutritionTargets),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = lString(R.string.targets_privacy_row),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = lString(R.string.targets_privacy_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkMuted
                                )
                            }
                            Surface(
                                color = palette.accentContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = lString(R.string.nutrition_targets_button),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Insights Backend Card
        item(key = "privacy_ai", contentType = "card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(lString(R.string.privacy_ai_settings), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PillChip(
                            label = lString(R.string.privacy_ai_offline),
                            selected = draftMode == AiBackendMode.OFFLINE_RULE_BASED,
                            onClick = {
                                draftMode = AiBackendMode.OFFLINE_RULE_BASED
                                onSaveAiConfig(draftConfig.copy(backendMode = AiBackendMode.OFFLINE_RULE_BASED))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PillChip(
                            label = lString(R.string.privacy_ai_byok),
                            selected = draftMode == AiBackendMode.BYOK_OPENAI,
                            onClick = { draftMode = AiBackendMode.BYOK_OPENAI },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (draftMode == AiBackendMode.BYOK_OPENAI) {
                        if (isCleartextHttp) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = palette.warningBg,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = lString(R.string.privacy_ai_http_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.warningText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        SwitchSettingRow(
                            title = lString(R.string.privacy_ai_optin_title),
                            subtitle = lString(
                                R.string.privacy_ai_optin_sub_fmt,
                                draftBaseUrl.ifBlank { lString(R.string.privacy_ai_endpoint_placeholder) }
                            ),
                            checked = draftOptIn,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    showByokConsentDialog = true
                                } else {
                                    draftOptIn = false
                                }
                            }
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PresetChip("Gemini") {
                                draftBaseUrl = ByokOpenAiProvider.GEMINI_BASE_URL
                                draftModelName = ByokOpenAiProvider.GEMINI_DEFAULT_MODEL
                            }
                            PresetChip("OpenRouter") {
                                draftBaseUrl = ByokOpenAiProvider.OPENROUTER_BASE_URL
                                draftModelName = ByokOpenAiProvider.OPENROUTER_DEFAULT_MODEL
                            }
                            if (BuildConfig.ALLOW_LOOPBACK_CLEARTEXT) {
                                PresetChip("Local Ollama") {
                                    draftBaseUrl = ByokOpenAiProvider.OLLAMA_LOOPBACK_EXAMPLE_URL
                                    draftModelName = ByokOpenAiProvider.OLLAMA_DEFAULT_MODEL
                                    draftApiKey = ""
                                }
                            }
                        }

                        OutlinedTextField(
                            value = draftBaseUrl,
                            onValueChange = { draftBaseUrl = it },
                            label = { Text(lString(R.string.privacy_ai_base_url)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draftModelName,
                            onValueChange = { draftModelName = it },
                            label = { Text(lString(R.string.privacy_ai_model_name)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draftApiKey,
                            onValueChange = { draftApiKey = it },
                            label = { Text(lString(R.string.privacy_ai_api_key)) },
                            singleLine = true,
                            visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                TextButton(onClick = { showApiKey = !showApiKey }) {
                                    Text(
                                        if (showApiKey) lString(R.string.common_hide) else lString(R.string.common_show),
                                        fontSize = 11.sp,
                                        color = palette.accent
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSaveAiConfig(draftConfig) },
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                            ) {
                                Text(lString(R.string.privacy_ai_save), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { onTestAiConnection(draftConfig) },
                                enabled = !aiUiState.isTestingConnection,
                                modifier = Modifier.weight(1f).height(42.dp),
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, palette.hairline)
                            ) {
                                if (aiUiState.isTestingConnection) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = palette.accent)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(lString(R.string.privacy_ai_testing), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                } else {
                                    Text(lString(R.string.privacy_ai_test), style = MaterialTheme.typography.labelSmall, color = palette.inkPrimary, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        if (aiUiState.testConnectionResult != null) {
                            val ok = aiUiState.testConnectionSuccess == true
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = if (ok) palette.positiveBg else palette.dangerBg,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = aiUiState.testConnectionResult,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ok) palette.positiveText else palette.dangerText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { jsonPreviewText = onInspectOutgoingJson() },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                    ) {
                        Text(lString(R.string.privacy_ai_inspect_json), style = MaterialTheme.typography.titleSmall, color = palette.accent, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        item(key = "privacy_hc_access", contentType = "card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = lString(
                            R.string.privacy_hc_access_fmt,
                            permissionStatuses.count { it.isGranted },
                            permissionStatuses.size
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Button(
                        onClick = onManageAccess,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(22.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                    ) {
                        Text(lString(R.string.privacy_hc_manage_button), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                    }
                    permissionStatuses.forEachIndexed { idx, status ->
                        if (idx > 0) HorizontalDivider(color = palette.hairline)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(status.metric.localizedName(), style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                                Text(
                                    status.permissionId.removePrefix("android.permission.health."),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkMuted
                                )
                            }
                            Surface(
                                color = if (status.isGranted) palette.positiveBg else palette.dangerBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (status.isGranted) lString(R.string.privacy_status_granted) else lString(R.string.privacy_status_denied),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (status.isGranted) palette.positiveText else palette.dangerText,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "privacy_export", contentType = "card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(lString(R.string.privacy_export_section), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                backupPassword = ""
                                backupPasswordConfirm = ""
                                backupPasswordError = null
                                showBackupPasswordDialog = true
                            },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
                        ) {
                            Text(lString(R.string.backup_zip_button), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { openZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.5f))
                        ) {
                            Text(lString(R.string.restore_zip_button), style = MaterialTheme.typography.labelSmall, color = palette.accent, maxLines = 1, softWrap = false)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pendingUnencryptedExportType = "json" },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(0.5.dp, palette.hairline)
                        ) {
                            Text(lString(R.string.privacy_export_json), style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { pendingUnencryptedExportType = "csv" },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(0.5.dp, palette.hairline)
                        ) {
                            Text(lString(R.string.privacy_export_csv), style = MaterialTheme.typography.labelSmall, color = palette.inkSecondary, maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, palette.dangerText.copy(alpha = 0.55f))
                    ) {
                        Text(lString(R.string.privacy_delete_button), style = MaterialTheme.typography.titleSmall, color = palette.dangerText, maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // About & Open Source Licenses Card
        item(key = "privacy_about", contentType = "card") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSurface,
                shape = RoundedCornerShape(28.dp),
                border = if (palette.isDark) BorderStroke(1.dp, palette.hairline) else null
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(lString(R.string.privacy_about_section), style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)
                    Text(
                        text = lString(R.string.privacy_about_version_fmt, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    OutlinedButton(
                        onClick = { showLicensesSheet = true },
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.5f))
                    ) {
                        Text(lString(R.string.privacy_open_source_licenses), style = MaterialTheme.typography.titleSmall, color = palette.accent)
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
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalPulseVaultColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun VerificationRow(label: String, value: String, textColor: Color, bgColor: Color) {
    val palette = LocalPulseVaultColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.inkSecondary)
        Surface(color = bgColor, shape = RoundedCornerShape(50)) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) palette.accentContainer else Color.Transparent,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.hairline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) palette.accent else palette.inkSecondary,
            maxLines = 1,
            softWrap = false,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun PresetChip(label: String, onClick: () -> Unit) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = palette.cardSubtle,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, palette.hairline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
