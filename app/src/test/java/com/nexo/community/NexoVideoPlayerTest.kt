package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class NexoVideoPlayerTest {
    @Test
    fun formatsZeroAndNegativePositionsAsZeroTime() {
        assertEquals("0:00", formatNexoVideoTime(0L))
        assertEquals("0:00", formatNexoVideoTime(-2_000L))
    }

    @Test
    fun formatsSecondsAndMinutesCorrectly() {
        assertEquals("0:09", formatNexoVideoTime(9_000L))
        assertEquals("1:00", formatNexoVideoTime(60_000L))
        assertEquals("2:05", formatNexoVideoTime(125_000L))
    }

    @Test
    fun keepsMinutesUnboundedForLongVideos() {
        assertEquals("61:01", formatNexoVideoTime(3_661_000L))
    }

    @Test
    fun scalesLandscapeThumbnailWithoutChangingAspectRatio() {
        assertEquals(
            NexoVideoThumbnailSize(width = 720, height = 405),
            calculateNexoVideoThumbnailSize(width = 1920, height = 1080)
        )
    }

    @Test
    fun scalesPortraitThumbnailWithoutChangingAspectRatio() {
        assertEquals(
            NexoVideoThumbnailSize(width = 405, height = 720),
            calculateNexoVideoThumbnailSize(width = 1080, height = 1920)
        )
    }

    @Test
    fun leavesSmallThumbnailAtItsOriginalSize() {
        assertEquals(
            NexoVideoThumbnailSize(width = 640, height = 360),
            calculateNexoVideoThumbnailSize(width = 640, height = 360)
        )
    }

    @Test
    fun rejectsInvalidThumbnailDimensionsAndLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            calculateNexoVideoThumbnailSize(width = 0, height = 360)
        }
        assertThrows(IllegalArgumentException::class.java) {
            calculateNexoVideoThumbnailSize(width = 640, height = 360, maxEdge = 0)
        }
    }
}
