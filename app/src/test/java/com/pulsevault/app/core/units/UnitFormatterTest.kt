package com.pulsevault.app.core.units

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

class UnitFormatterTest {

    @Test
    fun water_mlAndFlOzRoundTripAndLabels() {
        val flOz = UnitFormatter.mlToFlOz(500)
        assertEquals(16.907, flOz, 0.01)
        assertEquals(500, UnitFormatter.flOzToMl(flOz))
        assertEquals(237, UnitFormatter.flOzToMl(8.0))
        assertEquals(473, UnitFormatter.flOzToMl(16.0))

        assertEquals(250 to 500, UnitFormatter.quickAddAmountsMl(UnitSystem.METRIC))
        assertEquals(237 to 473, UnitFormatter.quickAddAmountsMl(UnitSystem.IMPERIAL))
        assertEquals("+250 ml" to "+500 ml", UnitFormatter.quickAddLabels(UnitSystem.METRIC))
        assertEquals("+8 oz" to "+16 oz", UnitFormatter.quickAddLabels(UnitSystem.IMPERIAL))
    }

    @Test
    fun weight_kgAndLbsRoundTrip() {
        val lbs = UnitFormatter.kgToLbs(75.0f)
        assertEquals(165.3465f, lbs, 0.01f)
        assertEquals(75.0f, UnitFormatter.lbsToKg(lbs), 0.01f)
        assertEquals("75.0 kg", UnitFormatter.formatWeight(75.0f, UnitSystem.METRIC))
        assertEquals("165.3 lbs", UnitFormatter.formatWeight(75.0f, UnitSystem.IMPERIAL))
    }

    @Test
    fun height_cmAndFeetInchesRoundTrip() {
        val (ft, inch) = UnitFormatter.cmToFeetInches(180f)
        assertEquals(5, ft)
        assertEquals(11, inch)
        val roundTripCm = UnitFormatter.feetInchesToCm(ft, inch)
        assertTrueClose(180f, roundTripCm, 1.0f)
        assertEquals("180 cm", UnitFormatter.formatHeight(180f, UnitSystem.METRIC))
        assertEquals("5' 11\"", UnitFormatter.formatHeight(180f, UnitSystem.IMPERIAL))
    }

    @Test
    fun distanceAndTemperature_roundTrip() {
        val miles = UnitFormatter.kmToMiles(10.0)
        assertEquals(6.2137, miles, 0.001)
        assertEquals(10.0, UnitFormatter.milesToKm(miles), 0.001)

        val f = UnitFormatter.celsiusToFahrenheit(37.0)
        assertEquals(98.6, f, 0.01)
        assertEquals(37.0, UnitFormatter.fahrenheitToCelsius(f), 0.01)
    }

    private fun assertTrueClose(expected: Float, actual: Float, tolerance: Float) {
        if (abs(expected - actual) > tolerance) {
            throw AssertionError("Expected ~$expected (±$tolerance), got $actual")
        }
    }
}
