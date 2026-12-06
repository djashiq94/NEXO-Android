package com.nexo.community

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoReelInputCancellationTest {
    @Test
    fun readsSelectedVideoBytesInOrder() = runBlocking {
        val expected = ByteArray(20_000) { (it % 251).toByte() }
        val result = readNexoReelBytes(ByteArrayInputStream(expected))
        assertArrayEquals(expected, result)
    }

    @Test
    fun rejectsInputThatExceedsTheConfiguredLimit() = runBlocking {
        val failure = runCatching {
            readNexoReelBytes(
                input = ByteArrayInputStream(byteArrayOf(1, 2, 3, 4)),
                maxBytes = 3
            )
        }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun cancellationDuringBlockingReadIsObservedBeforeAnotherChunk() = runBlocking {
        val parentJob = Job()
        val scope = CoroutineScope(coroutineContext + parentJob)
        val reads = AtomicInteger(0)
        val source = object : InputStream() {
            override fun read(): Int = -1

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                reads.incrementAndGet()
                buffer[offset] = 42
                parentJob.cancel(CancellationException("Reel selection cancelled"))
                return 1
            }
        }

        val task = scope.async { readNexoReelBytes(source) }
        val failure = runCatching { task.await() }.exceptionOrNull()
        assertNotNull(failure)
        assertTrue(failure is CancellationException)
        assertEquals(1, reads.get())
    }
}
