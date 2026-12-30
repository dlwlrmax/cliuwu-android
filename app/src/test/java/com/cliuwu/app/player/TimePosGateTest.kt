package com.cliuwu.app.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimePosGateTest {
    @Test
    fun throttlesSmallPositionUpdatesToInterval() {
        val gate = TimePosGate(minIntervalMillis = 250)
        assertTrue(gate.shouldEmit(10.0, 0))
        assertFalse(gate.shouldEmit(10.1, 100))
        assertFalse(gate.shouldEmit(10.2, 249))
        assertTrue(gate.shouldEmit(10.3, 250))
        assertFalse(gate.shouldEmit(10.4, 400))
    }

    @Test
    fun resetForcesNextEmissionAndNegativePositionsClampToZero() {
        val gate = TimePosGate(minIntervalMillis = 250, jumpSeconds = 1.5)
        assertTrue(gate.shouldEmit(10.0, 1_000))
        assertFalse(gate.shouldEmit(10.2, 1_100))

        gate.reset(10.0)
        assertTrue(gate.shouldEmit(10.2, 1_150))
        assertTrue(gate.shouldEmit(-4.0, 2_000))
        assertFalse(gate.shouldEmit(-5.0, 2_100))
    }

    @Test
    fun emitsImmediatelyOnSeekOrLargeJumpAndIgnoresInvalidValues() {
        val gate = TimePosGate(minIntervalMillis = 250, jumpSeconds = 1.5)
        gate.reset(30.0)
        assertFalse(gate.shouldEmit(Double.NaN, 0))
        assertFalse(gate.shouldEmit(Double.POSITIVE_INFINITY, 0))
        assertTrue(gate.shouldEmit(90.0, 1))
        assertFalse(gate.shouldEmit(90.2, 10))
        assertTrue(gate.shouldEmit(20.0, 20))
    }
}
