package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoConversationSearchTest {

    private fun conversation(
        id: String,
        name: String,
        lastMessage: String?,
        type: String = "direct"
    ) = NexoConversationSummary(
        conversationId = id,
        conversationType = type,
        otherUserName = name,
        lastMessage = lastMessage
    )

    @Test
    fun blankQueryPreservesAllLoadedConversationsAndTheirOrder() {
        val rows = listOf(
            conversation("a", "Amina", "See you soon"),
            conversation("b", "Rafi", "Thanks")
        )

        assertEquals(rows, filterNexoConversations(rows, "  "))
    }

    @Test
    fun searchMatchesParticipantNameAndRecentMessageCaseInsensitively() {
        val rows = listOf(
            conversation("a", "Amina Rahman", "Meeting at 5"),
            conversation("b", "Rafi Hasan", "Please send the document")
        )

        assertEquals(listOf("a"), filterNexoConversations(rows, "AMINA").map { it.conversationId })
        assertEquals(listOf("b"), filterNexoConversations(rows, "DOCUMENT").map { it.conversationId })
    }

    @Test
    fun searchCanMatchConversationTypeAndNoMatchIsEmpty() {
        val rows = listOf(
            conversation("direct", "Amina", "Hello", "direct"),
            conversation("group", "Weekend team", "Agenda", "group"),
            conversation("channel", "Announcements", "New post", "channel")
        )

        assertEquals(listOf("group"), filterNexoConversations(rows, "GROUP").map { it.conversationId })
        assertEquals(emptyList<String>(), filterNexoConversations(rows, "not found").map { it.conversationId })
    }
}
