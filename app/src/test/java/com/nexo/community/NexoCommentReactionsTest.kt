package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCommentReactionsTest {
    @Test
    fun optionIdsMatchTheServerAllowlist() {
        assertEquals(
            setOf("like", "love", "care", "haha", "wow", "sad", "angry"),
            NexoCommentReactions.ids
        )
    }

    @Test
    fun reactionOptionsAreUniqueAndFullyLabelled() {
        val options = NexoCommentReactions.options
        assertEquals(options.size, options.map { it.id }.toSet().size)
        assertTrue(options.all { it.label.isNotBlank() && it.emoji.isNotBlank() })
    }

    @Test
    fun selectedReactionResolvesWithoutGuessingUnknownValues() {
        assertEquals("Love", NexoCommentReactions.find("love")?.label)
        assertNotNull(NexoCommentReactions.find("like"))
        assertNull(NexoCommentReactions.find("unknown"))
        assertNull(NexoCommentReactions.find(null))
    }
}
