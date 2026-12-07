package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoStoryVideoEditTest {
    @Test
    fun warmVideoEffectUsesWarmRgbScales() {
        assertEquals(
            NexoVideoRgbScales(red = 1.12f, green = 1.02f, blue = 0.88f),
            buildNexoVideoRgbScales("warm")
        )
    }

    @Test
    fun coolVideoEffectUsesCoolRgbScales() {
        assertEquals(
            NexoVideoRgbScales(red = 0.88f, green = 1.02f, blue = 1.12f),
            buildNexoVideoRgbScales("cool")
        )
    }

    @Test
    fun warmEffectCanBeSelectedWithoutTrimOrCrop() {
        val edits = buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            filter = "warm"
        )
        assertEquals("warm", edits?.filter)
        assertEquals(true, isNexoSupportedVideoFilter("warm"))
    }

    @Test
    fun fullDurationSelectionDoesNotCreateAnEdit() {
        assertNull(buildNexoStoryVideoEdits(12_000L, 0L, 12_000L))
    }

    @Test
    fun partialSelectionPreservesExactTrimBounds() {
        assertEquals(
            NexoStoryVideoEdits(durationMs = 12_000L, startMs = 2_000L, endMs = 9_500L),
            buildNexoStoryVideoEdits(12_000L, 2_000L, 9_500L)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSegmentsShorterThanOneSecond() {
        buildNexoStoryVideoEdits(12_000L, 2_000L, 2_999L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTrimEndBeyondSourceDuration() {
        buildNexoStoryVideoEdits(12_000L, 1_000L, 12_001L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeTrimStart() {
        buildNexoStoryVideoEdits(12_000L, -1L, 5_000L)
    }

    @Test
    fun squareCropForWideVideoUsesCenteredHorizontalBounds() {
        assertEquals(
            NexoStoryVideoCrop(-0.5625f, 0.5625f, -1f, 1f),
            buildNexoStoryVideoCrop(1920, 1080, 0, "square")
        )
    }

    @Test
    fun portraitCropForWideVideoUsesCenteredHorizontalBounds() {
        val crop = buildNexoStoryVideoCrop(1920, 1080, 0, "portrait")!!
        assertEquals(-0.31640625f, crop.left, 0.00001f)
        assertEquals(0.31640625f, crop.right, 0.00001f)
        assertEquals(-1f, crop.bottom, 0.00001f)
        assertEquals(1f, crop.top, 0.00001f)
    }

    @Test
    fun landscapeCropForTallVideoUsesCenteredVerticalBounds() {
        val crop = buildNexoStoryVideoCrop(1080, 1920, 0, "landscape")!!
        assertEquals(-1f, crop.left, 0.00001f)
        assertEquals(1f, crop.right, 0.00001f)
        assertEquals(-0.31640625f, crop.bottom, 0.00001f)
        assertEquals(0.31640625f, crop.top, 0.00001f)
    }

    @Test
    fun rotationSwapsDisplayDimensionsForCropMath() {
        val crop = buildNexoStoryVideoCrop(1920, 1080, 90, "portrait")!!
        assertEquals(-1f, crop.left, 0.00001f)
        assertEquals(1f, crop.right, 0.00001f)
        assertEquals(-1f, crop.bottom, 0.00001f)
        assertEquals(1f, crop.top, 0.00001f)
    }

    @Test
    fun originalCropModeDoesNotCreateCrop() {
        assertEquals(null, buildNexoStoryVideoCrop(1920, 1080, 0, "original"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownCropMode() {
        buildNexoStoryVideoCrop(1920, 1080, 0, "panorama")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidSourceDimensions() {
        buildNexoStoryVideoCrop(0, 1080, 0, "square")
    }

    @Test
    fun filterOnlySelectionCreatesVideoEditWithoutTrimOrCrop() {
        val edits = buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            filter = "monochrome"
        )
        assertEquals("monochrome", edits?.filter)
        assertEquals("original", edits?.cropMode)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedVideoFilter() {
        buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            filter = "unknown"
        )
    }

    @Test
    fun brightnessOnlySelectionCreatesVideoEdit() {
        val edits = buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            brightness = 0.25f
        )
        assertEquals(0.25f, edits?.brightness)
    }

    @Test
    fun contrastOnlySelectionCreatesVideoEdit() {
        val edits = buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            contrast = -0.25f
        )
        assertEquals(-0.25f, edits?.contrast)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBrightnessOutsideMedia3Range() {
        buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            brightness = 1.1f
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiniteContrast() {
        buildNexoStoryVideoEdits(
            durationMs = 12_000L,
            startMs = 0L,
            endMs = 12_000L,
            sourceWidth = 1920,
            sourceHeight = 1080,
            contrast = Float.NaN
        )
    }
}
