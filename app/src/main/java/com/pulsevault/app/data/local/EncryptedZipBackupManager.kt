package com.pulsevault.app.data.local

import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

data class BackupBundle(
    val snapshots: List<DailySnapshotEntity>,
    val scores: List<DailyScoreEntity>,
    val waterEntries: List<WaterIntakeEntity>,
    val foodLogs: List<FoodLogEntity>,
    val journalEntries: List<JournalEntryEntity>,
    val nutritionProfile: NutritionProfileEntity?
) {
    val totalItemCount: Int
        get() = snapshots.size + waterEntries.size + foodLogs.size + journalEntries.size +
            (if (nutritionProfile != null) 1 else 0)
}

/**
 * Standard password-protected WinZip AES-256 encrypted `.zip` backup & restore manager.
 *
 * Uses `net.lingala.zip4j` (Apache-2.0, pure JVM) to produce standard `.zip` archives
 * containing `metadata.json`, lossless `backup_data.json`, plus human-readable
 * `export_human.json` and `export_human.csv`.
 */
object EncryptedZipBackupManager {
    const val FORMAT_VERSION = 1
    const val MIN_PASSWORD_LENGTH = 8

    private const val ENTRY_METADATA = "metadata.json"
    private const val ENTRY_BACKUP_DATA = "backup_data.json"
    private const val ENTRY_EXPORT_JSON = "export_human.json"
    private const val ENTRY_EXPORT_CSV = "export_human.csv"

