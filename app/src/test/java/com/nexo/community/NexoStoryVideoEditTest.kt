package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoStoryVideoEditTest {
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
}
