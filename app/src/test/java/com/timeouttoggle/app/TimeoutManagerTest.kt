package com.timeouttoggle.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TimeoutManagerTest {

    @Test
    fun computeNextTimeoutMs_togglesDefaultPresets() {
        assertEquals(TimeoutManager.TIMEOUT_LONG_MS, TimeoutManager.computeNextTimeoutMs(30_000))
        assertEquals(TimeoutManager.TIMEOUT_LONG_MS, TimeoutManager.computeNextTimeoutMs(15_000))
        assertEquals(TimeoutManager.TIMEOUT_LONG_MS, TimeoutManager.computeNextTimeoutMs(-1))
        assertEquals(TimeoutManager.TIMEOUT_SHORT_MS, TimeoutManager.computeNextTimeoutMs(30_001))
        assertEquals(TimeoutManager.TIMEOUT_SHORT_MS, TimeoutManager.computeNextTimeoutMs(60_000))
        assertEquals(TimeoutManager.TIMEOUT_SHORT_MS, TimeoutManager.computeNextTimeoutMs(1_800_000))
    }

    @Test
    fun computeNextTimeoutMs_togglesCustomPresets() {
        val short15s = 15_000
        val long10m = 600_000
        assertEquals(long10m, TimeoutManager.computeNextTimeoutMs(10_000, short15s, long10m))
        assertEquals(long10m, TimeoutManager.computeNextTimeoutMs(15_000, short15s, long10m))
        assertEquals(short15s, TimeoutManager.computeNextTimeoutMs(15_001, short15s, long10m))
        assertEquals(short15s, TimeoutManager.computeNextTimeoutMs(600_000, short15s, long10m))
    }

    @Test
    fun validatePresets_enforcesBoundsAndOrdering() {
        assertNull(TimeoutManager.validatePresets(30, 30))
        assertNull(TimeoutManager.validatePresets(5, 1))
        assertNull(TimeoutManager.validatePresets(60, 2))

        assertNotNull(TimeoutManager.validatePresets(4, 30))
        assertNotNull(TimeoutManager.validatePresets(3601, 120))
        assertNotNull(TimeoutManager.validatePresets(30, 0))
        assertNotNull(TimeoutManager.validatePresets(30, 1441))
        assertNotNull(TimeoutManager.validatePresets(60, 1))
        assertNotNull(TimeoutManager.validatePresets(120, 1))
    }

    @Test
    fun formatLabels_formatCompactReadableAndReadoutStrings() {
        assertEquals("30s", TimeoutManager.formatCompactLabel(30_000))
        assertEquals("45s", TimeoutManager.formatCompactLabel(45_000))
        assertEquals("30m", TimeoutManager.formatCompactLabel(1_800_000))
        assertEquals("10m", TimeoutManager.formatCompactLabel(600_000))

        assertEquals("30 sec", TimeoutManager.formatReadableLabel(30_000))
        assertEquals("30 min", TimeoutManager.formatReadableLabel(1_800_000))
        assertEquals("15 min", TimeoutManager.formatReadableLabel(900_000))

        assertEquals("30 sec (30000 ms)", TimeoutManager.formatTimeoutReadout(30_000))
        assertEquals("30 min (1800000 ms)", TimeoutManager.formatTimeoutReadout(1_800_000))
        assertEquals("2 min (120000 ms)", TimeoutManager.formatTimeoutReadout(120_000))
        assertEquals("Never (-1 ms)", TimeoutManager.formatTimeoutReadout(-1))
        assertEquals("500 ms", TimeoutManager.formatTimeoutReadout(500))
    }
}
