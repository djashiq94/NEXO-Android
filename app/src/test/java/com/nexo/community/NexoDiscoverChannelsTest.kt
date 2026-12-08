package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoDiscoverChannelsTest {

    private fun channel(id: String) = NexoBroadcastChannel(
        conversationId = id,
        title = "Channel $id",
        description = null,
        subscriberCount = 0L,
        isSubscribed = false,
        isPublisher = false
    )

    @Test
    fun firstPagePreservesOrderAndRemovesDuplicateConversationIds() {
        val incoming = listOf(channel("a"), channel("b"), channel("a"), channel("c"))

        assertEquals(
            listOf("a", "b", "c"),
            appendUniqueNexoBroadcastChannels(emptyList(), incoming).map { it.conversationId }
        )
    }

    @Test
    fun overlappingPageKeepsOnlyNewChannelsInServerOrder() {
        val existing = listOf(channel("a"), channel("b"))
        val incoming = listOf(channel("b"), channel("c"), channel("a"), channel("d"))

        assertEquals(
            listOf("c", "d"),
            appendUniqueNexoBroadcastChannels(existing, incoming).map { it.conversationId }
        )
    }

    @Test
    fun emptyPageAddsNoChannels() {
        assertEquals(
            emptyList<String>(),
            appendUniqueNexoBroadcastChannels(listOf(channel("a")), emptyList())
                .map { it.conversationId }
        )
    }
}
