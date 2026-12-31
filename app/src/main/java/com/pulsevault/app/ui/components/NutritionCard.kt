package com.pulsevault.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulsevault.app.R
import com.pulsevault.app.core.i18n.lString
import com.pulsevault.app.domain.nutrition.MealType
import com.pulsevault.app.domain.nutrition.NutritionTargets
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.FoodLogItem
import com.pulsevault.app.ui.theme.CardDisplayStyle
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MealType.localizedLabel(): String = when (this) {
    MealType.BREAKFAST -> lString(R.string.nutrition_meal_breakfast)
    MealType.LUNCH -> lString(R.string.nutrition_meal_lunch)
    MealType.DINNER -> lString(R.string.nutrition_meal_dinner)
    MealType.SNACK -> lString(R.string.nutrition_meal_snack)
}

/**
 * Lightweight Nutrition summary card for **HomeScreen**.
 */
@Composable
fun HomeNutritionSummaryCard(
    foodSummary: DailyFoodSummary,
    targets: NutritionTargets,
    onLogFood: () -> Unit,
    onEditTargets: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val targetKcal = targets.targetCaloriesKcal.coerceAtLeast(1)
    val progress = (foodSummary.totalCalories.toFloat() / targetKcal.toFloat()).coerceIn(0f, 1f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lString(R.string.nutrition_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactActionPill(
                        label = lString(R.string.nutrition_targets_button),
                        primary = false,
                        onClick = onEditTargets
                    )
                    CompactActionPill(
                        label = lString(R.string.nutrition_log_food),
                        primary = true,
                        onClick = onLogFood
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = nf.format(foodSummary.totalCalories),
                        style = CardDisplayStyle,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "/ ${nf.format(targetKcal)} ${lString(R.string.nutrition_kcal_unit)}",
                        style = TabularNumberStyle.copy(fontSize = 13.sp),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                }
                Text(
                    text = "${(progress * 100f).toInt()}%",
                    style = TabularNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            NutritionProgressBar(
                targetProgress = progress,
                trackColor = palette.hairline,
                startColor = palette.ringCardio,
                endColor = palette.ringStrength
            )

            MacroPillsRow(foodSummary = foodSummary, targets = targets)
        }
    }
}

/**
 * Full Nutrition card for **HealthScreen** showing kcal vs target, macro pills,
 * and logged entries for the selected day with one-tap deletion.
 */
@Composable
fun NutritionDetailCard(
    foodSummary: DailyFoodSummary,
    targets: NutritionTargets,
    onLogFood: () -> Unit,
    onEditTargets: () -> Unit,
    onDeleteFood: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val nf = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val targetKcal = targets.targetCaloriesKcal.coerceAtLeast(1)
    val progress = (foodSummary.totalCalories.toFloat() / targetKcal.toFloat()).coerceIn(0f, 1f)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.cardSurface,
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (palette.isDark) 0.dp else 2.dp,
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = lString(R.string.nutrition_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    softWrap = false
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactActionPill(
                        label = lString(R.string.nutrition_targets_button),
                        primary = false,
                        onClick = onEditTargets
                    )
                    CompactActionPill(
                        label = lString(R.string.nutrition_log_food),
                        primary = true,
                        onClick = onLogFood
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = nf.format(foodSummary.totalCalories),
                        style = CardDisplayStyle,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "/ ${nf.format(targetKcal)} ${lString(R.string.nutrition_kcal_unit)}",
                        style = TabularNumberStyle.copy(fontSize = 13.sp),
                        color = palette.inkSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline()
                    )
                }
                Text(
                    text = "${(progress * 100f).toInt()}%",
                    style = TabularNumberStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            NutritionProgressBar(
                targetProgress = progress,
                trackColor = palette.hairline,
                startColor = palette.ringCardio,
                endColor = palette.ringStrength
            )

            MacroPillsRow(foodSummary = foodSummary, targets = targets)

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            if (foodSummary.entries.isEmpty()) {
                Text(
                    text = lString(R.string.nutrition_empty_day),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    foodSummary.entries.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                        }
                        FoodEntryRow(
                            item = item,
                            onDelete = { onDeleteFood(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FoodEntryRow(
    item: FoodLogItem,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    val mealLabel = item.mealType.localizedLabel()
    val servingPart = item.servingLabel?.let { " · $it" }.orEmpty()
    val macroText = "P ${item.proteinG.roundToInt()}g · C ${item.carbsG.roundToInt()}g · F ${item.fatG.roundToInt()}g"

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.inkPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$mealLabel$servingPart · $macroText",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "${item.calories} ${lString(R.string.nutrition_kcal_unit)}",
                style = TabularNumberStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary,
                maxLines = 1,
                softWrap = false
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = lString(R.string.nutrition_cd_delete_entry),
                    tint = palette.inkMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MacroPillsRow(
    foodSummary: DailyFoodSummary,
    targets: NutritionTargets
) {
    val palette = LocalPulseVaultColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MacroPill(
            label = lString(R.string.nutrition_protein),
            consumedG = foodSummary.totalProteinG.roundToInt(),
            targetG = targets.targetProteinG,
            accentColor = palette.ringCardio,
            modifier = Modifier.weight(1f)
        )
        MacroPill(
            label = lString(R.string.nutrition_carbs),
            consumedG = foodSummary.totalCarbsG.roundToInt(),
            targetG = targets.targetCarbsG,
            accentColor = palette.ringFlexibility,
            modifier = Modifier.weight(1f)
        )
        MacroPill(
            label = lString(R.string.nutrition_fat),
            consumedG = foodSummary.totalFatG.roundToInt(),
            targetG = targets.targetFatG,
            accentColor = palette.ringStrength,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MacroPill(
    label: String,
    consumedG: Int,
    targetG: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = modifier,
        color = palette.cardSubtle,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, palette.hairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${consumedG}/${targetG} g",
                style = TabularNumberStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun CompactActionPill(
    label: String,
    primary: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        color = if (primary) palette.accentContainer else palette.cardSubtle,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.5.dp, if (primary) palette.accent.copy(alpha = 0.45f) else palette.hairline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (primary) palette.accent else palette.inkSecondary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/**
 * Draw-phase animated progress bar — holds `State<Float>` and reads `.value` only inside
 * `onDrawBehind` so animations never trigger recomposition or relayout.
 */
@Composable
private fun NutritionProgressBar(
    targetProgress: Float,
    trackColor: Color,
    startColor: Color,
    endColor: Color
) {
    val animProgress = animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 320),
        label = "nutritionProgress"
    )
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .drawWithCache {
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                val fillBrush = Brush.horizontalGradient(listOf(startColor, endColor))
                onDrawBehind {
                    drawRoundRect(color = trackColor, size = size, cornerRadius = corner)
                    val w = (size.width * animProgress.value).coerceIn(0f, size.width)
                    if (w > 0f) {
                        drawRoundRect(
                            brush = fillBrush,
                            size = Size(w, size.height),
                            cornerRadius = corner
                        )
                    }
                }
            }
    )
}
