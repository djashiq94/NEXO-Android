package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoMessagePaginationTest {
    @Test
    fun olderPageFiltersExistingAndRepeatedIdsWithoutChangingOrder() {
        val current = listOf(
            message("m3"),
            message("m4")
        )
        val page = listOf(
            message("m1"),
            message("m2"),
            message("m3"),
            message("m2")
        )

        val merged = uniqueNexoOlderMessages(current, page)

        assertEquals(listOf("m1", "m2"), merged.map { it.id })
    }

    private fun message(id: String) = NexoMessageRow(
        id = id,
        conversationId = "conversation-a",
        messageType = "text"
    )
}
