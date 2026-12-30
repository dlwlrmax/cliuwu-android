package com.cliuwu.app.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressWriteCoalescerTest {
    @Test
    fun periodicWritesCoalesceWhileForcedWritesFlushImmediately() {
        val coalescer = ProgressWriteCoalescer(everyTicks = 3)
        assertFalse(coalescer.shouldWrite(force = false))
        assertFalse(coalescer.shouldWrite(force = false))
        assertTrue(coalescer.shouldWrite(force = false))
        assertFalse(coalescer.shouldWrite(force = false))
        assertTrue(coalescer.shouldWrite(force = true))
        assertFalse(coalescer.shouldWrite(force = false))
        assertFalse(coalescer.shouldWrite(force = false))
        assertTrue(coalescer.shouldWrite(force = false))
    }
}
