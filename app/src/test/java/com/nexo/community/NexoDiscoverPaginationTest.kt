package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoDiscoverPaginationTest {

    private fun member(userId: String) = NexoDiscoverMember(
        userId = userId,
        memberId = userId.hashCode().toLong(),
        firstName = userId
    )

    @Test
    fun firstPagePreservesServerOrderAndRemovesDuplicatesWithinPage() {
        val incoming = listOf(member("a"), member("b"), member("a"), member("c"))

        assertEquals(
            listOf("a", "b", "c"),
            appendUniqueNexoDiscoverMembers(emptyList(), incoming).map { it.userId }
        )
    }

    @Test
    fun overlappingPageSkipsExistingMembersAndKeepsNewServerOrder() {
        val existing = listOf(member("a"), member("b"), member("c"))
        val incoming = listOf(member("b"), member("d"), member("a"), member("e"))

        assertEquals(
            listOf("d", "e"),
            appendUniqueNexoDiscoverMembers(existing, incoming).map { it.userId }
        )
    }

    @Test
    fun emptyPageDoesNotChangeExistingRows() {
        val existing = listOf(member("a"), member("b"))

        assertEquals(
            emptyList<String>(),
            appendUniqueNexoDiscoverMembers(existing, emptyList()).map { it.userId }
        )
    }
}
