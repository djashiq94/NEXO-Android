package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoReplyJumpTest {
    private val messages = listOf(
        NexoMessageRow(id = "first", conversationId = "conversation", messageType = "text"),
        NexoMessageRow(id = "second", conversationId = "conversation", messageType = "text"),
        NexoMessageRow(id = "third", conversationId = "conversation", messageType = "text")
    )

    @Test
    fun resolvesTargetIndexWithoutProfileIntro() {
        assertEquals(1, nexoReplyTargetListIndex(messages, "second", hasProfileIntro = false))
    }

    @Test
    fun offsetsTargetIndexWhenProfileIntroIsPresent() {
        assertEquals(2, nexoReplyTargetListIndex(messages, "second", hasProfileIntro = true))
    }

    @Test
    fun returnsNullWhenTargetIsNotLoaded() {
        assertNull(nexoReplyTargetListIndex(messages, "older-message", hasProfileIntro = false))
    }

    @Test
    fun boundsHistorySearchToFiftyPages() {
        assertEquals(50, NEXO_REPLY_JUMP_MAX_PAGES)
    }
}
