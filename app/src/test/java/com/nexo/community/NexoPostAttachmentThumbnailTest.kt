package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoPostAttachmentThumbnailTest {
    private fun attachment(id: String = "attachment-1") = NexoPostAttachment(
        attachmentId = id,
        postId = "post-1",
        mediaType = "image",
        mimeType = "image/jpeg",
        storageBucket = "nexo-post-media",
        storagePath = "author-1/post-1/original.jpg",
        fileName = "original.jpg",
        fileSizeBytes = 100_000,
        sortOrder = 0,
        createdAt = "2026-12-27T00:00:00Z",
        signedUrl = "https://storage.example/original"
    )

    private fun thumbnail(
        attachmentId: String = "attachment-1",
        bucket: String = "nexo-post-media",
        mime: String = "image/webp",
        size: Long = 40_000,
        width: Int = 320,
        height: Int = 240
    ) = NexoPostAttachmentThumbnailRow(
        attachmentId = attachmentId,
        storageBucket = bucket,
        storagePath = "author-1/post-1/thumb_preview.webp",
        mimeType = mime,
        fileSizeBytes = size,
        width = width,
        height = height
    )

    @Test
    fun attachesOnlyAuthorizedAndValidThumbnailProjection() {
        val original = attachment()
        val result = applyNexoPostAttachmentThumbnails(
            listOf(original),
            listOf(thumbnail()),
            mapOf("attachment-1" to "https://storage.example/thumbnail")
        ).single()

        assertEquals("https://storage.example/original", result.signedUrl)
        assertEquals("https://storage.example/thumbnail", result.thumbnailSignedUrl)
        assertEquals("image/webp", result.thumbnailMimeType)
        assertEquals(320, result.thumbnailWidth)
        assertEquals(240, result.thumbnailHeight)
    }

    @Test
    fun preservesOriginalWhenThumbnailIsMissingOrInvalid() {
        val original = attachment()
        val noMetadata = applyNexoPostAttachmentThumbnails(
            listOf(original), emptyList(), emptyMap()
        ).single()
        val invalidMetadata = applyNexoPostAttachmentThumbnails(
            listOf(original),
            listOf(thumbnail(bucket = "public-bucket")),
            mapOf("attachment-1" to "https://storage.example/thumbnail")
        ).single()
        val noSignedUrl = applyNexoPostAttachmentThumbnails(
            listOf(original), listOf(thumbnail()), emptyMap()
        ).single()

        assertSame(original, noMetadata)
        assertSame(original, invalidMetadata)
        assertSame(original, noSignedUrl)
        assertNull(noMetadata.thumbnailSignedUrl)
    }

    @Test
    fun ignoresRowsForOtherAttachmentsAndEnforcesDerivativeBounds() {
        val original = attachment()
        val wrongAttachment = applyNexoPostAttachmentThumbnails(
            listOf(original),
            listOf(thumbnail(attachmentId = "another-attachment")),
            mapOf("another-attachment" to "https://storage.example/thumbnail")
        ).single()
        val oversized = applyNexoPostAttachmentThumbnails(
            listOf(original),
            listOf(thumbnail(size = 5L * 1024 * 1024 + 1)),
            mapOf("attachment-1" to "https://storage.example/thumbnail")
        ).single()
        val invalidDimensions = applyNexoPostAttachmentThumbnails(
            listOf(original),
            listOf(thumbnail(width = 5000)),
            mapOf("attachment-1" to "https://storage.example/thumbnail")
        ).single()

        assertTrue(wrongAttachment.thumbnailSignedUrl == null)
        assertTrue(oversized.thumbnailSignedUrl == null)
        assertTrue(invalidDimensions.thumbnailSignedUrl == null)
        assertEquals("https://storage.example/original", oversized.signedUrl)
    }
}
