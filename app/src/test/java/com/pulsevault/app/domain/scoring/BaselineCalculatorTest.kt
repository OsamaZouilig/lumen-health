package com.pulsevault.app.domain.scoring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class BaselineCalculatorTest {

    private val targetDate = LocalDate.of(2026, 12, 30)

    @Test
    fun coldStart_lessThanThreePriorDays_marksCalibrating() {
        val twoDays = listOf(
            HistoricalDayRecord(targetDate.minusDays(1), 56.0, 450L, 7000L, 10.0),
            HistoricalDayRecord(targetDate.minusDays(2), 58.0, 480L, 8000L, 12.0)
        )

        val empty = BaselineCalculator.calculate(targetDate, emptyList())
        assertEquals(BaselineStatus.CALIBRATING, empty.status)
        assertEquals(0, empty.daysAvailable)
        assertEquals("CALIBRATING (0/3 days)", empty.statusLabel)

        val partial = BaselineCalculator.calculate(targetDate, twoDays)
        assertEquals(BaselineStatus.CALIBRATING, partial.status)
        assertEquals(2, partial.daysAvailable)
        assertEquals("CALIBRATING (2/3 days)", partial.statusLabel)
    }

    @Test
    fun rollingWindow_excludesTargetDateFutureAndOlderThan14Days() {
        val history = buildList {
            // Too old (15 days ago) — must be excluded
            add(HistoricalDayRecord(targetDate.minusDays(15), 99.0, 100L, 100L, 20.0))
            // Valid 14-day window (1..14 days prior)
            for (d in 1L..14L) {
                add(HistoricalDayRecord(targetDate.minusDays(d), 60.0, 460L, 8000L, 11.0))
            }
            // Today & future — must be excluded
            add(HistoricalDayRecord(targetDate, 40.0, 600L, 25000L, 21.0))
            add(HistoricalDayRecord(targetDate.plusDays(1), 35.0, 600L, 30000L, 21.0))
        }

        val baseline = BaselineCalculator.calculate(targetDate, history)

        assertEquals(BaselineStatus.READY, baseline.status)
        assertEquals(14, baseline.daysAvailable)
        assertNotNull(baseline.restingHr)
        assertEquals(60.0, baseline.restingHr!!.mean, 0.001)
        assertEquals(0.0, baseline.restingHr!!.stdDev, 0.001)
        assertFalse(baseline.restingHr!!.stdDev.isNaN())
    }

    @Test
    fun zeroVariance_computesZeroStdDevWithoutNaN() {
        val history = (1L..5L).map { d ->
            HistoricalDayRecord(targetDate.minusDays(d), 55.0, 480L, 9000L, 9.5)
        }

        val baseline = BaselineCalculator.calculate(targetDate, history)

        assertEquals(BaselineStatus.READY, baseline.status)
        assertEquals(55.0, baseline.restingHr!!.mean, 0.001)
        assertEquals(0.0, baseline.restingHr!!.stdDev, 0.001)
        assertEquals(480.0, baseline.sleepMinutes!!.mean, 0.001)
        assertEquals(0.0, baseline.sleepMinutes!!.stdDev, 0.001)
    }
}
