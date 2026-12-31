package com.pulsevault.app.ui.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.crash.CrashReport
import com.pulsevault.app.core.i18n.LocalLocalizedResources
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.ui.theme.HairlineBorder
import com.pulsevault.app.ui.theme.StatusAmber
import com.pulsevault.app.ui.theme.StatusRed
import com.pulsevault.app.ui.theme.TealAccent
import com.pulsevault.app.ui.theme.TextPrimary
import com.pulsevault.app.ui.theme.TextSecondary

@Composable
fun CrashReportBanner(
    report: CrashReport,
    onDiscard: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val localizedRes = LocalLocalizedResources.current
    var showDialog by remember { mutableStateOf(false) }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = lString(R.string.crash_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = lString(R.string.crash_dialog_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        Text(
                            text = report.content,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            color = TextPrimary,
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        copyCrashText(context, report.content)
                        onNotify(localizedRes.getString(R.string.crash_copied))
                    }) {
                        Text(lString(R.string.common_copy), fontFamily = FontFamily.Monospace, color = TealAccent)
                    }
                    TextButton(onClick = {
                        shareCrashText(
                            context = context,
                            text = report.content,
                            chooserTitle = localizedRes.getString(R.string.crash_share_chooser),
                            noHandlerMsg = localizedRes.getString(R.string.crash_no_share_handler),
                            onNotify = onNotify
                        )
                    }) {
                        Text(lString(R.string.common_share), fontFamily = FontFamily.Monospace, color = TealAccent)
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showDialog = false
                        onDiscard()
                    }) {
                        Text(lString(R.string.common_discard), fontFamily = FontFamily.Monospace, color = StatusRed)
                    }
                    TextButton(onClick = { showDialog = false }) {
                        Text(lString(R.string.common_close), fontFamily = FontFamily.Monospace, color = TextSecondary)
                    }
                }
            }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.65f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = lString(R.string.crash_banner_fmt, report.timestampIso),
                style = MaterialTheme.typography.labelSmall,
                color = StatusAmber,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { showDialog = true }) {
                    Text(lString(R.string.crash_view_log), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TextPrimary)
                }
                TextButton(onClick = {
                    copyCrashText(context, report.content)
                    shareCrashText(
                        context = context,
                        text = report.content,
                        chooserTitle = localizedRes.getString(R.string.crash_share_chooser),
                        noHandlerMsg = localizedRes.getString(R.string.crash_no_share_handler),
                        onNotify = onNotify
                    )
                }) {
                    Text(lString(R.string.crash_copy_share), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TealAccent)
                }
                TextButton(onClick = onDiscard) {
                    Text(lString(R.string.crash_discard), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = StatusRed)
                }
            }
        }
    }
}

private fun copyCrashText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Lumen Health Crash Log", text))
}

private fun shareCrashText(
    context: Context,
    text: String,
    chooserTitle: String,
    noHandlerMsg: String,
    onNotify: (String) -> Unit
) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Lumen Health Crash Log (Sanitized)")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    } catch (_: Exception) {
        onNotify(noHandlerMsg)
    }
}
