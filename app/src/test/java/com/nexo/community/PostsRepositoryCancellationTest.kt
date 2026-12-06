package com.nexo.community

import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PostsRepositoryCancellationTest {
    @Test
    fun profileOrFeedPostLoadPropagatesOriginalCancellation() = runBlocking {
        val cancellation = CancellationException("post load cancelled")

        val thrown = try {
            runNexoPostsLoad("Feed unavailable.") {
                throw cancellation
            }
            null
        } catch (error: CancellationException) {
            error
        }

        assertSame(cancellation, thrown)
    }

    @Test
    fun postLoadReturnsTheLoadedRows() = runBlocking {
        val result = runNexoPostsLoad("Feed unavailable.") {
            emptyList()
        }

        assertTrue(result.success)
        assertTrue(result.posts.isEmpty())
    }

    @Test
    fun ordinaryPostLoadFailureKeepsExistingFallbackContract() = runBlocking {
        val result = runNexoPostsLoad("Feed unavailable.") {
            throw IllegalStateException("temporary backend error")
        }

        assertFalse(result.success)
        assertEquals("temporary backend error", result.error)
    }
}
