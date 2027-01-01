package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NexoMemoriesTest {

    @Test
    fun formatMemoryHeadlineHandlesOnThisDayAndThrowbackLabels() {
        assertEquals("1 year ago today", formatNexoMemoryHeadline(yearsAgo = 1, memoryKind = "on_this_day"))
        assertEquals("4 years ago today", formatNexoMemoryHeadline(yearsAgo = 4, memoryKind = "on_this_day"))
        assertEquals("From 2 years ago", formatNexoMemoryHeadline(yearsAgo = 2, memoryKind = "throwback"))
        assertEquals("Throwback highlight", formatNexoMemoryHeadline(yearsAgo = 0, memoryKind = "throwback"))
    }

    @Test
    fun validateMemoryShareCaptionCapsAt5000Chars() {
        assertNull(validateNexoMemoryShareCaption(""))
        assertNull(validateNexoMemoryShareCaption("Still one of my favorite trips!"))
        assertNotNull(validateNexoMemoryShareCaption("m".repeat(5001)))
    }

    @Test
    fun partitionMemoriesSeparatesOnThisDayFromThrowbacks() {
        val m1 = NexoMemoryItem(
            postId = "p1",
            content = "Anniversary post",
            yearsAgo = 2,
            memoryKind = "on_this_day"
        )
        val m2 = NexoMemoryItem(
            postId = "p2",
            content = "Older throwback",
            yearsAgo = 0,
            memoryKind = "throwback"
        )
        val (onThisDay, throwbacks) = partitionNexoMemories(listOf(m1, m2))
        assertEquals(listOf("p1"), onThisDay.map { it.postId })
        assertEquals(listOf("p2"), throwbacks.map { it.postId })
    }
}
