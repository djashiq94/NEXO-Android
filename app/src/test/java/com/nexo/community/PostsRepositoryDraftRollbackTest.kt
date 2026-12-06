package com.nexo.community

import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PostsRepositoryDraftRollbackTest {
    @Test
    fun draftCleanupRunsAfterCallerCoroutineIsCancelled() = runBlocking {
        val parent = Job()
        val scope = CoroutineScope(coroutineContext + parent)
        var discardedId: String? = null
        val operation = scope.async {
            try {
                awaitCancellation()
            } catch (cancelled: CancellationException) {
                discardNexoPostDraftAfterFailure("draft-cancelled", cancelled) {
                    discardedId = it
                }
                throw cancelled
            }
        }

        yield()
        parent.cancel()
        try {
            operation.await()
        } catch (_: CancellationException) {
            // Expected: cleanup must complete before cancellation reaches the caller.
        }

        assertEquals("draft-cancelled", discardedId)
    }

    @Test
    fun rollbackFailureIsSuppressedWithoutReplacingOriginalFailure() = runBlocking {
        val original = CancellationException("upload cancelled")
        val cleanup = IllegalStateException("cleanup unavailable")
        var cleanupAttempted = false

        discardNexoPostDraftAfterFailure("draft-rollback", original) {
            cleanupAttempted = true
            throw cleanup
        }

        assertTrue(cleanupAttempted)
        assertSame(cleanup, original.suppressed.single())
        assertEquals("upload cancelled", original.message)
    }
}
