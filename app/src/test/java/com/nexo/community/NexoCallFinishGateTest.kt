package com.nexo.community

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCallFinishGateTest {

    @Test
    fun repeatedFinishSignalsRunCleanupOnlyOnce() {
        val cleanupCount = AtomicInteger(0)
        val gate = NexoCallFinishGate { cleanupCount.incrementAndGet() }

        assertTrue(gate.finish())
        assertFalse(gate.finish())
        assertFalse(gate.finish())
        assertTrue(gate.isFinished)
        assertEquals(1, cleanupCount.get())
    }

    @Test
    fun racingFinishSignalsRunCleanupExactlyOnce() {
        val cleanupCount = AtomicInteger(0)
        val gate = NexoCallFinishGate { cleanupCount.incrementAndGet() }
        val workers = 12
        val ready = CountDownLatch(workers)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(workers)

        try {
            val futures = (0 until workers).map {
                executor.submit<Boolean> {
                    ready.countDown()
                    start.await()
                    gate.finish()
                }
            }

            assertTrue(ready.await(3, TimeUnit.SECONDS))
            start.countDown()
            futures.forEach { it.get(3, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertTrue(gate.isFinished)
        assertEquals(1, cleanupCount.get())
    }

    @Test
    fun finishedStateIsSetBeforeCleanupRuns() {
        lateinit var gate: NexoCallFinishGate
        var observedFinished = false

        gate = NexoCallFinishGate {
            observedFinished = gate.isFinished
        }

        assertTrue(gate.finish())
        assertTrue(observedFinished)
    }
}
