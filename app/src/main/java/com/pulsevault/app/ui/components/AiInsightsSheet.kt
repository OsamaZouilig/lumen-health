package com.pulsevault.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.BuildConfig
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.domain.ai.AiBackendMode
import com.pulsevault.app.domain.ai.AiReportCategory
import com.pulsevault.app.domain.ai.AiResponseReportBuilder
import com.pulsevault.app.domain.ai.InsightChatMessage
import com.pulsevault.app.domain.ai.InsightModeBadge
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.viewmodel.AiUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiInsightsSheet(
    aiUiState: AiUiState,
    hasTelemetry: Boolean,
    onGenerateInsight: () -> Unit,
    onSendFollowUp: (String) -> Unit,
    onClearSession: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    var draftReply by remember { mutableStateOf("") }
    var reportingMessage by remember { mutableStateOf<String?>(null) }
    var reportCategory by remember { mutableStateOf(AiReportCategory.INACCURATE) }
    var reportCopied by remember { mutableStateOf(false) }

    val isOfflineMode = aiUiState.config.backendMode == AiBackendMode.OFFLINE_RULE_BASED
    val isByokOptedIn = aiUiState.config.backendMode == AiBackendMode.BYOK_OPENAI &&
        aiUiState.config.byokOptInEnabled
    val isCloudByok = aiUiState.activeBadge == InsightModeBadge.BYOK_CLOUD && isByokOptedIn
    val canTypeFollowUp = isByokOptedIn && hasTelemetry && !aiUiState.isSendingFollowUp
    val canSendFollowUp = canTypeFollowUp && draftReply.isNotBlank()

    // Clear input after a new assistant reply arrives and keep latest item visible.
    LaunchedEffect(
        aiUiState.chatMessages.size,
        aiUiState.insightError,
        aiUiState.followUpError
    ) {
        if (aiUiState.chatMessages.lastOrNull()?.role == InsightChatMessage.ROLE_ASSISTANT) {
            draftReply = ""
        }
        val lastIndex = listState.layoutInfo.totalItemsCount - 1
        if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    val badgeLabel = when (aiUiState.activeBadge) {
        InsightModeBadge.LOCAL_RULE -> lString(R.string.ai_badge_local_rule)
        InsightModeBadge.BYOK_CLOUD -> lString(R.string.ai_badge_byok_cloud)
        InsightModeBadge.LAN_OLLAMA -> lString(R.string.ai_badge_lan_ollama)
        InsightModeBadge.LOCAL_LLM -> lString(R.string.ai_badge_local_llm)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = palette.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Pinned Header (2 compact rows so title never collides with badge or Clear)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = lString(R.string.ai_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = palette.accentContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (aiUiState.chatMessages.isNotEmpty() || aiUiState.insightText != null) {
                        TextButton(
                            onClick = {
                                draftReply = ""
                                onClearSession()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = lString(R.string.common_clear),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            // EU AI Act Art. 50 Transparency Banner (TalkBack-accessible heading)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                color = palette.accentContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = lString(R.string.ai_act_banner),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .semantics { heading() }
                )
            }

            // Scrollable Message Area (takes remaining bounded height so sheet never fights scroll)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    aiUiState.chatMessages.isNotEmpty() -> {
                        items(aiUiState.chatMessages) { msg ->
                            val isUser = msg.role == InsightChatMessage.ROLE_USER
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                            ) {
                                Surface(
                                    color = if (isUser) palette.accentContainer else palette.cardSubtle,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(0.5.dp, palette.hairline),
                                    modifier = Modifier.fillMaxWidth(if (isUser) 0.88f else 1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = if (isUser) {
                                                lString(R.string.ai_role_you)
                                            } else {
                                                lString(R.string.ai_role_assistant)
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isUser) palette.accent else palette.inkMuted
                                        )
                                        Text(
                                            text = msg.content,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkPrimary
                                        )
                                        if (!isUser) {
                                            TextButton(
                                                onClick = {
                                                    reportCopied = false
                                                    reportCategory = AiReportCategory.INACCURATE
                                                    reportingMessage = msg.content
                                                },
                                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Text(
                                                    text = lString(R.string.ai_report_response),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.inkMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    aiUiState.insightText != null -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = aiUiState.insightText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                                TextButton(
                                    onClick = {
                                        reportCopied = false
                                        reportCategory = AiReportCategory.INACCURATE
                                        reportingMessage = aiUiState.insightText
                                    },
                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = lString(R.string.ai_report_response),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        item {
                            Text(
                                text = lString(R.string.ai_intro_prompt),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }

                if (aiUiState.insightError != null) {
                    item {
                        Text(
                            text = aiUiState.insightError,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.dangerText
                        )
                    }
                }

                if (aiUiState.followUpError != null) {
                    item {
                        Text(
                            text = aiUiState.followUpError,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.dangerText
                        )
                    }
                }

                // Generate / Regenerate action sits inside the scrollable thread, not wedged above composer.
                item {
                    OutlinedButton(
                        onClick = onGenerateInsight,
                        enabled = hasTelemetry && !aiUiState.isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(42.dp),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, palette.accent)
                    ) {
                        if (aiUiState.isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = lString(R.string.ai_generating),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        } else {
                            Text(
                                text = if (aiUiState.chatMessages.isNotEmpty() || aiUiState.insightText != null) {
                                    lString(R.string.ai_regenerate_button)
                                } else {
                                    lString(R.string.ai_generate_button)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            // Pinned Bottom Composer + Mandatory Privacy Disclosure
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.warningBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, palette.warningText.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = if (isCloudByok) {
                            lString(R.string.ai_followup_cloud_warning)
                        } else {
                            lString(R.string.ai_followup_privacy_disclosure)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.warningText,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftReply,
                        onValueChange = { draftReply = it },
                        enabled = canTypeFollowUp,
                        placeholder = {
                            Text(
                                text = lString(R.string.ai_followup_placeholder),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted
                            )
                        },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSendFollowUp(draftReply) },
                        enabled = canSendFollowUp,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.height(48.dp)
                    ) {
                        if (aiUiState.isSendingFollowUp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = lString(R.string.ai_followup_send),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (isOfflineMode) {
                    Text(
                        text = lString(R.string.ai_followup_offline_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                } else if (!isByokOptedIn) {
                    Text(
                        text = lString(R.string.ai_followup_optin_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                } else {
                    Text(
                        text = lString(R.string.ai_session_ephemeral_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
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

    val messageToReport = reportingMessage
    if (messageToReport != null) {
        val previewText = remember(messageToReport, reportCategory, badgeLabel) {
            AiResponseReportBuilder.buildSanitizedReport(
                appVersion = BuildConfig.VERSION_NAME,
                modeLabel = badgeLabel,
                category = reportCategory,
                assistantResponse = messageToReport
            )
        }
        AlertDialog(
            onDismissRequest = { reportingMessage = null },
            containerColor = palette.cardSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = lString(R.string.ai_report_dialog_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = lString(R.string.ai_report_dialog_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AiReportCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = reportCategory == cat,
                                onClick = { reportCategory = cat },
                                label = {
                                    Text(
                                        text = cat.localizedLabel(),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                    Surface(
                        color = palette.cardSubtle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(0.5.dp, palette.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = previewText,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = palette.inkPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val uri = Uri.parse(
                                    "https://github.com/OsamaZouilig/lumen-health/issues/new" +
                                        "?title=" + Uri.encode("AI response report: ${reportCategory.label}") +
                                        "&body=" + Uri.encode(previewText)
                                )
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(lString(R.string.ai_report_github), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                                    putExtra(Intent.EXTRA_SUBJECT, "Lumen Health AI response report")
                                    putExtra(Intent.EXTRA_TEXT, previewText)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(mail) }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(lString(R.string.ai_report_email), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Lumen Health AI Report", previewText))
                        reportCopied = true
                    }
                ) {
                    Text(
                        text = if (reportCopied) lString(R.string.ai_report_copied) else lString(R.string.ai_report_copy),
                        color = palette.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { reportingMessage = null }) {
                    Text(lString(R.string.common_cancel), color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun AiReportCategory.localizedLabel(): String = when (this) {
    AiReportCategory.INACCURATE -> lString(R.string.ai_report_cat_inaccurate)
    AiReportCategory.MEDICAL_PHRASING -> lString(R.string.ai_report_cat_medical)
    AiReportCategory.LANGUAGE_OR_FORMAT -> lString(R.string.ai_report_cat_format)
    AiReportCategory.OTHER -> lString(R.string.ai_report_cat_other)
}
