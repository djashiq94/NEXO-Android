package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NexoLiveVideoTest {

    @Test
    fun liveFilterKeysMatchBackendContract() {
        assertEquals(
            listOf("live", "recent", "mine"),
            NexoLiveStreamsFilter.entries.map { it.filterKey }
        )
    }

    @Test
    fun validateLiveBroadcastDraftChecksTitleAndDescriptionBounds() {
        assertNotNull(validateNexoLiveBroadcastDraft(title = "A", description = ""))
        assertNotNull(validateNexoLiveBroadcastDraft(title = "x".repeat(121), description = ""))
        assertNotNull(validateNexoLiveBroadcastDraft(title = "Live Q&A", description = "d".repeat(501)))
        assertNull(validateNexoLiveBroadcastDraft(title = "Live Q&A with NEXO", description = "Ask anything!"))
    }

    @Test
    fun validateLiveCommentBodyEnforces1To500Chars() {
        assertNotNull(validateNexoLiveCommentBody("   "))
        assertNull(validateNexoLiveCommentBody("Awesome broadcast!"))
        assertNotNull(validateNexoLiveCommentBody("c".repeat(501)))
    }

    @Test
    fun applyLiveReactionCountUpdatesMatchingStreamOnly() {
        val s1 = NexoLiveStreamItem(
            streamId = "s-1",
            hostUserId = "u-1",
            hostName = "Host A",
            title = "Evening jam",
            reactionCount = 4
        )
        val s2 = s1.copy(streamId = "s-2", title = "Gaming", reactionCount = 9)
        val updated = applyNexoLiveReactionCount(listOf(s1, s2), "s-1", 5L)
        assertEquals(5L, updated[0].reactionCount)
        assertEquals(9L, updated[1].reactionCount)
    }
}
