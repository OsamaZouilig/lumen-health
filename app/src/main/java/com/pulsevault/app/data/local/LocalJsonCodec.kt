package com.pulsevault.app.data.local

import com.pulsevault.app.domain.scoring.BaselineStatus
import com.pulsevault.app.domain.scoring.RestingHrSource
import com.pulsevault.app.domain.scoring.ScoreComponentDelta
import com.pulsevault.app.domain.scoring.ScoreExplanation
import com.pulsevault.app.domain.scoring.SleepStageBreakdown

/**
 * Pure-Kotlin JSON codec for persisting structured scoring explanations and sleep stages
 * inside Room columns with zero third-party serialization libraries or Android stubs.
 */
object LocalJsonCodec {

    fun encodeSleepStages(breakdown: SleepStageBreakdown?): String? {
        if (breakdown == null || !breakdown.hasStages) return null
        return buildString {
            append('{')
            append("\"deep\":").append(breakdown.deepMinutes).append(',')
            append("\"rem\":").append(breakdown.remMinutes).append(',')
            append("\"light\":").append(breakdown.lightMinutes).append(',')
            append("\"awake\":").append(breakdown.awakeMinutes).append(',')
            append("\"other\":").append(breakdown.otherMinutes)
            append('}')
        }
    }

    fun encodeLongList(values: List<Long>): String? {
        if (values.isEmpty()) return null
        return values.joinToString(prefix = "[", postfix = "]", separator = ",")
    }

    fun decodeLongList(json: String?): List<Long> {
        if (json.isNullOrBlank()) return emptyList()
        val trimmed = json.trim()
        if (!trimmed.startsWith('[') || !trimmed.endsWith(']') || trimmed.length <= 2) return emptyList()
        return trimmed.substring(1, trimmed.length - 1)
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
    }

    fun encodeIntList(values: List<Int>): String? {
        if (values.isEmpty()) return null
        return values.joinToString(prefix = "[", postfix = "]", separator = ",")
    }

    fun decodeIntList(json: String?): List<Int> {
        if (json.isNullOrBlank()) return emptyList()
        val trimmed = json.trim()
        if (!trimmed.startsWith('[') || !trimmed.endsWith(']') || trimmed.length <= 2) return emptyList()
        return trimmed.substring(1, trimmed.length - 1)
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
    }

    fun decodeSleepStages(json: String?): SleepStageBreakdown? {
        if (json.isNullOrBlank()) return null
        return try {
            val map = parseObject(json)
            SleepStageBreakdown(
                deepMinutes = (map["deep"] as? Number)?.toLong() ?: 0L,
                remMinutes = (map["rem"] as? Number)?.toLong() ?: 0L,
                lightMinutes = (map["light"] as? Number)?.toLong() ?: 0L,
                awakeMinutes = (map["awake"] as? Number)?.toLong() ?: 0L,
                otherMinutes = (map["other"] as? Number)?.toLong() ?: 0L
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeScoreExplanation(explanation: ScoreExplanation): String {
        return buildString {
            append('{')
            append("\"baselineStatus\":").append(quote(explanation.baselineStatus.name)).append(',')
            append("\"baselineDaysAvailable\":").append(explanation.baselineDaysAvailable).append(',')
            append("\"restingHrSource\":")
            if (explanation.restingHrSource == null) {
                append("null")
            } else {
                append(quote(explanation.restingHrSource.name))
            }
            append(',')
            append("\"sleepFactors\":").append(encodeFactors(explanation.sleepFactors)).append(',')
            append("\"recoveryFactors\":").append(encodeFactors(explanation.recoveryFactors)).append(',')
            append("\"strainFactors\":").append(encodeFactors(explanation.strainFactors))
            append('}')
        }
    }

    fun decodeScoreExplanation(json: String?): ScoreExplanation? {
        if (json.isNullOrBlank()) return null
        return try {
            val map = parseObject(json)
            val statusName = map["baselineStatus"] as? String ?: BaselineStatus.CALIBRATING.name
            val status = BaselineStatus.entries.firstOrNull { it.name == statusName }
                ?: BaselineStatus.CALIBRATING
            val days = (map["baselineDaysAvailable"] as? Number)?.toInt() ?: 0
            val sourceName = map["restingHrSource"] as? String
            val source = sourceName?.let { name ->
                RestingHrSource.entries.firstOrNull { it.name == name }
            }
            ScoreExplanation(
                baselineStatus = status,
                baselineDaysAvailable = days,
                restingHrSource = source,
                sleepFactors = decodeFactors(map["sleepFactors"]),
                recoveryFactors = decodeFactors(map["recoveryFactors"]),
                strainFactors = decodeFactors(map["strainFactors"])
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeFactors(factors: List<ScoreComponentDelta>): String {
        return buildString {
            append('[')
            factors.forEachIndexed { index, delta ->
                if (index > 0) append(',')
                append('{')
                append("\"factor\":").append(quote(delta.factor)).append(',')
                append("\"actualValue\":").append(quote(delta.actualValue)).append(',')
                append("\"referenceValue\":").append(quote(delta.referenceValue)).append(',')
                append("\"deltaText\":").append(quote(delta.deltaText)).append(',')
                append("\"impactPoints\":").append(delta.impactPoints)
                append('}')
            }
            append(']')
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun decodeFactors(raw: Any?): List<ScoreComponentDelta> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            val obj = item as? Map<String, Any?> ?: return@mapNotNull null
            ScoreComponentDelta(
                factor = obj["factor"] as? String ?: return@mapNotNull null,
                actualValue = obj["actualValue"] as? String ?: "",
                referenceValue = obj["referenceValue"] as? String ?: "",
                deltaText = obj["deltaText"] as? String ?: "",
                impactPoints = (obj["impactPoints"] as? Number)?.toDouble() ?: 0.0
            )
        }
    }

    private fun quote(value: String): String = buildString {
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

    private fun parseObject(json: String): Map<String, Any?> = JsonReader(json).readObject()

    private class JsonReader(private val input: String) {
        private var pos = 0

        fun readObject(): Map<String, Any?> {
            skipWhitespace()
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                map[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated object")
        }

        private fun readArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                skipWhitespace()
                list.add(readValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            throw IllegalArgumentException("Unterminated array")
        }

        private fun readValue(): Any? = when (peek()) {
            '"' -> readString()
            '{' -> readObject()
            '[' -> readArray()
            'n' -> {
                expectLiteral("null")
                null
            }
            't' -> {
                expectLiteral("true")
                true
            }
            'f' -> {
                expectLiteral("false")
                false
            }
            else -> readNumber()
        }

        private fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        val esc = input[pos++]
                        when (esc) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < input.length && input[pos] in "-+0123456789.eE") {
                pos++
            }
            val token = input.substring(start, pos)
            return if (token.contains('.') || token.contains('e', ignoreCase = true)) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun expectLiteral(lit: String) {
            if (!input.startsWith(lit, pos)) {
                throw IllegalArgumentException("Expected '$lit' at $pos")
            }
            pos += lit.length
        }

        private fun expect(ch: Char) {
            if (pos >= input.length || input[pos] != ch) {
                throw IllegalArgumentException("Expected '$ch' at $pos")
            }
            pos++
        }

        private fun peek(): Char = if (pos < input.length) input[pos] else '\u0000'

        private fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }
    }
}
