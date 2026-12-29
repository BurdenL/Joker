package com.jerryteam.stresstest

import com.jerryteam.stresstest.engine.StressTestFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StressTestFormattersTest {

    @Test
    fun formatBytes_formatsAcrossUnitsAccurately() {
        assertEquals("0 B", StressTestFormatters.formatBytes(0L))
        assertEquals("0 B", StressTestFormatters.formatBytes(-128L))
        assertEquals("512 B", StressTestFormatters.formatBytes(512L))
        assertEquals("1.0 KB", StressTestFormatters.formatBytes(1024L))
        assertEquals("1.5 KB", StressTestFormatters.formatBytes(1536L))
        assertEquals("16.0 MB", StressTestFormatters.formatBytes(16L * 1024L * 1024L))
        assertEquals("1.00 GB", StressTestFormatters.formatBytes(1024L * 1024L * 1024L))
        assertEquals("2.50 GB", StressTestFormatters.formatBytes((2.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun maxAllocatableBytes_enforcesSafetyReserveFloor() {
        val reserve = StressTestFormatters.SAFETY_RESERVE_BYTES // 100 MB
        val mb = StressTestFormatters.BYTES_PER_MB

        assertEquals(0L, StressTestFormatters.maxAllocatableBytes(0L))
        assertEquals(0L, StressTestFormatters.maxAllocatableBytes(-50L * mb))
        assertEquals(0L, StressTestFormatters.maxAllocatableBytes(50L * mb))
        assertEquals(0L, StressTestFormatters.maxAllocatableBytes(reserve))
        assertEquals(150L * mb, StressTestFormatters.maxAllocatableBytes(250L * mb))
        assertEquals(900L * mb, StressTestFormatters.maxAllocatableBytes(1000L * mb))

        // Custom reserve
        assertEquals(80L * mb, StressTestFormatters.maxAllocatableBytes(100L * mb, 20L * mb))
    }

    @Test
    fun canAllocateStorage_validatesAgainstSafetyCap() {
        val mb = StressTestFormatters.BYTES_PER_MB
        // 300 MB available -> 200 MB safely allocatable (keeping 100 MB free)
        assertTrue(StressTestFormatters.canAllocateStorage(50L * mb, 300L * mb))
        assertTrue(StressTestFormatters.canAllocateStorage(200L * mb, 300L * mb))
        assertFalse(StressTestFormatters.canAllocateStorage(201L * mb, 300L * mb))
        assertFalse(StressTestFormatters.canAllocateStorage(50L * mb, 100L * mb))
        assertFalse(StressTestFormatters.canAllocateStorage(0L, 500L * mb))
        assertFalse(StressTestFormatters.canAllocateStorage(-10L * mb, 500L * mb))
    }

    @Test
    fun formatCountdown_formatsMinutesSecondsAndHours() {
        assertEquals("00:00", StressTestFormatters.formatCountdown(-5L))
        assertEquals("00:00", StressTestFormatters.formatCountdown(0L))
        assertEquals("00:09", StressTestFormatters.formatCountdown(9L))
        assertEquals("01:05", StressTestFormatters.formatCountdown(65L))
        assertEquals("15:00", StressTestFormatters.formatCountdown(900L))
        assertEquals("59:59", StressTestFormatters.formatCountdown(3599L))
        assertEquals("01:00:00", StressTestFormatters.formatCountdown(3600L))
        assertEquals("01:30:45", StressTestFormatters.formatCountdown(5445L))
    }

    @Test
    fun computeUsageFraction_clampsAndHandlesZeroTotal() {
        assertEquals(0f, StressTestFormatters.computeUsageFraction(100L, 0L), 0.0001f)
        assertEquals(0f, StressTestFormatters.computeUsageFraction(-10L, 100L), 0.0001f)
        assertEquals(0.25f, StressTestFormatters.computeUsageFraction(25L, 100L), 0.0001f)
        assertEquals(1f, StressTestFormatters.computeUsageFraction(150L, 100L), 0.0001f)
    }
}
