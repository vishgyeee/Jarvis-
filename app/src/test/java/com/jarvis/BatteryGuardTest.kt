package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryGuardTest {
    @Test fun chargingAlwaysAllowsFullListening() {
        val advice = BatteryGuard.advise(5, charging = true)
        assertEquals(BatteryGuard.State.CHARGING, advice.state)
        assertEquals(1, advice.delayMultiplier)
        assertTrue(advice.allowBackgroundListening)
    }

    @Test fun healthyBatteryKeepsNormalSpeed() {
        val advice = BatteryGuard.advise(80, charging = false)
        assertEquals(BatteryGuard.State.HEALTHY, advice.state)
        assertEquals(1, advice.delayMultiplier)
        assertTrue(advice.allowBackgroundListening)
    }

    @Test fun lowBatterySlowsTheLoopDown() {
        val advice = BatteryGuard.advise(15, charging = false)
        assertEquals(BatteryGuard.State.SAVING, advice.state)
        assertEquals(2, advice.delayMultiplier)
        assertTrue(advice.allowBackgroundListening)
        assertTrue(advice.message.contains("15%"))
    }

    @Test fun criticalBatteryStopsBackgroundListening() {
        val advice = BatteryGuard.advise(8, charging = false)
        assertEquals(BatteryGuard.State.CRITICAL, advice.state)
        assertEquals(6, advice.delayMultiplier)
        assertTrue(!advice.allowBackgroundListening)
    }

    @Test fun unknownLevelIsTreatedAsNormal() {
        val advice = BatteryGuard.advise(-1, charging = false)
        assertEquals(BatteryGuard.State.UNKNOWN, advice.state)
        assertTrue(advice.allowBackgroundListening)
    }

    @Test fun saverCanBeDisabled() {
        val advice = BatteryGuard.advise(6, charging = false, saverEnabled = false)
        assertEquals(BatteryGuard.State.HEALTHY, advice.state)
        assertTrue(advice.allowBackgroundListening)
        assertEquals(1, advice.delayMultiplier)
    }

    @Test fun thresholdsAreInclusiveAtTheBoundary() {
        assertEquals(BatteryGuard.State.SAVING, BatteryGuard.advise(20, false).state)
        assertEquals(BatteryGuard.State.HEALTHY, BatteryGuard.advise(21, false).state)
        assertEquals(BatteryGuard.State.CRITICAL, BatteryGuard.advise(10, false).state)
    }

    @Test fun delayScalingIsBounded() {
        val saving = BatteryGuard.advise(15, false)
        val critical = BatteryGuard.advise(5, false)
        assertEquals(2000L, BatteryGuard.scaleDelay(1000L, saving))
        assertEquals(60_000L, BatteryGuard.scaleDelay(40_000L, saving))
        assertEquals(300L, BatteryGuard.scaleDelay(10L, saving))
        assertEquals(60_000L, BatteryGuard.scaleDelay(30_000L, critical))
    }
}
