package com.nexo.community

import org.junit.Assert.assertThrows
import org.junit.Test

class NexoReelValidationTest {

    @Test
    fun acceptsNonEmptyMp4WithinTwentyFiveMegabytes() {
        validateNexoReelMedia("video/mp4", 1L)
        validateNexoReelMedia("VIDEO/MP4", 25L * 1024L * 1024L)
    }

    @Test
    fun rejectsNonMp4Media() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMedia("video/quicktime", 1024L)
        }
    }

    @Test
    fun rejectsMissingMimeType() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMedia(null, 1024L)
        }
    }

    @Test
    fun rejectsEmptyVideo() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMedia("video/mp4", 0L)
        }
    }

    @Test
    fun acceptsMp4WithAValidIsoBaseMediaFileTypeHeader() {
        validateNexoReelMediaContent(
            "video/mp4",
            "0000ftypisom".encodeToByteArray()
        )
    }

    @Test
    fun rejectsAnMp4MimeTypeWhenTheFileHeaderIsNotMp4() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMediaContent("video/mp4", "GIF89a".encodeToByteArray())
        }
    }

    @Test
    fun rejectsATruncatedMp4ContainerHeader() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMediaContent("video/mp4", "ftyp".encodeToByteArray())
        }
    }

    @Test
    fun contentValidationStillEnforcesTheExistingSizeLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMediaContent(
                "video/mp4",
                ByteArray(25 * 1024 * 1024 + 1)
            )
        }
    }

    @Test
    fun rejectsVideosLargerThanTwentyFiveMegabytes() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMedia("video/mp4", 25L * 1024L * 1024L + 1L)
        }
    }
}
