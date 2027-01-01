package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoFeedFacebookComponentsTest {

    @Test
    fun reactionCatalogContainsAllSevenFacebookReactions() {
        val keys = NexoReactionKind.entries.map { it.key }
        assertEquals(
            listOf("like", "love", "care", "haha", "wow", "sad", "angry"),
            keys
        )
        assertEquals(NexoReactionKind.LOVE, NexoReactionKind.fromKey("LOVE"))
        assertNull(NexoReactionKind.fromKey("unknown"))
        assertNull(NexoReactionKind.fromKey(null))
    }

    @Test
    fun photoCollageLayoutComputesFacebookGridAndOverflowBadge() {
        assertEquals(NexoCollageMode.NONE, NexoPhotoCollageLayout.compute(0).mode)
        assertEquals(NexoCollageMode.SINGLE, NexoPhotoCollageLayout.compute(1).mode)
        assertEquals(NexoCollageMode.TWO_SIDE_BY_SIDE, NexoPhotoCollageLayout.compute(2).mode)
        assertEquals(NexoCollageMode.THREE_HERO_STACK, NexoPhotoCollageLayout.compute(3).mode)

        val four = NexoPhotoCollageLayout.compute(4)
        assertEquals(NexoCollageMode.FOUR_GRID, four.mode)
        assertEquals(4, four.visibleCount)
        assertEquals(0, four.overflowCount)

        val seven = NexoPhotoCollageLayout.compute(7)
        assertEquals(NexoCollageMode.FOUR_GRID, seven.mode)
        assertEquals(4, seven.visibleCount)
        assertEquals(3, seven.overflowCount)
    }

    @Test
    fun feelingAndLocationMetadataFormatsLikeFacebookPostHeader() {
        assertNull(formatNexoPostMetaLine(null, null))
        assertNull(formatNexoPostMetaLine("   ", "  "))
        assertEquals("is feeling 😊 Happy", formatNexoPostMetaLine("😊 Happy", null))
        assertEquals("is at Dhaka", formatNexoPostMetaLine(null, "Dhaka"))
        assertEquals(
            "is feeling 😊 Happy — at Dhaka",
            formatNexoPostMetaLine("😊 Happy", "Dhaka")
        )
    }

    @Test
    fun feelingAndLocationSanitizerClampsExcessiveInputSafely() {
        assertEquals(80, sanitizeNexoFeeling("a".repeat(120))?.length)
        assertEquals(120, sanitizeNexoLocation("b".repeat(200))?.length)
        assertNull(sanitizeNexoFeeling("   "))
        assertNull(sanitizeNexoLocation(""))
    }
}
