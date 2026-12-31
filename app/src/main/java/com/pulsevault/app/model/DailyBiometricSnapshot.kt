package com.pulsevault.app.model

import java.time.Duration
import java.time.Instant
import java.time.LocalDate

data class HeartRateSample(
    val timestamp: Instant,
    val bpm: Long
)

enum class SleepStageType {
    UNKNOWN,
    AWAKE,
    SLEEPING,
    OUT_OF_BED,
    LIGHT,
    DEEP,
    REM,
    AWAKE_IN_BED
}

data class SleepStage(
    val startTime: Instant,
    val endTime: Instant,
    val stage: SleepStageType
) {
    val duration: Duration
        get() = clampNonNegative(Duration.between(startTime, endTime))
}

data class SleepSession(
    val startTime: Instant,
    val endTime: Instant,
    val totalDuration: Duration,
    val stages: List<SleepStage> = emptyList()
)

data class ExerciseSession(
    val title: String?,
    val exerciseType: String,
    val startTime: Instant,
    val endTime: Instant,
    val duration: Duration
)

data class BloodPressureReading(
    val timestamp: Instant,
    val systolicMmHg: Double,
    val diastolicMmHg: Double
)

/**
 * Immutable daily snapshot produced by any [com.pulsevault.app.data.HealthDataSource].
 *
 * Nullability convention:
 * - `null` indicates the corresponding permission was denied or the sensor read failed.
 * - An empty list indicates permission was granted, but no records existed for [date].
 */
data class DailyBiometricSnapshot(
    val date: LocalDate,
    val heartRateSamples: List<HeartRateSample>? = null,
    val restingHeartRateBpm: Long? = null,
    val sleepSessions: List<SleepSession>? = null,
    val stepsCount: Long? = null,
    val exerciseSessions: List<ExerciseSession>? = null,
    val spo2Percentage: Double? = null,
    val bloodPressureReadings: List<BloodPressureReading>? = null,
    val hourlyCumulativeSteps: List<Long> = emptyList(),
    val hydrationMl: Int? = null
) {
    val averageHeartRateBpm: Double?
        get() {
            val samples = heartRateSamples
            if (samples.isNullOrEmpty()) return null
            var sum = 0.0
            for (sample in samples) {
                sum += sample.bpm
            }
            return sum / samples.size
        }

    val minHeartRateBpm: Long?
        get() = heartRateSamples?.takeIf { it.isNotEmpty() }?.minOf { it.bpm }

    val maxHeartRateBpm: Long?
        get() = heartRateSamples?.takeIf { it.isNotEmpty() }?.maxOf { it.bpm }

    val latestHeartRateSample: HeartRateSample?
        get() = heartRateSamples?.maxByOrNull { it.timestamp }

    val totalSleepDuration: Duration?
        get() {
            val sessions = sleepSessions
            if (sessions.isNullOrEmpty()) return null
            return sessions.fold(Duration.ZERO) { acc, session ->
                acc.plus(clampNonNegative(session.totalDuration))
            }
        }

    val totalExerciseDuration: Duration?
        get() {
            val sessions = exerciseSessions
            if (sessions.isNullOrEmpty()) return null
            return sessions.fold(Duration.ZERO) { acc, session ->
                acc.plus(clampNonNegative(session.duration))
            }
        }

    val latestBloodPressure: BloodPressureReading?
        get() = bloodPressureReadings?.maxByOrNull { it.timestamp }

    val averageBloodPressure: Pair<Double, Double>?
        get() {
            val readings = bloodPressureReadings
            if (readings.isNullOrEmpty()) return null
            var systolicSum = 0.0
            var diastolicSum = 0.0
            for (reading in readings) {
                systolicSum += reading.systolicMmHg
                diastolicSum += reading.diastolicMmHg
            }
            val count = readings.size
            return (systolicSum / count) to (diastolicSum / count)
        }

    val hasAnyData: Boolean
        get() = !heartRateSamples.isNullOrEmpty() ||
            restingHeartRateBpm != null ||
            !sleepSessions.isNullOrEmpty() ||
            stepsCount != null ||
            !exerciseSessions.isNullOrEmpty() ||
            spo2Percentage != null ||
            !bloodPressureReadings.isNullOrEmpty()
}

private fun clampNonNegative(duration: Duration): Duration =
    if (duration.isNegative) Duration.ZERO else duration
