package com.nexo.community

import java.io.IOException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class NexoResumableUploadTest {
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

        val thrown = assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                retryNexoResumableUpload(initialDelayMillis = 0L) {
                    attempts += 1
                    throw failure
                }
            }
        }

        assertSame(failure, thrown)
        assertEquals(1, attempts)
    }

    @Test
    fun stopsAfterConfiguredAttemptLimit() = runBlocking {
        var attempts = 0
        val failure = IOException("network unavailable")

        val thrown = assertThrows(IOException::class.java) {
            runBlocking {
                retryNexoResumableUpload(maxAttempts = 2, initialDelayMillis = 0L) {
                    attempts += 1
                    throw failure
                }
            }
        }

        assertSame(failure, thrown)
        assertEquals(2, attempts)
    }

    @Test
    fun cancellationIsNeverRetried() = runBlocking {
        var attempts = 0
        val cancellation = CancellationException("upload cancelled")

        val thrown = assertThrows(CancellationException::class.java) {
            runBlocking {
                retryNexoResumableUpload(initialDelayMillis = 0L) {
                    attempts += 1
                    throw cancellation
                }
            }
        }

        assertSame(cancellation, thrown)
        assertEquals(1, attempts)
    }

    @Test
    fun rejectsUnboundedRetryConfiguration() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                retryNexoResumableUpload(maxAttempts = 6, initialDelayMillis = 0L) { "unused" }
            }
        }
    }
}
