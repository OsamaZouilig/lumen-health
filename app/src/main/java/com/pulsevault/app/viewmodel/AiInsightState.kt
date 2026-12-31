package com.pulsevault.app.viewmodel

import androidx.compose.runtime.Immutable
import com.pulsevault.app.domain.ai.AiConfig
import com.pulsevault.app.domain.ai.InsightChatMessage
import com.pulsevault.app.domain.ai.InsightModeBadge
import java.time.Instant

@Immutable
data class AiUiState(
    val config: AiConfig = AiConfig(),
    val activeBadge: InsightModeBadge = InsightModeBadge.LOCAL_RULE,
    val insightText: String? = null,
    val insightGeneratedAt: Instant? = null,
    val isGenerating: Boolean = false,
    val insightError: String? = null,
    // Strictly ephemeral in-memory follow-up conversation (never persisted to disk or logs).
    val chatMessages: List<InsightChatMessage> = emptyList(),
    val isSendingFollowUp: Boolean = false,
    val followUpError: String? = null,
    val isTestingConnection: Boolean = false,
    val testConnectionResult: String? = null,
    val testConnectionSuccess: Boolean? = null
)
