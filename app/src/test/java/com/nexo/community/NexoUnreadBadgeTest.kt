package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoUnreadBadgeTest {

    @Test
    fun zeroAndNegativeCountsDoNotShowBadge() {
        assertNull(formatNexoUnreadBadgeCount(0L))
        assertNull(formatNexoUnreadBadgeCount(-1L))
    }

    @Test
    fun oneAndTwoDigitCountsRemainExact() {
        assertEquals("1", formatNexoUnreadBadgeCount(1L))
        assertEquals("42", formatNexoUnreadBadgeCount(42L))
        assertEquals("99", formatNexoUnreadBadgeCount(99L))
    }

    @Test
    fun countsAboveNinetyNineUseCompactLabel() {
        assertEquals("99+", formatNexoUnreadBadgeCount(100L))
        assertEquals("99+", formatNexoUnreadBadgeCount(Long.MAX_VALUE))
    }
}
