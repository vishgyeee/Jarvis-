package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineeringAssistantTest {
    @Test fun ohmsLawSolvesEachMissingValue() {
        assertEquals(20.0, EngineeringAssistant.ohmsLaw(null, 2.0, 10.0)!!.value, 0.001)
        assertEquals(2.0, EngineeringAssistant.ohmsLaw(12.0, null, 6.0)!!.value, 0.001)
        assertEquals(6.0, EngineeringAssistant.ohmsLaw(12.0, 2.0, null)!!.value, 0.001)
        assertNull(EngineeringAssistant.ohmsLaw(12.0, 2.0, 6.0))
        assertNull(EngineeringAssistant.ohmsLaw(12.0, null, 0.0))
        assertNull(EngineeringAssistant.ohmsLaw(null, null, 10.0))
    }

    @Test fun powerAndVoltageDivider() {
        assertEquals(1150.0, EngineeringAssistant.electricalPower(230.0, 5.0)!!.value, 0.001)
        assertNull(EngineeringAssistant.electricalPower(-5.0, 2.0))
        val divider = EngineeringAssistant.voltageDivider(12.0, 10_000.0, 4_700.0)!!
        assertEquals(3.8367, divider.value, 0.001)
        assertEquals(0.0008163, EngineeringAssistant.voltageDividerCurrent(12.0, 10_000.0, 4_700.0)!!.value, 0.0000005)
        assertNull(EngineeringAssistant.voltageDivider(12.0, 0.0, 0.0))
    }

    @Test fun rcTimeConstantUsesOhmsTimesFarads() {
        val rc = EngineeringAssistant.rcTimeConstant(10_000.0, 100.0)!!
        assertEquals(1.0, rc.tauSeconds, 0.001)
        assertEquals(5.0, rc.fullChargeSeconds, 0.001)
        assertEquals(0.6931, rc.halfChargeSeconds, 0.001)
        assertEquals("τ = R × C; 5τ ≈ 99.3% charge; t½ = 0.693 × τ", rc.formula)
        assertNull(EngineeringAssistant.rcTimeConstant(0.0, 100.0))
        assertNull(EngineeringAssistant.rcTimeConstant(1000.0, -5.0))
    }

    @Test fun gearPairReducesSpeedAndMultipliesTorque() {
        val gears = EngineeringAssistant.gearPair(10, 30, 1500.0)!!
        assertEquals(500.0, gears.first, 0.001)
        assertEquals(3.0, gears.second, 0.001)
        assertNull(EngineeringAssistant.gearPair(0, 30, 1500.0))
        assertNull(EngineeringAssistant.gearPair(10, 30, 0.0))
    }

    @Test fun projectileUsesIdealFormulas() {
        val shot = EngineeringAssistant.projectile(20.0, 45.0)!!
        assertEquals(40.77, shot.rangeMeters, 0.05)
        assertEquals(10.19, shot.apexHeightMeters, 0.02)
        assertEquals(2.883, shot.flightSeconds, 0.01)
        assertTrue(shot.assumption.contains("No air resistance"))
        assertNull(EngineeringAssistant.projectile(0.0, 45.0))
        assertNull(EngineeringAssistant.projectile(20.0, 90.0))
    }

    @Test fun temperatureConversionIsExact() {
        assertEquals(212.0, EngineeringAssistant.convertTemperature(100.0, "C", "F")!!.value, 0.001)
        assertEquals(0.0, EngineeringAssistant.convertTemperature(32.0, "F", "C")!!.value, 0.001)
        assertEquals(-273.15, EngineeringAssistant.convertTemperature(0.0, "K", "C")!!.value, 0.001)
        assertEquals(100.0, EngineeringAssistant.convertTemperature(100.0, "C", "c")!!.value, 0.001)
        assertNull(EngineeringAssistant.convertTemperature(-500.0, "C", "F"))
        assertNull(EngineeringAssistant.convertTemperature(10.0, "X", "C"))
    }

    @Test fun measureConversionUsesStandardFactors() {
        assertEquals(1000.0, EngineeringAssistant.convertMeasure(1.0, "length", "km", "m")!!.value, 0.001)
        assertEquals(2.54, EngineeringAssistant.convertMeasure(1.0, "length", "inch", "cm")!!.value, 0.001)
        assertEquals(0.4536, EngineeringAssistant.convertMeasure(1.0, "mass", "lb", "kg")!!.value, 0.001)
        assertEquals(3.6, EngineeringAssistant.convertMeasure(1.0, "speed", "m/s", "km/h")!!.value, 0.001)
        assertNull(EngineeringAssistant.convertMeasure(1.0, "volume", "l", "ml"))
        assertNull(EngineeringAssistant.convertMeasure(1.0, "length", "km", "parsec"))
    }

    @Test fun formatsCompactNumbers() {
        assertEquals("3.5 V", EngineeringAssistant.format(3.5, "V"))
        assertEquals("1500.0 W", EngineeringAssistant.format(1500.0, "W"))
    }
}
