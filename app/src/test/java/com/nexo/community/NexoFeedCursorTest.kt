package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoFeedCursorTest {
    @Test
    fun recommendedFeedCursorRequiresFullRankingTuple() {
        val valid = NexoFeedCursor(
            score = 321.75,
            favoritePriority = 0,
            feedbackPriority = 2,
            rankingAsOf = "2026-12-05T10:00:00Z",
            createdAt = "2026-12-05T10:00:00Z",
            postId = "post-1"
        )
        assertTrue(valid.isValidFor("all"))
        assertFalse(valid.copy(score = null).isValidFor("all"))
        assertFalse(valid.copy(favoritePriority = null).isValidFor("all"))
        assertFalse(valid.copy(feedbackPriority = 3).isValidFor("all"))
        assertFalse(valid.copy(rankingAsOf = null).isValidFor("all"))
        assertFalse(valid.copy(favoritePriority = 2).isValidFor("all"))
    }

    @Test
    fun chronologicalScopesRequireOnlyTimestampAndPostId() {
        val valid = NexoFeedCursor(
            createdAt = "2026-12-05T10:00:00Z",
            postId = "post-1"
        )
        listOf("latest", "friends", "following", "favorites").forEach { scope ->
            assertTrue(valid.isValidFor(scope))
            assertFalse(valid.copy(score = 4.5).isValidFor(scope))
            assertFalse(valid.copy(favoritePriority = 0).isValidFor(scope))
            assertFalse(valid.copy(feedbackPriority = 1).isValidFor(scope))
        }
    }

    @Test
    fun everyScopeRejectsMissingCursorIdentity() {
        val valid = NexoFeedCursor(
            score = 321.75,
            favoritePriority = 0,
            feedbackPriority = 1,
            createdAt = "2026-12-05T10:00:00Z",
            postId = "post-1"
        )
        assertFalse(valid.copy(createdAt = "").isValidFor("all"))
        assertFalse(valid.copy(postId = " ").isValidFor("all"))
        assertFalse(valid.copy(createdAt = "").isValidFor("latest"))
        assertFalse(valid.copy(postId = "").isValidFor("friends"))
    }

    @Test
    fun recommendedCursorRowPreservesTheRankingSnapshotForTheNextPage() {
        val row = NexoFeedCursorRow(
            postId = "post-1",
            authorId = "member-1",
            content = "Hello",
            visibility = "public",
            createdAt = "2026-12-05T10:00:00Z",
            pageHasMore = true,
            nextCursorScore = 321.75,
            nextCursorFavoritePriority = 0,
            nextCursorFeedbackPriority = 2,
            nextCursorRankedAt = "2026-12-05T10:05:00Z",
            nextCursorCreatedAt = "2026-12-05T09:55:00Z",
            nextCursorPostId = "post-2"
        )

        val cursor = row.toNextCursor("all")

        assertTrue(cursor != null)
        assertEquals("2026-12-05T10:05:00Z", cursor?.rankingAsOf)
        assertEquals(321.75, cursor?.score)
        assertEquals(0, cursor?.favoritePriority)
        assertEquals(2, cursor?.feedbackPriority)
        assertTrue(cursor!!.isValidFor("all"))
    }

    @Test
    fun chronologicalCursorRowOmitsRecommendationRankingFields() {
        val row = NexoFeedCursorRow(
            postId = "post-1",
            authorId = "member-1",
            content = "Hello",
            visibility = "friends",
            createdAt = "2026-12-05T10:00:00Z",
            nextCursorCreatedAt = "2026-12-05T09:55:00Z",
            nextCursorPostId = "post-2",
            nextCursorRankedAt = "2026-12-05T10:05:00Z",
            nextCursorScore = 321.75
        )

        val cursor = row.toNextCursor("latest")

        assertTrue(cursor != null)
        assertEquals(null, cursor?.rankingAsOf)
        assertEquals(null, cursor?.score)
        assertTrue(cursor!!.isValidFor("latest"))
    }

    @Test
    fun missingNextCursorIdentityReturnsNull() {
        val row = NexoFeedCursorRow(
            postId = "post-1",
            authorId = "member-1",
            content = "Hello",
            visibility = "public",
            createdAt = "2026-12-05T10:00:00Z",
            nextCursorCreatedAt = "2026-12-05T09:55:00Z"
        )

        assertEquals(null, row.toNextCursor("all"))
    }

    @Test
    fun cursorRowMapsPostFieldsWithoutLosingRecommendationMetadata() {
        val row = NexoFeedCursorRow(
            postId = "post-1",
            authorId = "member-1",
            authorName = "NEXO Member",
            username = "nexo_member",
            content = "Hello",
            visibility = "friends",
            createdAt = "2026-12-05T10:00:00Z",
            reactionCount = 8,
            commentCount = 3,
            recommendationReason = "From a friend",
            isSuggested = false,
            pageHasMore = true,
            nextCursorScore = 321.75,
            nextCursorFavoritePriority = 0,
            nextCursorFeedbackPriority = 1,
            nextCursorCreatedAt = "2026-12-05T10:00:00Z",
            nextCursorPostId = "post-1"
        )

        val post = row.toPost()
        assertEquals("post-1", post.postId)
        assertEquals("member-1", post.authorId)
        assertEquals(8L, post.reactionCount)
        assertEquals(3L, post.commentCount)
        assertEquals("From a friend", post.recommendationReason)
        assertFalse(post.isSuggested)
        assertTrue(row.pageHasMore)
        assertEquals(0, row.nextCursorFavoritePriority)
        assertEquals(1, row.nextCursorFeedbackPriority)
    }
}
