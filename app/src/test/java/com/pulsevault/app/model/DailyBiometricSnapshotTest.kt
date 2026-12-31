package com.pulsevault.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

class DailyBiometricSnapshotTest {

    private val testDate = LocalDate.of(2026, 12, 30)

    @Test
    fun allNullSnapshot_handlesDerivedPropertiesSafely() {
        val snapshot = DailyBiometricSnapshot(date = testDate)

        assertNull(snapshot.averageHeartRateBpm)
        assertNull(snapshot.minHeartRateBpm)
        assertNull(snapshot.maxHeartRateBpm)
        assertNull(snapshot.latestHeartRateSample)
        assertNull(snapshot.totalSleepDuration)
        assertNull(snapshot.totalExerciseDuration)
        assertNull(snapshot.latestBloodPressure)
        assertNull(snapshot.averageBloodPressure)
        assertFalse(snapshot.hasAnyData)
    }

    @Test
    fun emptyLists_avoidDivisionByZeroAndReturnNull() {
        val snapshot = DailyBiometricSnapshot(
            date = testDate,
            heartRateSamples = emptyList(),
            sleepSessions = emptyList(),
            exerciseSessions = emptyList(),
            bloodPressureReadings = emptyList()
        )

        assertNull(snapshot.averageHeartRateBpm)
        assertNull(snapshot.minHeartRateBpm)
        assertNull(snapshot.maxHeartRateBpm)
        assertNull(snapshot.latestHeartRateSample)
        assertNull(snapshot.totalSleepDuration)
        assertNull(snapshot.totalExerciseDuration)
        assertNull(snapshot.latestBloodPressure)
        assertNull(snapshot.averageBloodPressure)
        assertFalse(snapshot.hasAnyData)
    }

    @Test
    fun partialPermissions_preservesGrantedMetricsAndKeepsDeniedNull() {
        val t1 = Instant.parse("2026-12-30T08:00:00Z")
        val t2 = Instant.parse("2026-12-30T09:00:00Z")
        val t3 = Instant.parse("2026-12-30T10:00:00Z")

        val snapshot = DailyBiometricSnapshot(
            date = testDate,
            heartRateSamples = listOf(
                HeartRateSample(timestamp = t2, bpm = 70L),
                HeartRateSample(timestamp = t1, bpm = 60L),
                HeartRateSample(timestamp = t3, bpm = 80L)
            ),
            stepsCount = 5420L,
            restingHeartRateBpm = null,
            sleepSessions = null,
            exerciseSessions = null,
            spo2Percentage = null,
            bloodPressureReadings = null
        )

        assertTrue(snapshot.hasAnyData)
        assertEquals(5420L, snapshot.stepsCount)
        assertEquals(60L, snapshot.minHeartRateBpm)
        assertEquals(80L, snapshot.maxHeartRateBpm)
        assertEquals(70.0, snapshot.averageHeartRateBpm!!, 0.0001)
        assertEquals(HeartRateSample(timestamp = t3, bpm = 80L), snapshot.latestHeartRateSample)
        assertNull(snapshot.bloodPressureReadings)
        assertNull(snapshot.spo2Percentage)
        assertNull(snapshot.sleepSessions)
    }

    @Test
    fun unorderedBloodPressureAndReversedSleepStage_handledSafely() {
        val early = Instant.parse("2026-12-30T07:00:00Z")
        val late = Instant.parse("2026-12-30T19:00:00Z")

        val reversedStage = SleepStage(
            startTime = late,
            endTime = early,
            stage = SleepStageType.DEEP
        )
        assertEquals(Duration.ZERO, reversedStage.duration)

        val snapshot = DailyBiometricSnapshot(
            date = testDate,
            sleepSessions = listOf(
                SleepSession(
                    startTime = early,
                    endTime = early.plus(Duration.ofHours(7)),
                    totalDuration = Duration.ofHours(7),
                    stages = listOf(reversedStage)
                ),
                SleepSession(
                    startTime = late,
                    endTime = late,
                    totalDuration = Duration.ofMinutes(-15),
                    stages = emptyList()
                )
            ),
            bloodPressureReadings = listOf(
                BloodPressureReading(timestamp = late, systolicMmHg = 118.0, diastolicMmHg = 76.0),
                BloodPressureReading(timestamp = early, systolicMmHg = 122.0, diastolicMmHg = 80.0)
            )
        )

        assertEquals(Duration.ofHours(7), snapshot.totalSleepDuration)
        assertEquals(118.0, snapshot.latestBloodPressure!!.systolicMmHg, 0.0001)
        val avgBp = snapshot.averageBloodPressure
        assertNotNull(avgBp)
        assertEquals(120.0, avgBp!!.first, 0.0001)
        assertEquals(78.0, avgBp.second, 0.0001)
    }
}
