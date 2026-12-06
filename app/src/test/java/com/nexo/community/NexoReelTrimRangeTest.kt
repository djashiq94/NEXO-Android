package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoReelTrimRangeTest {
    @Test
    fun acceptsFullDurationAndPartialTrimRanges() {
        assertEquals(
            NexoReelTrimRange(0L, 60_000L),
            validateNexoReelTrimRange(60_000L, 0L, 60_000L)
        )
        assertEquals(
            NexoReelTrimRange(12_000L, 48_000L),
            validateNexoReelTrimRange(60_000L, 12_000L, 48_000L)
        )
    }

    @Test
    fun fullRangeDoesNotTriggerTranscode() {
        val range = validateNexoReelTrimRange(90_000L, 0L, 90_000L)
        assertFalse(isNexoReelTrimRequired(90_000L, range))
    }

    @Test
    fun partialRangeTriggersTranscode() {
        val range = validateNexoReelTrimRange(90_000L, 5_000L, 80_000L)
        assertTrue(isNexoReelTrimRequired(90_000L, range))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeStart() {
        validateNexoReelTrimRange(10_000L, -1L, 10_000L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEndBeyondSourceDuration() {
        validateNexoReelTrimRange(10_000L, 0L, 10_001L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSegmentsShorterThanOneSecond() {
        validateNexoReelTrimRange(10_000L, 4_000L, 4_999L)
    }

    @Test
    fun formatsTimelineTimestamps() {
        assertEquals("00:00", formatNexoReelTimestamp(999L))
        assertEquals("01:05", formatNexoReelTimestamp(65_999L))
        assertEquals("12:00", formatNexoReelTimestamp(720_000L))
    }
}
