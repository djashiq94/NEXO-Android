package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoLatestRequestGuardTest {
    @Test
    fun newestRequestInvalidatesEarlierRequest() {
        val guard = NexoLatestRequestGuard()

        val firstRequest = guard.begin()
        assertTrue(guard.isLatest(firstRequest))

        val secondRequest = guard.begin()
        assertFalse(guard.isLatest(firstRequest))
        assertTrue(guard.isLatest(secondRequest))
    }

    @Test
    fun unknownRequestIsNeverCurrent() {
        val guard = NexoLatestRequestGuard()

        assertFalse(guard.isLatest(0L))
        assertFalse(guard.isLatest(-1L))
    }
}
