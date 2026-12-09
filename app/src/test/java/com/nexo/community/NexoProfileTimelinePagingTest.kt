package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoProfileTimelinePagingTest {

    @Test
    fun overlappingPagesKeepFirstSeenOrderAndUniquePostIds() {
        val firstPage = listOf(
            profilePost("post-a"),
            profilePost("post-b")
        )
        val overlappingPage = listOf(
            profilePost("post-b"),
            profilePost("post-c"),
            profilePost("post-c")
        )

        val combined = appendUniqueNexoProfilePosts(firstPage, overlappingPage)

        assertEquals(listOf("post-a", "post-b", "post-c"), combined.map { it.postId })
    }

    @Test
    fun nextOffsetAdvancesByServerRowsInsteadOfUniqueDisplayedRows() {
        // The next page overlaps 10 of the 20 displayed rows but still
        // represents 20 consumed rows in the server's offset pagination.
        assertEquals(40, advanceNexoProfileTimelineOffset(20, 20))
    }

    @Test
    fun emptyPagePreservesExistingItemsAndDoesNotAdvanceOffset() {
        val existing = listOf(profilePost("post-a"))

        assertEquals(existing, appendUniqueNexoProfilePosts(existing, emptyList()))
        assertEquals(20, advanceNexoProfileTimelineOffset(20, 0))
    }

    @Test
    fun pageOffsetNeverOverflowsIntegerRange() {
        assertEquals(
            Int.MAX_VALUE,
            advanceNexoProfileTimelineOffset(Int.MAX_VALUE - 1, 20)
        )
    }

    private fun profilePost(postId: String) = NexoPost(
        postId = postId,
        authorId = "member-id",
        authorName = "Timeline member",
        content = postId,
        visibility = "public",
        createdAt = "2026-12-01T10:00:00Z"
    )
}
