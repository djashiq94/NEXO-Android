package com.nexo.community

import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NexoPresenceConnectionRetryTest {
    @Test
    fun successfulInitialConnectionDoesNotWaitOrEmitRetry() = runBlocking {
        val waits = mutableListOf<Long>()
        var retryCallbackCount = 0

        val result = connectNexoPresenceWithRetry(
            retryDelaysMs = listOf(1_000L, 2_000L),
            connect = { "connected-channel" },
            onRetry = { _, _, _ -> retryCallbackCount += 1 },
            pause = { waits += it }
        )

        assertEquals("connected-channel", result)
        assertEquals(0, retryCallbackCount)
        assertEquals(emptyList<Long>(), waits)
    }

    @Test
    fun initialConnectionRetriesWithIncreasingCappedDelaysUntilItSucceeds() = runBlocking {
        var attempts = 0
        val waits = mutableListOf<Long>()
        val reportedAttempts = mutableListOf<Int>()
        val reportedDelays = mutableListOf<Long>()

        val result = connectNexoPresenceWithRetry(
            retryDelaysMs = listOf(1_000L, 2_000L, 4_000L),
            connect = {
                attempts += 1
                if (attempts < 6) error("temporary connection failure")
                "connected-channel"
            },
            onRetry = { attempt, delayMs, _ ->
                reportedAttempts += attempt
                reportedDelays += delayMs
            },
            pause = { waits += it }
        )

        assertEquals("connected-channel", result)
        assertEquals(6, attempts)
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 4_000L, 4_000L), waits)
        assertEquals(listOf(1, 2, 3, 3, 3), reportedAttempts)
        assertEquals(waits, reportedDelays)
    }

    @Test
    fun diagnosticsCallbackFailureDoesNotStopConnectionRecovery() = runBlocking {
        var attempts = 0
        val waits = mutableListOf<Long>()

        val result = connectNexoPresenceWithRetry(
            retryDelaysMs = listOf(1_000L, 2_000L),
            connect = {
                attempts += 1
                if (attempts == 1) error("temporary connection failure")
                "connected-channel"
            },
            onRetry = { _, _, _ -> error("diagnostics unavailable") },
            pause = { waits += it }
        )

        assertEquals("connected-channel", result)
        assertEquals(2, attempts)
        assertEquals(listOf(1_000L), waits)
    }

    @Test
    fun cancellationStopsInitialConnectionRetryImmediately() = runBlocking {
        val expected = CancellationException("presence connection cancelled")
        val waits = mutableListOf<Long>()
        var retryCallbackCount = 0

        val actual = try {
            connectNexoPresenceWithRetry(
                retryDelaysMs = listOf(1_000L, 2_000L),
                connect = { throw expected },
                onRetry = { _, _, _ -> retryCallbackCount += 1 },
                pause = { waits += it }
            )
            error("Expected cancellation to propagate.")
        } catch (cancelled: CancellationException) {
            cancelled
        }

        assertSame(expected, actual)
        assertEquals(0, retryCallbackCount)
        assertEquals(emptyList<Long>(), waits)
    }

    @Test
    fun cancellationFromRetryCallbackAlsoStopsTheRetryLoop() = runBlocking {
        val expected = CancellationException("presence retry callback cancelled")
        val waits = mutableListOf<Long>()

        val actual = try {
            connectNexoPresenceWithRetry(
                retryDelaysMs = listOf(1_000L, 2_000L),
                connect = { error("temporary connection failure") },
                onRetry = { _, _, _ -> throw expected },
                pause = { waits += it }
            )
            error("Expected cancellation to propagate.")
        } catch (cancelled: CancellationException) {
            cancelled
        }

        assertSame(expected, actual)
        assertEquals(emptyList<Long>(), waits)
    }
}
