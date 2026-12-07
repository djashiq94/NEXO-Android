package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
    fun posterThumbnailLoadsOnlyWhenTileIntersectsViewport() {
        assertTrue(
            isNexoVideoPosterVisibleInViewport(
                left = 10f, top = 20f, right = 110f, bottom = 120f,
                viewportWidth = 400f, viewportHeight = 800f
            )
        )
        assertTrue(
            isNexoVideoPosterVisibleInViewport(
                left = -40f, top = 760f, right = 40f, bottom = 840f,
                viewportWidth = 400f, viewportHeight = 800f
            )
        )
        assertFalse(
            isNexoVideoPosterVisibleInViewport(
                left = 10f, top = 810f, right = 110f, bottom = 900f,
                viewportWidth = 400f, viewportHeight = 800f
            )
        )
        assertFalse(
            isNexoVideoPosterVisibleInViewport(
                left = 10f, top = 20f, right = 110f, bottom = 120f,
                viewportWidth = 0f, viewportHeight = 800f
            )
        )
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

    @Test
    fun videoFailureDiagnosticsDoNotIncludePrivateMediaUrls() {
        val detail = buildNexoVideoDiagnosticDetail(
            phase = "frame_extract",
            source = "https://storage.example/private/video.mp4?token=private-value",
            errorType = "java.io.IOException"
        )

        assertEquals(
            "phase=frame_extract; source_scheme=https; error_type=IOException",
            detail
        )
        assertFalse(detail.contains("storage.example"))
        assertFalse(detail.contains("private-value"))
    }

    @Test
    fun videoFailureDiagnosticNormalizesDynamicMetadata() {
        val detail = buildNexoVideoDiagnosticDetail(
            phase = "frame extract/secret",
            source = "not-a-media-uri?token=secret",
            errorType = "java.lang.IllegalStateException"
        )

        assertEquals(
            "phase=unknown; source_scheme=unknown; error_type=IllegalStateException",
            detail
        )
        assertFalse(detail.contains("secret"))
    }

    @Test
    fun unrecognizedVideoDiagnosticExceptionTypeIsNotCopiedIntoDetail() {
        val detail = buildNexoVideoDiagnosticDetail(
            phase = "frame_extract",
            source = "content://media/private/video",
            errorType = "com.example.SecretException"
        )

        assertEquals(
            "phase=frame_extract; source_scheme=content; error_type=OtherException",
            detail
        )
        assertFalse(detail.contains("Secret"))
    }
    @Test
    fun preservesAllowlistedPlayerLifecycleDiagnosticPhases() {
        assertEquals(
            "phase=player_create; source_scheme=https; error_type=IllegalStateException",
            buildNexoVideoDiagnosticDetail(
                phase = "player_create",
                source = "https://media.example/video.mp4?token=private",
                errorType = "java.lang.IllegalStateException"
            )
        )
        assertEquals(
            "phase=player_prepare; source_scheme=content; error_type=IOException",
            buildNexoVideoDiagnosticDetail(
                phase = "player_prepare",
                source = "content://media/private/video",
                errorType = "java.io.IOException"
            )
        )
        assertEquals(
            "phase=player_release; source_scheme=unknown; error_type=OtherException",
            buildNexoVideoDiagnosticDetail(
                phase = "player_release",
                source = "private-media-reference",
                errorType = "com.example.PrivateFailure"
            )
        )
    }

    @Test
    fun allowsBoundedFullResolutionPosterFallback() {
        assertTrue(shouldAttemptNexoVideoThumbnailFallback(1920, 1080))
        assertTrue(shouldAttemptNexoVideoThumbnailFallback(1080, 1920))
        assertTrue(shouldAttemptNexoVideoThumbnailFallback(640, 360))
    }

    @Test
    fun rejectsLargeOrUnknownPosterFallbackDimensions() {
        assertFalse(shouldAttemptNexoVideoThumbnailFallback(3840, 2160))
        assertFalse(shouldAttemptNexoVideoThumbnailFallback(7680, 4320))
        assertFalse(shouldAttemptNexoVideoThumbnailFallback(null, 1080))
        assertFalse(shouldAttemptNexoVideoThumbnailFallback(1920, null))
        assertFalse(shouldAttemptNexoVideoThumbnailFallback(0, 1080))
        assertFalse(shouldAttemptNexoVideoThumbnailFallback(1920, 1080, maxSourceEdge = 0))
    }

}
