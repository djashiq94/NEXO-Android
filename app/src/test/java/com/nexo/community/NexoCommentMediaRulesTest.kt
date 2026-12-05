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
    fun fileSizeMustBePositiveAndAtMost25MiB() {
        assertFalse(NexoCommentMediaRules.isValidFileSize(0))
        assertTrue(NexoCommentMediaRules.isValidFileSize(1))
        assertTrue(NexoCommentMediaRules.isValidFileSize(NexoCommentMediaRules.MAX_FILE_SIZE_BYTES))
        assertFalse(NexoCommentMediaRules.isValidFileSize(NexoCommentMediaRules.MAX_FILE_SIZE_BYTES + 1))
    }
}
