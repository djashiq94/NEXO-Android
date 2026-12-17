package com.nexo.community

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class NexoConflatedRefreshQueueTest {
    @Test
    fun burstsAreCoalescedAndRefreshesNeverOverlap() = runBlocking {
        val requests = Channel<Unit>(Channel.CONFLATED)
        val refreshCount = AtomicInteger(0)
        val activeRefreshes = AtomicInteger(0)
        val maxActiveRefreshes = AtomicInteger(0)
        val firstRefreshStarted = CompletableDeferred<Unit>()
        val allowFirstRefreshToFinish = CompletableDeferred<Unit>()
        val secondRefreshStarted = CompletableDeferred<Unit>()

        val worker = launch {
            collectNexoConflatedRefreshRequests(
                requests = requests,
                quietPeriodMs = 25L
            ) {
                val currentCount = refreshCount.incrementAndGet()
                val active = activeRefreshes.incrementAndGet()
                maxActiveRefreshes.updateAndGet { current -> maxOf(current, active) }
                try {
                    when (currentCount) {
                        1 -> {
                            firstRefreshStarted.complete(Unit)
                            allowFirstRefreshToFinish.await()
                        }
                        2 -> secondRefreshStarted.complete(Unit)
                    }
                } finally {
                    activeRefreshes.decrementAndGet()
                }
            }
        }

        try {
            requests.trySend(Unit)
            repeat(5) {
                delay(3L)
                requests.trySend(Unit)
            }

            withTimeout(1_000L) { firstRefreshStarted.await() }
            repeat(8) { requests.trySend(Unit) }
            allowFirstRefreshToFinish.complete(Unit)
            withTimeout(1_000L) { secondRefreshStarted.await() }

            delay(100L)
            assertEquals(2, refreshCount.get())
            assertEquals(1, maxActiveRefreshes.get())
        } finally {
            requests.close()
            worker.cancelAndJoin()
        }
    }
}
