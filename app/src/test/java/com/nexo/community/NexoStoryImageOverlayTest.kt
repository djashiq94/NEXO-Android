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
    fun overlayTextIsBoundedTo160Characters() {
        assertEquals(160, buildNexoStoryOverlayContent("x".repeat(200), null)?.length)
    }
}
