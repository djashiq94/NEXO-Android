package com.nexo.community

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoReelPublishLifecycleTest {

    private val sampleVideo = NexoSelectedReel(
        bytes = byteArrayOf(1, 2, 3, 4),
        fileName = "test.mp4"
    )

    @Test
    fun successfulPublishRetainsDraftAndReturnsItsId() = runBlocking {
        val deleted = mutableListOf<String>()
        val uploaded = mutableListOf<String>()
        val published = mutableListOf<String>()

        val result = publishNexoReelDraft(
            video = sampleVideo,
            caption = "Test reel",
            visibility = "friends",
            createDraft = { _, _ -> "draft-1" },
            uploadAttachment = { id, video ->
                assertEquals(sampleVideo.fileName, video.fileName)
                uploaded += id
            },
            publishDraft = { id ->
                published += id
                true
            },
            discardDraft = { deleted += it }
        )

        assertEquals("draft-1", result)
        assertEquals(listOf("draft-1"), uploaded)
        assertEquals(listOf("draft-1"), published)
        assertTrue(deleted.isEmpty())
    }

    @Test
    fun uploadFailureDiscardsTheCreatedDraft() = runBlocking {
        val deleted = mutableListOf<String>()
        val expected = IllegalStateException("upload failed")

        val actual = runCatching {
            publishNexoReelDraft(
                video = sampleVideo,
                caption = "",
                visibility = "public",
                createDraft = { _, _ -> "draft-2" },
                uploadAttachment = { _, _ -> throw expected },
                publishDraft = { true },
                discardDraft = { deleted += it }
            )
        }.exceptionOrNull()

        assertSame(expected, actual)
        assertEquals(listOf("draft-2"), deleted)
    }

    @Test
    fun falsePublishResultDiscardsTheDraft() = runBlocking {
        val deleted = mutableListOf<String>()

        val actual = runCatching {
            publishNexoReelDraft(
                video = sampleVideo,
                caption = "Not published",
                visibility = "friends",
                createDraft = { _, _ -> "draft-3" },
                uploadAttachment = { _, _ -> Unit },
                publishDraft = { false },
                discardDraft = { deleted += it }
            )
        }.exceptionOrNull()

        assertTrue(actual is IllegalStateException)
        assertEquals(listOf("draft-3"), deleted)
    }

    @Test
    fun draftCreationFailureDoesNotAttemptCleanup() = runBlocking {
        val deleted = mutableListOf<String>()
        val expected = IllegalArgumentException("draft creation failed")

        val actual = runCatching {
            publishNexoReelDraft(
                video = sampleVideo,
                caption = "Test",
                visibility = "friends",
                createDraft = { _, _ -> throw expected },
                uploadAttachment = { _, _ -> Unit },
                publishDraft = { true },
                discardDraft = { deleted += it }
            )
        }.exceptionOrNull()

        assertSame(expected, actual)
        assertTrue(deleted.isEmpty())
    }

    @Test
    fun cancellationDiscardsDraftAndRethrowsCancellation() = runBlocking {
        val deleted = mutableListOf<String>()
        val expected = CancellationException("cancel upload")

        val actual = runCatching {
            publishNexoReelDraft(
                video = sampleVideo,
                caption = "Test",
                visibility = "friends",
                createDraft = { _, _ -> "draft-4" },
                uploadAttachment = { _, _ -> throw expected },
                publishDraft = { true },
                discardDraft = { deleted += it }
            )
        }.exceptionOrNull()

        assertSame(expected, actual)
        assertEquals(listOf("draft-4"), deleted)
    }

    @Test
    fun failedCleanupDoesNotReplaceOriginalPublishFailure() = runBlocking {
        val expected = IllegalStateException("publish failed")
        val cleanupError = IllegalStateException("cleanup failed")

        val actual = runCatching {
            publishNexoReelDraft(
                video = sampleVideo,
                caption = "Test",
                visibility = "friends",
                createDraft = { _, _ -> "draft-5" },
                uploadAttachment = { _, _ -> Unit },
                publishDraft = { throw expected },
                discardDraft = { throw cleanupError }
            )
        }.exceptionOrNull()

        assertSame(expected, actual)
        assertEquals(1, actual?.suppressed?.size)
        assertSame(cleanupError, actual?.suppressed?.first())
    }
}
