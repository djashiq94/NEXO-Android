package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCommentMediaRulesTest {
    @Test
    fun supportedMimeTypesMatchImageGifAndMp4Contract() {
        assertTrue(NexoCommentMediaRules.isSupportedMimeType("image/jpeg"))
        assertTrue(NexoCommentMediaRules.isSupportedMimeType("image/png"))
        assertTrue(NexoCommentMediaRules.isSupportedMimeType("image/webp"))
        assertTrue(NexoCommentMediaRules.isSupportedMimeType("image/gif"))
        assertTrue(NexoCommentMediaRules.isSupportedMimeType("video/mp4"))
        assertFalse(NexoCommentMediaRules.isSupportedMimeType("application/pdf"))
        assertFalse(NexoCommentMediaRules.isSupportedMimeType("video/quicktime"))
    }

    @Test
    fun mediaTypeSeparatesImagesFromMp4AndRejectsUnknownTypes() {
        assertEquals("image", NexoCommentMediaRules.mediaTypeFor("image/gif"))
        assertEquals("video", NexoCommentMediaRules.mediaTypeFor("video/mp4"))
        assertEquals(null, NexoCommentMediaRules.mediaTypeFor("video/webm"))
    }

    @Test
    fun selectionAllowsOneToFourSupportedSizeFiles() {
        assertTrue(NexoCommentMediaRules.isValidSelection(listOf(1024)))
        assertTrue(NexoCommentMediaRules.isValidSelection(listOf(1024, 2048, 4096, 8192)))
        assertFalse(NexoCommentMediaRules.isValidSelection(emptyList()))
        assertFalse(
            NexoCommentMediaRules.isValidSelection(
                List(NexoCommentMediaRules.MAX_ATTACHMENTS + 1) { 1024 }
            )
        )
    }

    @Test
    fun selectionRejectsAnyInvalidFileAndAggregateOver25MiB() {
        assertFalse(NexoCommentMediaRules.isValidSelection(listOf(1024, 0)))
        assertFalse(
            NexoCommentMediaRules.isValidSelection(
                listOf(NexoCommentMediaRules.MAX_FILE_SIZE_BYTES + 1)
            )
        )
        assertFalse(
            NexoCommentMediaRules.isValidSelection(
                listOf(
                    NexoCommentMediaRules.MAX_FILE_SIZE_BYTES,
                    1
                )
            )
        )
        assertTrue(
            NexoCommentMediaRules.isValidSelection(
                listOf(NexoCommentMediaRules.MAX_TOTAL_SELECTION_SIZE_BYTES.toInt())
            )
        )
    }

    @Test
    fun fileSizeMustBePositiveAndAtMost25MiB() {
        assertFalse(NexoCommentMediaRules.isValidFileSize(0))
        assertTrue(NexoCommentMediaRules.isValidFileSize(1))
        assertTrue(NexoCommentMediaRules.isValidFileSize(NexoCommentMediaRules.MAX_FILE_SIZE_BYTES))
        assertFalse(NexoCommentMediaRules.isValidFileSize(NexoCommentMediaRules.MAX_FILE_SIZE_BYTES + 1))
    }
}
