package com.pulsevault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.ScoreComponentDelta
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Immutable
data class CalculationExplanation(
    val title: String,
    val liveValue: String,
    val formulaSummary: String,
    val baselineStatus: BaselineStatus,
    val baselineDaysAvailable: Int,
    val lastSynced: Instant?,
    val factors: List<ScoreComponentDelta>
)

private val SHEET_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScoreCalculationSheet(
    explanation: CalculationExplanation,
    onDismiss: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val isCalibrating = explanation.baselineStatus == BaselineStatus.CALIBRATING
    val confidenceText = if (isCalibrating) {
        lString(R.string.home_calibrating_fmt, explanation.baselineDaysAvailable)
    } else {
        lString(R.string.sheet_ready_fmt, explanation.baselineDaysAvailable)
    }
    val syncText = explanation.lastSynced?.let {
        SHEET_TIME_FORMATTER.format(it.atZone(ZoneId.systemDefault()))
    } ?: lString(R.string.sheet_not_synced)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.cardSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = lString(R.string.sheet_how_calculated),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                    Text(
                        text = explanation.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                }
                Text(
                    text = explanation.liveValue,
                    style = TabularNumberStyle.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = MaterialTheme.typography.headlineMedium.fontSize
                    ),
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (isCalibrating) palette.warningBg else palette.positiveBg,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = confidenceText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCalibrating) palette.warningText else palette.positiveText,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = lString(R.string.sheet_synced_fmt, syncText),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = palette.cardSubtle,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.hairline)
            ) {
                Text(
                    text = explanation.formulaSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (explanation.factors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    explanation.factors.forEach { delta ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = delta.factor,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.inkPrimary
                                )
                                Text(
                                    text = lString(R.string.sheet_ref_fmt, delta.actualValue, delta.referenceValue),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkMuted
                                )
                            }
                            Text(
                                text = delta.deltaText,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                    }
                }
            }

            Text(
                text = lString(R.string.wellness_disclaimer_short),
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
