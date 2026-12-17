package com.nexo.community

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class NexoConversationMetadataConcurrencyTest {
    @Test
    fun independentMetadataOperationsStartBeforeAnyOneFinishes() = runBlocking {
        val started = AtomicInteger(0)
        val allStarted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()

        suspend fun waitForRelease() {
            if (started.incrementAndGet() == 3) {
                allStarted.complete(Unit)
            }
            release.await()
        }

        val operation = async {
            runNexoConversationMetadataConcurrently(
                listOf(
                    { waitForRelease() },
                    { waitForRelease() },
                    { waitForRelease() }
                )
            )
        }

        allStarted.await()
        assertEquals(3, started.get())
        release.complete(Unit)
        operation.await()
    }

    @Test
    fun cancellingConversationLoadCancelsEveryMetadataOperation() = runBlocking {
        val started = AtomicInteger(0)
        val cancelled = AtomicInteger(0)
        val allStarted = CompletableDeferred<Unit>()
        val allCancelled = CompletableDeferred<Unit>()

        suspend fun waitUntilCancelled() {
            if (started.incrementAndGet() == 3) {
                allStarted.complete(Unit)
            }
            try {
                awaitCancellation()
            } finally {
                if (cancelled.incrementAndGet() == 3) {
                    allCancelled.complete(Unit)
                }
            }
        }

        val operation = launch {
            runNexoConversationMetadataConcurrently(
                listOf(
                    { waitUntilCancelled() },
                    { waitUntilCancelled() },
                    { waitUntilCancelled() }
                )
            )
        }

        allStarted.await()
        operation.cancelAndJoin()
        allCancelled.await()
        assertEquals(3, cancelled.get())
    }
}
