package com.pulsevault.app.data.local

import java.util.Locale

/**
 * Pure-Kotlin serializer for user-initiated local exports (JSON / CSV) via Android SAF.
 */
object LocalDataExporter {

    fun exportAsJson(
        snapshots: List<DailySnapshotEntity>,
        scores: List<DailyScoreEntity>,
        waterEntries: List<WaterIntakeEntity> = emptyList(),
        foodLogs: List<FoodLogEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList()
    ): String {
        val scoresByDate = scores.associateBy { it.date }
        val localWaterByDate = waterEntries.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.amountMl.coerceAtLeast(0) } }
        val foodByDate = foodLogs.groupBy { it.dateIso }
        val sorted = snapshots.sortedBy { it.date }
        return buildString {
            append("{\n")
            append("  \"format\": \"lumen_health_export_v2\",\n")
            append("  \"notice\": \"General wellness data only — not a medical device.\",\n")
            append("  \"days\": [\n")
            sorted.forEachIndexed { index, snap ->
                val score = scoresByDate[snap.date]
                val totalWaterMl = (localWaterByDate[snap.date] ?: 0) + (snap.healthConnectWaterMl ?: 0)
                val dayFoods = foodByDate[snap.date].orEmpty()
                val foodCal = dayFoods.sumOf { it.calories.coerceAtLeast(0) }
                val foodP = dayFoods.sumOf { it.proteinG.coerceAtLeast(0f).toDouble() }
                val foodC = dayFoods.sumOf { it.carbsG.coerceAtLeast(0f).toDouble() }
                val foodF = dayFoods.sumOf { it.fatG.coerceAtLeast(0f).toDouble() }
                append("    {\n")
                append("      \"date\": \"").append(snap.date).append("\",\n")
                append("      \"steps_count\": ").append(snap.stepsCount ?: "null").append(",\n")
                append("      \"derived_resting_hr_bpm\": ").append(fmt(snap.derivedRestingHrBpm)).append(",\n")
                append("      \"reported_resting_hr_bpm\": ").append(fmt(snap.reportedRestingHrBpm)).append(",\n")
                append("      \"min_hr_bpm\": ").append(snap.minHrBpm ?: "null").append(",\n")
                append("      \"avg_hr_bpm\": ").append(fmt(snap.avgHrBpm)).append(",\n")
                append("      \"max_hr_bpm\": ").append(snap.maxHrBpm ?: "null").append(",\n")
                append("      \"hr_sample_count\": ").append(snap.hrSampleCount).append(",\n")
                append("      \"sleep_duration_minutes\": ").append(snap.sleepDurationMinutes ?: "null").append(",\n")
                append("      \"exercise_minutes\": ").append(snap.exerciseMinutes ?: "null").append(",\n")
                append("      \"spo2_percentage\": ").append(fmt(snap.spo2Percentage)).append(",\n")
                append("      \"water_intake_ml\": ").append(totalWaterMl).append(",\n")
                append("      \"recovery_score\": ").append(score?.recoveryScore ?: "null").append(",\n")
                append("      \"sleep_score\": ").append(score?.sleepScore ?: "null").append(",\n")
                append("      \"daily_load_score\": ").append(fmt(score?.strainScore)).append(",\n")
                append("      \"baseline_days_available\": ").append(score?.baselineDaysAvailable ?: 0).append(",\n")
                append("      \"baseline_status\": \"").append(score?.baselineStatus ?: "CALIBRATING").append("\",\n")
                append("      \"food_calories_kcal\": ").append(foodCal).append(",\n")
                append("      \"food_protein_g\": ").append(fmt(foodP)).append(",\n")
                append("      \"food_carbs_g\": ").append(fmt(foodC)).append(",\n")
                append("      \"food_fat_g\": ").append(fmt(foodF)).append('\n')
                append("    }")
                if (index < sorted.lastIndex) append(',')
                append('\n')
            }
            append("  ],\n")
            append("  \"water_entries\": [\n")
            val sortedWater = waterEntries.sortedWith(compareBy({ it.date }, { it.loggedEpochMs }))
            sortedWater.forEachIndexed { idx, entry ->
                append("    {\"date\": \"").append(entry.date)
                    .append("\", \"amount_ml\": ").append(entry.amountMl)
                    .append(", \"logged_epoch_ms\": ").append(entry.loggedEpochMs)
                    .append(", \"source\": \"").append(entry.source).append("\"}")
                if (idx < sortedWater.lastIndex) append(',')
                append('\n')
            }
            append("  ],\n")
            append("  \"food_logs\": [\n")
            val sortedFood = foodLogs.sortedWith(compareBy({ it.dateIso }, { it.timestampMs }, { it.id }))
            sortedFood.forEachIndexed { idx, entry ->
                append("    {\"date\": \"").append(entry.dateIso)
                    .append("\", \"meal_type\": \"").append(entry.mealType)
                    .append("\", \"name\": ").append(jsonQuote(entry.name))
                    .append(", \"calories\": ").append(entry.calories)
                    .append(", \"protein_g\": ").append(fmt(entry.proteinG.toDouble()))
                    .append(", \"carbs_g\": ").append(fmt(entry.carbsG.toDouble()))
                    .append(", \"fat_g\": ").append(fmt(entry.fatG.toDouble()))
                    .append(", \"serving_label\": ").append(entry.servingLabel?.let { jsonQuote(it) } ?: "null")
                    .append(", \"timestamp_ms\": ").append(entry.timestampMs)
                    .append('}')
                if (idx < sortedFood.lastIndex) append(',')
                append('\n')
            }
            append("  ],\n")
            append("  \"journal_entries\": [\n")
            val sortedJournal = journalEntries.sortedBy { it.dateIso }
            sortedJournal.forEachIndexed { idx, entry ->
                val tags = entry.toExportTags().joinToString(",") { jsonQuote(it) }
                append("    {\"date\": \"").append(entry.dateIso)
                    .append("\", \"habits\": [").append(tags).append("]}")
                if (idx < sortedJournal.lastIndex) append(',')
                append('\n')
            }
            append("  ]\n")
            append("}\n")
        }
    }

    fun exportAsCsv(
        snapshots: List<DailySnapshotEntity>,
        scores: List<DailyScoreEntity>,
        waterEntries: List<WaterIntakeEntity> = emptyList(),
        foodLogs: List<FoodLogEntity> = emptyList(),
        journalEntries: List<JournalEntryEntity> = emptyList()
    ): String {
        val scoresByDate = scores.associateBy { it.date }
        val localWaterByDate = waterEntries.groupBy { it.date }
            .mapValues { (_, list) -> list.sumOf { it.amountMl.coerceAtLeast(0) } }
        val foodByDate = foodLogs.groupBy { it.dateIso }
        val journalByDate = journalEntries.associateBy { it.dateIso }
        val sorted = snapshots.sortedBy { it.date }
        return buildString {
            appendLine(
                "date,steps_count,derived_resting_hr_bpm,reported_resting_hr_bpm,min_hr_bpm,avg_hr_bpm,max_hr_bpm,hr_sample_count,sleep_duration_minutes,exercise_minutes,spo2_percentage,water_intake_ml,recovery_score,sleep_score,daily_load_score,baseline_days_available,baseline_status,food_calories_kcal,food_protein_g,food_carbs_g,food_fat_g,journal_tags"
            )
            sorted.forEach { snap ->
                val score = scoresByDate[snap.date]
                val totalWaterMl = (localWaterByDate[snap.date] ?: 0) + (snap.healthConnectWaterMl ?: 0)
                val dayFoods = foodByDate[snap.date].orEmpty()
                val foodCal = dayFoods.sumOf { it.calories.coerceAtLeast(0) }
                val foodP = dayFoods.sumOf { it.proteinG.coerceAtLeast(0f).toDouble() }
                val foodC = dayFoods.sumOf { it.carbsG.coerceAtLeast(0f).toDouble() }
                val foodF = dayFoods.sumOf { it.fatG.coerceAtLeast(0f).toDouble() }
                val journalTags = journalByDate[snap.date]?.toExportTags()?.joinToString(";").orEmpty()
                appendLine(
                    listOf(
                        snap.date,
                        snap.stepsCount?.toString().orEmpty(),
                        snap.derivedRestingHrBpm?.let { fmt(it) }.orEmpty(),
                        snap.reportedRestingHrBpm?.let { fmt(it) }.orEmpty(),
                        snap.minHrBpm?.toString().orEmpty(),
                        snap.avgHrBpm?.let { fmt(it) }.orEmpty(),
                        snap.maxHrBpm?.toString().orEmpty(),
                        snap.hrSampleCount.toString(),
                        snap.sleepDurationMinutes?.toString().orEmpty(),
                        snap.exerciseMinutes?.toString().orEmpty(),
                        snap.spo2Percentage?.let { fmt(it) }.orEmpty(),
                        totalWaterMl.toString(),
                        score?.recoveryScore?.toString().orEmpty(),
                        score?.sleepScore?.toString().orEmpty(),
                        score?.strainScore?.let { fmt(it) }.orEmpty(),
                        (score?.baselineDaysAvailable ?: 0).toString(),
                        score?.baselineStatus ?: "CALIBRATING",
                        foodCal.toString(),
                        fmt(foodP),
                        fmt(foodC),
                        fmt(foodF),
                        journalTags
                    ).joinToString(",")
                )
            }
        }
    }

    private fun fmt(value: Double?): String =
        if (value == null || value.isNaN() || value.isInfinite()) "null"
        else String.format(Locale.US, "%.1f", value)

    private fun jsonQuote(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }
}