    fun exportEncryptedZip(
        bundle: BackupBundle,
        appVersion: String,
        password: CharArray,
        outputFile: File,
        exportedEpochMs: Long = System.currentTimeMillis()
    ): Result<File> {
        if (password.size < MIN_PASSWORD_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Password must be at least $MIN_PASSWORD_LENGTH characters.")
            )
        }
        return try {
            if (outputFile.exists()) outputFile.delete()
            val zip = ZipFile(outputFile, password)
            val metadataJson = buildMetadataJson(appVersion, exportedEpochMs)
            val backupDataJson = serializeBundle(bundle)
            val humanJson = LocalDataExporter.exportAsJson(
                bundle.snapshots, bundle.scores, bundle.waterEntries, bundle.foodLogs, bundle.journalEntries
            )
            val humanCsv = LocalDataExporter.exportAsCsv(
                bundle.snapshots, bundle.scores, bundle.waterEntries, bundle.foodLogs, bundle.journalEntries
            )

            addEncryptedEntry(zip, ENTRY_METADATA, metadataJson)
            addEncryptedEntry(zip, ENTRY_BACKUP_DATA, backupDataJson)
            addEncryptedEntry(zip, ENTRY_EXPORT_JSON, humanJson)
            addEncryptedEntry(zip, ENTRY_EXPORT_CSV, humanCsv)
            Result.success(outputFile)
        } catch (e: Exception) {
            runCatching { outputFile.delete() }
            Result.failure(e)
        }
    }

    fun importEncryptedZip(
        inputFile: File,
        password: CharArray
    ): Result<BackupBundle> {
        if (!inputFile.exists() || inputFile.length() == 0L) {
            return Result.failure(IllegalArgumentException("Backup file is missing or empty."))
        }
        if (password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Password is required."))
        }
        val extractDir = Files.createTempDirectory("lumen-restore-").toFile()
        return try {
            val zip = ZipFile(inputFile, password)
            if (!zip.isValidZipFile) {
                return Result.failure(IllegalArgumentException("Selected file is not a valid ZIP archive."))
            }
            if (!zip.isEncrypted) {
                return Result.failure(SecurityException("Backup archive must be password-encrypted."))
            }
            zip.extractAll(extractDir.absolutePath)

            val metaFile = File(extractDir, ENTRY_METADATA)
            val dataFile = File(extractDir, ENTRY_BACKUP_DATA)
            if (!metaFile.exists() || !dataFile.exists()) {
                return Result.failure(IllegalArgumentException("Archive is missing required Lumen Health backup entries."))
            }
            val metaObj = SimpleJsonParser(metaFile.readText(Charsets.UTF_8)).readObject()
            val version = (metaObj["format_version"] as? Number)?.toInt() ?: -1
            if (version != FORMAT_VERSION) {
                return Result.failure(IllegalArgumentException("Unsupported backup format version: $version"))
            }

            val bundle = deserializeBundle(dataFile.readText(Charsets.UTF_8))
            Result.success(bundle)
        } catch (e: ZipException) {
            val msg = if (e.type == ZipException.Type.WRONG_PASSWORD) {
                "Incorrect backup password."
            } else {
                "Unable to decrypt backup archive."
            }
            Result.failure(SecurityException(msg, e))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            extractDir.deleteRecursively()
        }
    }

    private fun addEncryptedEntry(zip: ZipFile, fileName: String, content: String) {
        val params = ZipParameters().apply {
            fileNameInZip = fileName
            compressionMethod = CompressionMethod.DEFLATE
            isEncryptFiles = true
            encryptionMethod = EncryptionMethod.AES
            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
        }
        ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)).use { input ->
            zip.addStream(input, params)
        }
    }

    private fun buildMetadataJson(appVersion: String, exportedEpochMs: Long): String = buildString {
        append('{')
        append("\"format_version\":").append(FORMAT_VERSION).append(',')
        append("\"app\":\"Lumen Health\",")
        append("\"app_version\":").append(q(appVersion)).append(',')
        append("\"exported_epoch_ms\":").append(exportedEpochMs).append(',')
        append("\"encryption\":\"AES-256\"")
        append('}')
    }

    private fun serializeBundle(bundle: BackupBundle): String = buildString {
        append('{')
        append("\"snapshots\":[")
        bundle.snapshots.forEachIndexed { i, s ->
            if (i > 0) append(',')
            append('{')
            append("\"date\":").append(q(s.date)).append(',')
            append("\"derivedRestingHrBpm\":").append(s.derivedRestingHrBpm ?: "null").append(',')
            append("\"reportedRestingHrBpm\":").append(s.reportedRestingHrBpm ?: "null").append(',')
            append("\"restingHrSource\":").append(qOpt(s.restingHrSource)).append(',')
            append("\"latestHrBpm\":").append(s.latestHrBpm ?: "null").append(',')
            append("\"minHrBpm\":").append(s.minHrBpm ?: "null").append(',')
            append("\"avgHrBpm\":").append(s.avgHrBpm ?: "null").append(',')
            append("\"maxHrBpm\":").append(s.maxHrBpm ?: "null").append(',')
            append("\"hrSampleCount\":").append(s.hrSampleCount).append(',')
            append("\"sleepDurationMinutes\":").append(s.sleepDurationMinutes ?: "null").append(',')
            append("\"sleepSessionCount\":").append(s.sleepSessionCount).append(',')
            append("\"sleepStageSummaryJson\":").append(qOpt(s.sleepStageSummaryJson)).append(',')
            append("\"stepsCount\":").append(s.stepsCount ?: "null").append(',')
            append("\"exerciseMinutes\":").append(s.exerciseMinutes ?: "null").append(',')
            append("\"exerciseSessionCount\":").append(s.exerciseSessionCount).append(',')
            append("\"latestExerciseLabel\":").append(qOpt(s.latestExerciseLabel)).append(',')
            append("\"spo2Percentage\":").append(s.spo2Percentage ?: "null").append(',')
            append("\"latestSystolicMmHg\":").append(s.latestSystolicMmHg ?: "null").append(',')
            append("\"latestDiastolicMmHg\":").append(s.latestDiastolicMmHg ?: "null").append(',')
            append("\"latestBpEpochMs\":").append(s.latestBpEpochMs ?: "null").append(',')
            append("\"bpReadingCount\":").append(s.bpReadingCount).append(',')
            append("\"lastSyncedEpochMs\":").append(s.lastSyncedEpochMs).append(',')
            append("\"hourlyStepsJson\":").append(qOpt(s.hourlyStepsJson)).append(',')
            append("\"hrWaveformJson\":").append(qOpt(s.hrWaveformJson)).append(',')
            append("\"healthConnectWaterMl\":").append(s.healthConnectWaterMl ?: "null")
            append('}')
        }
        append("],\"scores\":[")
        bundle.scores.forEachIndexed { i, sc ->
            if (i > 0) append(',')
            append('{')
            append("\"date\":").append(q(sc.date)).append(',')
            append("\"recoveryScore\":").append(sc.recoveryScore ?: "null").append(',')
            append("\"sleepScore\":").append(sc.sleepScore ?: "null").append(',')
            append("\"dailyLoadScore\":").append(sc.strainScore ?: "null").append(',')
            append("\"baselineRestingHrBpm\":").append(sc.baselineRestingHrBpm ?: "null").append(',')
            append("\"baselineSleepMinutes\":").append(sc.baselineSleepMinutes ?: "null").append(',')
            append("\"baselineDaysAvailable\":").append(sc.baselineDaysAvailable).append(',')
            append("\"baselineStatus\":").append(q(sc.baselineStatus)).append(',')
            append("\"scoreExplanationJson\":").append(q(sc.scoreExplanationJson))
            append('}')
        }
        append("],\"waterEntries\":[")
        bundle.waterEntries.forEachIndexed { i, w ->
            if (i > 0) append(',')
            append('{')
            append("\"date\":").append(q(w.date)).append(',')
            append("\"amountMl\":").append(w.amountMl).append(',')
            append("\"loggedEpochMs\":").append(w.loggedEpochMs).append(',')
            append("\"source\":").append(q(w.source))
            append('}')
        }
        append("],\"foodLogs\":[")
        bundle.foodLogs.forEachIndexed { i, f ->
            if (i > 0) append(',')
            append('{')
            append("\"dateIso\":").append(q(f.dateIso)).append(',')
            append("\"dateEpochDay\":").append(f.dateEpochDay).append(',')
            append("\"mealType\":").append(q(f.mealType)).append(',')
            append("\"name\":").append(q(f.name)).append(',')
            append("\"calories\":").append(f.calories).append(',')
            append("\"proteinG\":").append(f.proteinG).append(',')
            append("\"carbsG\":").append(f.carbsG).append(',')
            append("\"fatG\":").append(f.fatG).append(',')
            append("\"servingLabel\":").append(qOpt(f.servingLabel)).append(',')
            append("\"timestampMs\":").append(f.timestampMs)
            append('}')
        }
        append("],\"journalEntries\":[")
        bundle.journalEntries.forEachIndexed { i, j ->
            if (i > 0) append(',')
            append('{')
            append("\"dateIso\":").append(q(j.dateIso)).append(',')
            append("\"caffeineAfter2Pm\":").append(j.caffeineAfter2Pm).append(',')
            append("\"lateMeal\":").append(j.lateMeal).append(',')
            append("\"alcohol\":").append(j.alcohol).append(',')
            append("\"creatine\":").append(j.creatine).append(',')
            append("\"coldExposure\":").append(j.coldExposure).append(',')
            append("\"eveningStretch\":").append(j.eveningStretch).append(',')
            append("\"updatedEpochMs\":").append(j.updatedEpochMs)
            append('}')
        }
        append("],\"nutritionProfile\":")
        val p = bundle.nutritionProfile
        if (p == null) {
            append("null")
        } else {
            append('{')
            append("\"sex\":").append(q(p.sex)).append(',')
            append("\"ageYears\":").append(p.ageYears ?: "null").append(',')
            append("\"heightCm\":").append(p.heightCm ?: "null").append(',')
            append("\"weightKg\":").append(p.weightKg ?: "null").append(',')
            append("\"activityLevel\":").append(q(p.activityLevel)).append(',')
            append("\"goal\":").append(q(p.goal)).append(',')
            append("\"useManualTargets\":").append(p.useManualTargets).append(',')
            append("\"manualCaloriesKcal\":").append(p.manualCaloriesKcal).append(',')
            append("\"manualProteinG\":").append(p.manualProteinG).append(',')
            append("\"manualCarbsG\":").append(p.manualCarbsG).append(',')
            append("\"manualFatG\":").append(p.manualFatG).append(',')
            append("\"proteinPct\":").append(p.proteinPct).append(',')
            append("\"carbsPct\":").append(p.carbsPct).append(',')
            append("\"fatPct\":").append(p.fatPct)
            append('}')
        }
        append('}')
    }

    @Suppress("UNCHECKED_CAST")
    private fun deserializeBundle(json: String): BackupBundle {
        val root = SimpleJsonParser(json).readObject()
        val snapshots = (root["snapshots"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            DailySnapshotEntity(
                date = m["date"] as String,
                derivedRestingHrBpm = m.dbl("derivedRestingHrBpm"),
                reportedRestingHrBpm = m.dbl("reportedRestingHrBpm"),
                restingHrSource = m["restingHrSource"] as? String,
                latestHrBpm = m.lng("latestHrBpm"),
                minHrBpm = m.lng("minHrBpm"),
                avgHrBpm = m.dbl("avgHrBpm"),
                maxHrBpm = m.lng("maxHrBpm"),
                hrSampleCount = m.int("hrSampleCount") ?: 0,
                sleepDurationMinutes = m.lng("sleepDurationMinutes"),
                sleepSessionCount = m.int("sleepSessionCount") ?: 0,
                sleepStageSummaryJson = m["sleepStageSummaryJson"] as? String,
                stepsCount = m.lng("stepsCount"),
                exerciseMinutes = m.lng("exerciseMinutes"),
                exerciseSessionCount = m.int("exerciseSessionCount") ?: 0,
                latestExerciseLabel = m["latestExerciseLabel"] as? String,
                spo2Percentage = m.dbl("spo2Percentage"),
                latestSystolicMmHg = m.dbl("latestSystolicMmHg"),
                latestDiastolicMmHg = m.dbl("latestDiastolicMmHg"),
                latestBpEpochMs = m.lng("latestBpEpochMs"),
                bpReadingCount = m.int("bpReadingCount") ?: 0,
                lastSyncedEpochMs = m.lng("lastSyncedEpochMs") ?: 0L,
                hourlyStepsJson = m["hourlyStepsJson"] as? String,
                hrWaveformJson = m["hrWaveformJson"] as? String,
                healthConnectWaterMl = m.int("healthConnectWaterMl")
            )
        }
        val scores = (root["scores"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            DailyScoreEntity(
                date = m["date"] as String,
                recoveryScore = m.int("recoveryScore"),
                sleepScore = m.int("sleepScore"),
                // Support both dailyLoadScore (v1.4.0+) and legacy strainScore keys.
                strainScore = m.dbl("dailyLoadScore") ?: m.dbl("strainScore"),
                baselineRestingHrBpm = m.dbl("baselineRestingHrBpm"),
                baselineSleepMinutes = m.dbl("baselineSleepMinutes"),
                baselineDaysAvailable = m.int("baselineDaysAvailable") ?: 0,
                baselineStatus = (m["baselineStatus"] as? String) ?: "CALIBRATING",
                scoreExplanationJson = (m["scoreExplanationJson"] as? String) ?: "{}"
            )
        }
        val waterEntries = (root["waterEntries"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            WaterIntakeEntity(
                id = 0L,
                date = m["date"] as String,
                amountMl = m.int("amountMl") ?: 0,
                loggedEpochMs = m.lng("loggedEpochMs") ?: 0L,
                source = (m["source"] as? String) ?: "LOCAL"
            )
        }
        val foodLogs = (root["foodLogs"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            FoodLogEntity(
                id = 0L,
                dateIso = m["dateIso"] as String,
                dateEpochDay = m.lng("dateEpochDay") ?: 0L,
                mealType = (m["mealType"] as? String) ?: "SNACK",
                name = (m["name"] as? String) ?: "",
                calories = m.int("calories") ?: 0,
                proteinG = m.dbl("proteinG")?.toFloat() ?: 0f,
                carbsG = m.dbl("carbsG")?.toFloat() ?: 0f,
                fatG = m.dbl("fatG")?.toFloat() ?: 0f,
                servingLabel = m["servingLabel"] as? String,
                timestampMs = m.lng("timestampMs") ?: 0L
            )
        }
        val journalEntries = (root["journalEntries"] as? List<Map<String, Any?>>).orEmpty().map { m ->
            JournalEntryEntity(
                dateIso = m["dateIso"] as String,
                caffeineAfter2Pm = m["caffeineAfter2Pm"] as? Boolean ?: false,
                lateMeal = m["lateMeal"] as? Boolean ?: false,
                alcohol = m["alcohol"] as? Boolean ?: false,
                creatine = m["creatine"] as? Boolean ?: false,
                coldExposure = m["coldExposure"] as? Boolean ?: false,
                eveningStretch = m["eveningStretch"] as? Boolean ?: false,
                updatedEpochMs = m.lng("updatedEpochMs") ?: 0L
            )
        }
        val profileMap = root["nutritionProfile"] as? Map<String, Any?>
        val profile = profileMap?.let { m ->
            NutritionProfileEntity(
                id = NutritionProfileEntity.SINGLETON_ID,
                sex = (m["sex"] as? String) ?: "UNSPECIFIED",
                ageYears = m.int("ageYears"),
                heightCm = m.dbl("heightCm")?.toFloat(),
                weightKg = m.dbl("weightKg")?.toFloat(),
                activityLevel = (m["activityLevel"] as? String) ?: "MODERATE",
                goal = (m["goal"] as? String) ?: "MAINTAIN",
                useManualTargets = m["useManualTargets"] as? Boolean ?: false,
                manualCaloriesKcal = m.int("manualCaloriesKcal") ?: 2000,
                manualProteinG = m.int("manualProteinG") ?: 125,
                manualCarbsG = m.int("manualCarbsG") ?: 225,
                manualFatG = m.int("manualFatG") ?: 67,
                proteinPct = m.int("proteinPct") ?: 25,
                carbsPct = m.int("carbsPct") ?: 45,
                fatPct = m.int("fatPct") ?: 30
            )
        }
        return BackupBundle(snapshots, scores, waterEntries, foodLogs, journalEntries, profile)
    }

    private fun Map<String, Any?>.dbl(key: String): Double? = (this[key] as? Number)?.toDouble()
    private fun Map<String, Any?>.lng(key: String): Long? = (this[key] as? Number)?.toLong()
    private fun Map<String, Any?>.int(key: String): Int? = (this[key] as? Number)?.toInt()

    private fun qOpt(value: String?): String = if (value == null) "null" else q(value)
    private fun q(value: String): String = buildString {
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

    private class SimpleJsonParser(private val input: String) {
        private var pos = 0

        fun readObject(): Map<String, Any?> {
            skipWs(); expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWs()
            if (peek() == '}') { pos++; return map }
            while (pos < input.length) {
                skipWs()
                val key = readString()
                skipWs(); expect(':'); skipWs()
                map[key] = readValue()
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    '}' -> { pos++; return map }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun readArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWs()
            if (peek() == ']') { pos++; return list }
            while (pos < input.length) {
                skipWs()
                list.add(readValue())
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> { pos++; return list }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun readValue(): Any? = when (peek()) {
            '"' -> readString()
            '{' -> readObject()
            '[' -> readArray()
            'n' -> { expectLit("null"); null }
            't' -> { expectLit("true"); true }
            'f' -> { expectLit("false"); false }
            else -> readNumber()
        }

        private fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> when (val esc = input[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            sb.append(input.substring(pos, pos + 4).toInt(16).toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < input.length && input[pos] in "-+0123456789.eE") pos++
            val token = input.substring(start, pos)
            return if (token.contains('.') || token.contains('e', true)) token.toDouble() else token.toLong()
        }

        private fun expectLit(lit: String) {
            if (!input.startsWith(lit, pos)) throw IllegalArgumentException("Expected $lit at $pos")
            pos += lit.length
        }

        private fun expect(ch: Char) {
            if (pos >= input.length || input[pos] != ch) throw IllegalArgumentException("Expected '$ch' at $pos")
            pos++
        }

        private fun peek(): Char = if (pos < input.length) input[pos] else '\u0000'
        private fun skipWs() { while (pos < input.length && input[pos].isWhitespace()) pos++ }
    }
}
