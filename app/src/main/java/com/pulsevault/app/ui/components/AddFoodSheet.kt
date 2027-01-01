package com.pulsevault.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import com.pulsevault.app.domain.nutrition.MealType
import com.pulsevault.app.model.DailyFoodSummary
import com.pulsevault.app.model.RecentFoodTemplate
import com.pulsevault.app.ui.theme.LocalPulseVaultColors
import com.pulsevault.app.ui.theme.TabularNumberStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddFoodSheet(
    date: LocalDate,
    locale: Locale,
    foodSummary: DailyFoodSummary,
    recentFoods: List<RecentFoodTemplate>,
    onAddFood: (MealType, String, Int, Float, Float, Float, String?) -> Unit,
    onDeleteFood: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPulseVaultColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, MMM d", locale) }

    var name by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf(MealType.LUNCH) }
    var caloriesText by remember { mutableStateOf("") }
    var proteinText by remember { mutableStateOf("") }
    var carbsText by remember { mutableStateOf("") }
    var fatText by remember { mutableStateOf("") }
    var servingText by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf(false) }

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = lString(R.string.food_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = date.format(dateFormatter),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (recentFoods.isNotEmpty()) {
                    item(key = "recent_foods") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = lString(R.string.food_recent_title),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 1.dp)
                            ) {
                                items(
                                    items = recentFoods,
                                    key = { "${it.name}|${it.calories}|${it.mealType}" }
                                ) { template ->
                                    Surface(
                                        modifier = Modifier.clickable {
                                            onAddFood(
                                                template.mealType,
                                                template.name,
                                                template.calories,
                                                template.proteinG,
                                                template.carbsG,
                                                template.fatG,
                                                template.servingLabel
                                            )
                                        },
                                        color = palette.accentContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.5.dp, palette.accent.copy(alpha = 0.35f))
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = template.name,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Text(
                                                text = "${template.calories} ${lString(R.string.nutrition_kcal_unit)}",
                                                style = TabularNumberStyle.copy(fontSize = 11.sp),
                                                color = palette.accent,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Meal type selector chips (horizontally scrollable for FR/DE lengths)
                item(key = "meal_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MealType.entries.forEach { type ->
                            val selected = mealType == type
                            Surface(
                                modifier = Modifier.clickable { mealType = type },
                                color = if (selected) palette.accentContainer else palette.cardSubtle,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(0.5.dp, if (selected) palette.accent else palette.hairline)
                            ) {
                                Text(
                                    text = type.localizedLabel(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) palette.accent else palette.inkSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Manual fields
                item(key = "manual_fields") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                validationError = false
                            },
                            label = { Text(lString(R.string.food_name_label)) },
                            singleLine = true,
                            isError = validationError && name.isBlank(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = caloriesText,
                            onValueChange = {
                                caloriesText = it.filter { ch -> ch.isDigit() }
                                validationError = false
                            },
                            label = { Text(lString(R.string.food_calories_label)) },
                            singleLine = true,
                            isError = validationError && (caloriesText.toIntOrNull() ?: 0) <= 0,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = proteinText,
                                onValueChange = { proteinText = filterDecimal(it) },
                                label = { Text(lString(R.string.food_protein_short)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = carbsText,
                                onValueChange = { carbsText = filterDecimal(it) },
                                label = { Text(lString(R.string.food_carbs_short)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = fatText,
                                onValueChange = { fatText = filterDecimal(it) },
                                label = { Text(lString(R.string.food_fat_short)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = servingText,
                            onValueChange = { servingText = it },
                            label = { Text(lString(R.string.food_serving_label)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (validationError) {
                            Text(
                                text = lString(R.string.food_name_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.dangerText
                            )
                        }
                    }
                }

                if (foodSummary.entries.isNotEmpty()) {
                    item(key = "logged_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)
                            Text(
                                text = lString(R.string.food_logged_day_title),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    items(
                        items = foodSummary.entries,
                        key = { "entry_${it.id}" }
                    ) { entry ->
                        FoodEntryRow(
                            item = entry,
                            onDelete = { onDeleteFood(entry.id) }
                        )
                    }
                }
            }

            HorizontalDivider(color = palette.hairline, thickness = 0.5.dp)

            // Pinned Save button
            Button(
                onClick = {
                    val cal = caloriesText.toIntOrNull()
                    if (name.isBlank() || cal == null || cal <= 0) {
                        validationError = true
                        return@Button
                    }
                    onAddFood(
                        mealType,
                        name.trim(),
                        cal,
                        proteinText.replace(',', '.').toFloatOrNull() ?: 0f,
                        carbsText.replace(',', '.').toFloatOrNull() ?: 0f,
                        fatText.replace(',', '.').toFloatOrNull() ?: 0f,
                        servingText.trim().takeIf { it.isNotEmpty() }
                    )
                    name = ""
                    caloriesText = ""
                    proteinText = ""
                    carbsText = ""
                    fatText = ""
                    servingText = ""
                    validationError = false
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
                    text = lString(R.string.food_save_button),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

private fun filterDecimal(raw: String): String =
    raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
