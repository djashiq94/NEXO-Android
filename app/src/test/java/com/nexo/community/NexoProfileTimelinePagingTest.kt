package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoProfileTimelinePagingTest {

    @Test
    fun overlappingPagesKeepFirstSeenOrderAndUniquePostIds() {
        val firstPage = listOf(
            profilePost("post-a"),
            profilePost("post-b")
        )
        val overlappingPage = listOf(
            profilePost("post-b"),
            profilePost("post-c"),
            profilePost("post-c")
        )

        val combined = appendUniqueNexoProfilePosts(firstPage, overlappingPage)

        assertEquals(listOf("post-a", "post-b", "post-c"), combined.map { it.postId })
    }

    @Test
    fun attachmentPagesDeduplicateOverlappingAttachmentIds() {
        val first = listOf(profileAttachment("attachment-a"), profileAttachment("attachment-b"))
        val next = listOf(profileAttachment("attachment-b"), profileAttachment("attachment-c"))

        val combined = appendUniqueNexoItemsByKey(first, next) { it.attachmentId }

        assertEquals(listOf("attachment-a", "attachment-b", "attachment-c"), combined.map { it.attachmentId })
    }

    @Test
    fun reelPagesDeduplicateByVideoAttachmentId() {
        val first = listOf(shortVideo("video-a"), shortVideo("video-b"))
        val next = listOf(shortVideo("video-b"), shortVideo("video-c"))

        val combined = appendUniqueNexoItemsByKey(first, next) { it.videoAttachmentId }

        assertEquals(listOf("video-a", "video-b", "video-c"), combined.map { it.videoAttachmentId })
    }

    @Test
    fun sharedPageOffsetAdvancesByRawReturnedRows() {
        assertEquals(40, advanceNexoPageOffset(20, 20))
        assertEquals(20, advanceNexoPageOffset(20, 0))
        assertEquals(Int.MAX_VALUE, advanceNexoPageOffset(Int.MAX_VALUE - 2, 20))
    }

    @Test
    fun nextOffsetAdvancesByServerRowsInsteadOfUniqueDisplayedRows() {
        // The next page overlaps 10 of the 20 displayed rows but still
        // represents 20 consumed rows in the server's offset pagination.
        assertEquals(40, advanceNexoProfileTimelineOffset(20, 20))
    }

    @Test
    fun emptyPagePreservesExistingItemsAndDoesNotAdvanceOffset() {
        val existing = listOf(profilePost("post-a"))

        assertEquals(existing, appendUniqueNexoProfilePosts(existing, emptyList()))
        assertEquals(20, advanceNexoProfileTimelineOffset(20, 0))
    }

    @Test
    fun pageOffsetNeverOverflowsIntegerRange() {
        assertEquals(
            Int.MAX_VALUE,
            advanceNexoProfileTimelineOffset(Int.MAX_VALUE - 1, 20)
        )
    }


    private fun profileAttachment(attachmentId: String) = NexoPostAttachment(
        attachmentId = attachmentId,
        postId = "post-$attachmentId",
        mediaType = "image",
        mimeType = "image/jpeg",
        storageBucket = "nexo-post-media",
        storagePath = "member/$attachmentId.jpg",
        fileName = "$attachmentId.jpg",
        fileSizeBytes = 1024L,
        sortOrder = 0,
        createdAt = "2026-12-01T10:00:00Z"
    )

    private fun shortVideo(attachmentId: String) = NexoShortVideoItem(
        postId = "post-$attachmentId",
        authorId = "member-id",
        content = attachmentId,
        visibility = "public",
        createdAt = "2026-12-01T10:00:00Z",
        videoAttachmentId = attachmentId,
        videoPostId = "post-$attachmentId",
        videoStorageBucket = "nexo-post-media",
        videoStoragePath = "member/$attachmentId.mp4",
        videoFileName = "$attachmentId.mp4",
        videoMimeType = "video/mp4",
        videoFileSizeBytes = 1024L,
        videoCreatedAt = "2026-12-01T10:00:00Z"
    )

    private fun profilePost(postId: String) = NexoPost(
        postId = postId,
        authorId = "member-id",
        authorName = "Timeline member",
        content = postId,
        visibility = "public",
        createdAt = "2026-12-01T10:00:00Z"
    )
}
