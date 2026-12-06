package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoStoryImageOverlayTest {
    @Test
    fun combinesOnlyAllowedStickerAndTrimmedText() {
        assertEquals("🎉 A good day", buildNexoStoryOverlayContent("  A good day  ", "🎉"))
    }

    @Test
    fun supportsStickerOnlyAndTextOnlyOverlays() {
        assertEquals("✨", buildNexoStoryOverlayContent("", "✨"))
        assertEquals("A good day", buildNexoStoryOverlayContent(" A good day ", null))
    }

    @Test
    fun ignoresUnsupportedStickerAndEmptyContent() {
        assertEquals("A good day", buildNexoStoryOverlayContent("A good day", "💥"))
        assertNull(buildNexoStoryOverlayContent("  ", null))
    }

    @Test
    fun photoEditsOmitNoOpSettingsAndRetainValidChanges() {
        assertEquals(null, buildNexoStoryPhotoEdits("", null, 0, "original"))
        assertEquals(
            NexoStoryPhotoEdits("🎉 A good day", 90, "square"),
            buildNexoStoryPhotoEdits("A good day", "🎉", 90, "square")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun photoEditBuilderRejectsInvalidRotation() {
        buildNexoStoryPhotoEdits("Hi", null, 45, "original")
    }

    @Test
    fun photoFilterOnlySelectionCreatesAnEdit() {
        assertEquals(
            NexoStoryPhotoEdits(null, 0, "original", "monochrome"),
            buildNexoStoryPhotoEdits("", null, 0, "original", "monochrome")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedPhotoFilter() {
        buildNexoStoryPhotoEdits("", null, 0, "original", "sepia")
    }

    @Test
    fun cropPresetsExposeOnlySupportedAspectRatios() {
        assertEquals(null, nexoStoryCropAspectRatio("original"))
        assertEquals(1f, nexoStoryCropAspectRatio("square")!!, 0.0001f)
        assertEquals(9f / 16f, nexoStoryCropAspectRatio("portrait")!!, 0.0001f)
        assertEquals(16f / 9f, nexoStoryCropAspectRatio("landscape")!!, 0.0001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unsupportedCropPresetIsRejected() {
        nexoStoryCropAspectRatio("freeform")
    }

    @Test
    fun overlayTextIsBoundedTo160Characters() {
        assertEquals(160, buildNexoStoryOverlayContent("x".repeat(200), null)?.length)
    }
}
