package com.pulsevault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.core.units.UnitFormatter
import com.pulsevault.app.core.units.UnitSystem
import com.pulsevault.app.domain.nutrition.ActivityLevel
import com.pulsevault.app.domain.nutrition.BiologicalSex
import com.pulsevault.app.domain.nutrition.NutritionCalculator
import com.pulsevault.app.domain.nutrition.NutritionGoal
import com.pulsevault.app.domain.nutrition.NutritionProfile
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionTargetsSheet(
    currentProfile: NutritionProfile,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    onSaveProfile: (NutritionProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }

    var useManual by remember(currentProfile) { mutableStateOf(currentProfile.useManualTargets) }
    var sex by remember(currentProfile) { mutableStateOf(currentProfile.sex) }
    var ageText by remember(currentProfile) { mutableStateOf(currentProfile.ageYears?.toString().orEmpty()) }
    var heightText by remember(currentProfile, unitSystem) {
        mutableStateOf(currentProfile.heightCm?.let { formatSimple(it) }.orEmpty())
    }
    var heightFtText by remember(currentProfile, unitSystem) {
        mutableStateOf(currentProfile.heightCm?.let { UnitFormatter.cmToFeetInches(it).first.toString() }.orEmpty())
    }
    var heightInText by remember(currentProfile, unitSystem) {
        mutableStateOf(currentProfile.heightCm?.let { UnitFormatter.cmToFeetInches(it).second.toString() }.orEmpty())
    }
    var weightText by remember(currentProfile, unitSystem) {
        val displayWeight = currentProfile.weightKg?.let { kg ->
            if (unitSystem == UnitSystem.IMPERIAL) UnitFormatter.kgToLbs(kg) else kg
        }
        mutableStateOf(displayWeight?.let { formatSimple(it) }.orEmpty())
    }
    var activityLevel by remember(currentProfile) { mutableStateOf(currentProfile.activityLevel) }
    var goal by remember(currentProfile) { mutableStateOf(currentProfile.goal) }

    var manualCalText by remember(currentProfile) { mutableStateOf(currentProfile.manualCaloriesKcal.toString()) }
    var manualPText by remember(currentProfile) { mutableStateOf(currentProfile.manualProteinG.toString()) }
    var manualCText by remember(currentProfile) { mutableStateOf(currentProfile.manualCarbsG.toString()) }
    var manualFText by remember(currentProfile) { mutableStateOf(currentProfile.manualFatG.toString()) }

    val resolvedHeightCm: Float? = if (unitSystem == UnitSystem.IMPERIAL) {
        val ft = heightFtText.toIntOrNull()
        val inch = heightInText.toIntOrNull() ?: 0
        if (ft != null && ft > 0) UnitFormatter.feetInchesToCm(ft, inch) else null
    } else {
        heightText.replace(',', '.').toFloatOrNull()
    }
    val resolvedWeightKg: Float? = weightText.replace(',', '.').toFloatOrNull()?.let { value ->
        if (unitSystem == UnitSystem.IMPERIAL) UnitFormatter.lbsToKg(value) else value
    }

    val draftProfile = NutritionProfile(
        sex = sex,
        ageYears = ageText.toIntOrNull(),
        heightCm = resolvedHeightCm,
        weightKg = resolvedWeightKg,
        activityLevel = activityLevel,
        goal = goal,
        useManualTargets = useManual,
        manualCaloriesKcal = manualCalText.toIntOrNull() ?: NutritionProfile.DEFAULT_CALORIES_KCAL,
        manualProteinG = manualPText.toIntOrNull() ?: NutritionProfile.DEFAULT_PROTEIN_G,
        manualCarbsG = manualCText.toIntOrNull() ?: NutritionProfile.DEFAULT_CARBS_G,
        manualFatG = manualFText.toIntOrNull() ?: NutritionProfile.DEFAULT_FAT_G
    )
    val preview = remember(draftProfile) { NutritionCalculator.calculateTargets(draftProfile) }

    val proteinLabel = lString(R.string.nutrition_protein)
    val carbsLabel = lString(R.string.nutrition_carbs)
    val fatLabel = lString(R.string.nutrition_fat)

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
                .fillMaxHeight(0.88f)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            // Pinned header
            Text(
                text = lString(R.string.targets_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            // Smooth verticalScroll body — every field including Goal & disclaimer stays fully reachable
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Mode toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectPill(
                        label = lString(R.string.targets_mode_auto),
                        selected = !useManual,
                        onClick = { useManual = false },
                        modifier = Modifier.weight(1f)
                    )
                    SelectPill(
                        label = lString(R.string.targets_mode_manual),
                        selected = useManual,
                        onClick = { useManual = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Friendly summary preview card (clean hierarchy, zero clutter)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.cardSubtle,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(0.5.dp, palette.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = lString(R.string.targets_preview_daily),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${nf.format(preview.targetCaloriesKcal)} ${lString(R.string.nutrition_kcal_unit)}",
                                style = TabularNumberStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Text(
                            text = lString(
                                R.string.targets_macro_summary_fmt,
                                proteinLabel, preview.targetProteinG,
                                carbsLabel, preview.targetCarbsG,
                                fatLabel, preview.targetFatG
                            ),
                            style = TabularNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = palette.inkPrimary
                        )

                        if (!useManual) {
                            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                            PreviewRow(
                                label = lString(R.string.targets_preview_bmr),
                                value = preview.bmrKcal?.let { "${nf.format(it)} kcal" } ?: "—"
                            )
                            PreviewRow(
                                label = lString(R.string.targets_preview_tdee),
                                value = preview.tdeeKcal?.let { "${nf.format(it)} kcal" } ?: "—"
                            )
                        }

                        if (!useManual && !preview.hasCompleteProfile) {
                            Text(
                                text = lString(R.string.targets_incomplete_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                        if (preview.wasFlooredForSafety) {
                            Text(
                                text = lString(R.string.targets_floor_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.warningText
                            )
                        }
                    }
                }

                if (useManual) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = manualCalText,
                            onValueChange = { manualCalText = it.filter(Char::isDigit) },
                            label = { Text(lString(R.string.food_calories_label)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualPText,
                                onValueChange = { manualPText = it.filter(Char::isDigit) },
                                label = { Text(proteinLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = manualCText,
                                onValueChange = { manualCText = it.filter(Char::isDigit) },
                                label = { Text(carbsLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = manualFText,
                                onValueChange = { manualFText = it.filter(Char::isDigit) },
                                label = { Text(fatLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    // Sex selector + subtle footnote below chips when Unspecified
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = lString(R.string.targets_sex_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectPill(
                                label = lString(R.string.targets_sex_male),
                                selected = sex == BiologicalSex.MALE,
                                onClick = { sex = BiologicalSex.MALE },
                                modifier = Modifier.weight(1f)
                            )
                            SelectPill(
                                label = lString(R.string.targets_sex_female),
                                selected = sex == BiologicalSex.FEMALE,
                                onClick = { sex = BiologicalSex.FEMALE },
                                modifier = Modifier.weight(1f)
                            )
                            SelectPill(
                                label = lString(R.string.targets_sex_unspecified),
                                selected = sex == BiologicalSex.UNSPECIFIED,
                                onClick = { sex = BiologicalSex.UNSPECIFIED },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        if (sex == BiologicalSex.UNSPECIFIED) {
                            Text(
                                text = lString(R.string.targets_midpoint_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        }
                    }

                    // Body inputs (auto-adapts to Metric / Imperial)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { ageText = it.filter(Char::isDigit).take(3) },
                                label = { Text(lString(R.string.targets_age_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = weightText,
                                onValueChange = { weightText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                                label = {
                                    Text(
                                        if (unitSystem == UnitSystem.IMPERIAL) {
                                            lString(R.string.targets_weight_lbs_label)
                                        } else {
                                            lString(R.string.targets_weight_label)
                                        }
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (unitSystem == UnitSystem.IMPERIAL) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = heightFtText,
                                    onValueChange = { heightFtText = it.filter(Char::isDigit).take(2) },
                                    label = { Text(lString(R.string.targets_height_ft_label)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = heightInText,
                                    onValueChange = { heightInText = it.filter(Char::isDigit).take(2) },
                                    label = { Text(lString(R.string.targets_height_in_label)) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = heightText,
                                onValueChange = { heightText = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(5) },
                                label = { Text(lString(R.string.targets_height_label)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Activity level selector
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = lString(R.string.targets_activity_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectPill(lString(R.string.targets_activity_sedentary), activityLevel == ActivityLevel.SEDENTARY, { activityLevel = ActivityLevel.SEDENTARY }, Modifier.weight(1f))
                            SelectPill(lString(R.string.targets_activity_light), activityLevel == ActivityLevel.LIGHT, { activityLevel = ActivityLevel.LIGHT }, Modifier.weight(1f))
                            SelectPill(lString(R.string.targets_activity_moderate), activityLevel == ActivityLevel.MODERATE, { activityLevel = ActivityLevel.MODERATE }, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectPill(lString(R.string.targets_activity_active), activityLevel == ActivityLevel.ACTIVE, { activityLevel = ActivityLevel.ACTIVE }, Modifier.weight(1f))
                            SelectPill(lString(R.string.targets_activity_very_active), activityLevel == ActivityLevel.VERY_ACTIVE, { activityLevel = ActivityLevel.VERY_ACTIVE }, Modifier.weight(1f))
                        }
                    }

                    // Goal selector (fully scrollable above pinned Save button)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = lString(R.string.targets_goal_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SelectPill(lString(R.string.targets_goal_lose), goal == NutritionGoal.LOSE, { goal = NutritionGoal.LOSE }, Modifier.weight(1f))
                            SelectPill(lString(R.string.targets_goal_maintain), goal == NutritionGoal.MAINTAIN, { goal = NutritionGoal.MAINTAIN }, Modifier.weight(1f))
                            SelectPill(lString(R.string.targets_goal_gain), goal == NutritionGoal.GAIN, { goal = NutritionGoal.GAIN }, Modifier.weight(1f))
                        }
                    }
                }

                // Wellness disclaimer
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = palette.warningBg,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = lString(R.string.targets_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningText,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            // Pinned Save footer
            Button(
                onClick = {
                    onSaveProfile(draftProfile)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
                    .height(48.dp),
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = lString(R.string.targets_save_button),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(
    label: String,
    value: String
) {
    val palette = LocalPulseVaultColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = value,
            style = TabularNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = palette.inkPrimary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun SelectPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) palette.accentContainer else palette.cardSubtle,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.5.dp, if (selected) palette.accent else palette.hairline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) palette.accent else palette.inkSecondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
        )
    }
}

private fun formatSimple(value: Float): String {
    return if (value % 1f == 0f) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)
}
