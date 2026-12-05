package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoMediaFileRulesTest {
    @Test
    fun acceptsMatchingImageAndVideoHeaders() {
        assertTrue(NexoMediaFileRules.hasValidSignature("image/jpeg", byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte())))
        assertTrue(NexoMediaFileRules.hasValidSignature("image/png", byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)))
        assertTrue(NexoMediaFileRules.hasValidSignature("image/webp", "RIFF0000WEBP".encodeToByteArray()))
        assertTrue(NexoMediaFileRules.hasValidSignature("image/gif", "GIF89a".encodeToByteArray()))
        assertTrue(NexoMediaFileRules.hasValidSignature("video/mp4", "0000ftypisom".encodeToByteArray()))
    }

    @Test
    fun rejectsMimeHeaderMismatchAndTruncatedHeaders() {
        assertFalse(NexoMediaFileRules.hasValidSignature("image/png", "GIF89a".encodeToByteArray()))
        assertFalse(NexoMediaFileRules.hasValidSignature("video/mp4", "ftyp".encodeToByteArray()))
        assertFalse(NexoMediaFileRules.hasValidSignature("image/jpeg", byteArrayOf(0xff.toByte())))
        assertFalse(NexoMediaFileRules.hasValidSignature("application/pdf", "%PDF-1.7".encodeToByteArray()))
    }

    @Test
    fun validatesSupportedTypesAndSizeBounds() {
        assertTrue(NexoMediaFileRules.isSupportedMimeType("image/gif"))
        assertFalse(NexoMediaFileRules.isSupportedMimeType("video/quicktime"))
        assertFalse(NexoMediaFileRules.isValidSize(0))
        assertTrue(NexoMediaFileRules.isValidSize(1))
        assertTrue(NexoMediaFileRules.isValidSize(NexoMediaFileRules.MAX_FILE_SIZE_BYTES))
        assertFalse(NexoMediaFileRules.isValidSize(NexoMediaFileRules.MAX_FILE_SIZE_BYTES + 1))
    }
}
