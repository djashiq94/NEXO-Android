package com.nexo.community

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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


    @Test
    fun messagePageBecomesReadyBeforeMetadataTasksFinish() = runBlocking {
        val pagePublished = CompletableDeferred<Unit>()
        val pageReady = CompletableDeferred<Unit>()
        val metadataStarted = CompletableDeferred<Unit>()
        val releaseMetadata = CompletableDeferred<Unit>()
        var pageVisible = false
        var chatUsable = false

        val request = async {
            runNexoConversationMetadataAfterPageReady(
                isCurrentRequest = { true },
                publishPage = {
                    pageVisible = true
                    pagePublished.complete(Unit)
                },
                onPageReady = {
                    chatUsable = true
                    pageReady.complete(Unit)
                },
                metadataLoads = listOf(
                    {
                        metadataStarted.complete(Unit)
                        releaseMetadata.await()
                    }
                )
            )
        }

        pagePublished.await()
        pageReady.await()
        metadataStarted.await()

        assertTrue(pageVisible)
        assertTrue(chatUsable)
        assertFalse(request.isCompleted)

        releaseMetadata.complete(Unit)
        request.await()
    }

    @Test
    fun staleMessagePageDoesNotPublishOrStartMetadata() = runBlocking {
        var pagePublished = false
        var chatUsable = false
        var metadataStarted = false

        runNexoConversationMetadataAfterPageReady(
            isCurrentRequest = { false },
            publishPage = { pagePublished = true },
            onPageReady = { chatUsable = true },
            metadataLoads = listOf({ metadataStarted = true })
        )

        assertFalse(pagePublished)
        assertFalse(chatUsable)
        assertFalse(metadataStarted)
    }

}
