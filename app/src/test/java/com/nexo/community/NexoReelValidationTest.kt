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
    fun rejectsVideosLargerThanTwentyFiveMegabytes() {
        assertThrows(IllegalArgumentException::class.java) {
            validateNexoReelMedia("video/mp4", 25L * 1024L * 1024L + 1L)
        }
    }
}
