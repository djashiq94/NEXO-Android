package com.nexo.community

import java.io.IOException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoResumableUploadTest {
    @Test
    fun retriesIdempotentNonUploadOperationAndReportsNextAttempt() = runBlocking {
        var attempts = 0
        val retryEvents = mutableListOf<Int>()
        val result = retryNexoTransientOperation(
            initialDelayMillis = 0L,
            onRetry = { nextAttempt, _ -> retryEvents += nextAttempt }
        ) {
            attempts += 1
            if (attempts == 1) throw IOException("temporary RPC network interruption")
            "registered-device-id"
        }

        assertEquals("registered-device-id", result)
        assertEquals(2, attempts)
        assertEquals(listOf(2), retryEvents)
    }

    @Test
    fun retriesIoFailureAndReturnsSuccessfulResult() = runBlocking {
        var attempts = 0
        val result = retryNexoResumableUpload(initialDelayMillis = 0L) {
            attempts += 1
            if (attempts < 3) throw IOException("temporary network interruption")
            "uploaded"
        }

        assertEquals("uploaded", result)
        assertEquals(3, attempts)
    }

    @Test
    fun doesNotRetryNonTransientFailure() = runBlocking {
        var attempts = 0
        val failure = IllegalArgumentException("invalid media")

        val thrown = try {
            retryNexoResumableUpload(initialDelayMillis = 0L) {
                attempts += 1
                throw failure
            }
            null
        } catch (error: IllegalArgumentException) {
            error
        }

        assertSame(failure, thrown)
        assertEquals(1, attempts)
    }

    @Test
    fun stopsAfterConfiguredAttemptLimit() = runBlocking {
        var attempts = 0
        val failure = IOException("network unavailable")

        val thrown = try {
            retryNexoResumableUpload(maxAttempts = 2, initialDelayMillis = 0L) {
                attempts += 1
                throw failure
            }
            null
        } catch (error: IOException) {
            error
        }

        assertSame(failure, thrown)
        assertEquals(2, attempts)
    }

    @Test
    fun cancellationIsNeverRetried() = runBlocking {
        var attempts = 0
        val cancellation = CancellationException("upload cancelled")

        val thrown = try {
            retryNexoResumableUpload(initialDelayMillis = 0L) {
                attempts += 1
                throw cancellation
            }
            null
        } catch (error: CancellationException) {
            error
        }

        assertSame(cancellation, thrown)
        assertEquals(1, attempts)
    }

    @Test
    fun rejectsUnboundedRetryConfiguration() = runBlocking {
        val thrown = try {
            retryNexoResumableUpload(maxAttempts = 6, initialDelayMillis = 0L) { "unused" }
            null
        } catch (error: IllegalArgumentException) {
            error
        }
        assertTrue(thrown != null)
    }
}
