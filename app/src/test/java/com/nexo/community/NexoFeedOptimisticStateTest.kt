package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoFeedOptimisticStateTest {

    @Test
    fun addingFirstReactionIncrementsCount() {
        val result = applyOptimisticFeedReaction(
            previous = NexoFeedReactionState(reaction = null, count = 4),
            requestedReaction = "like"
        )

        assertEquals(NexoFeedReactionState(reaction = "like", count = 5), result)
    }

    @Test
    fun changingReactionPreservesCount() {
        val result = applyOptimisticFeedReaction(
            previous = NexoFeedReactionState(reaction = "like", count = 8),
            requestedReaction = "love"
        )

        assertEquals(NexoFeedReactionState(reaction = "love", count = 8), result)
    }

    @Test
    fun selectingCurrentReactionRemovesItAndDecrementsCount() {
        val result = applyOptimisticFeedReaction(
            previous = NexoFeedReactionState(reaction = "care", count = 3),
            requestedReaction = "care"
        )

        assertEquals(NexoFeedReactionState(reaction = null, count = 2), result)
    }

    @Test
    fun failedReactionRollsBackOnlyWhenNoNewerStateExists() {
        val previous = NexoFeedReactionState(reaction = "like", count = 8)
        val optimistic = applyOptimisticFeedReaction(previous, "love")
        val staleCurrent = optimistic
        val newerServerState = NexoFeedReactionState(reaction = "wow", count = 10)

        assertEquals(
            previous,
            rollbackOptimisticFeedReaction(staleCurrent, optimistic, previous)
        )
        assertEquals(
            newerServerState,
            rollbackOptimisticFeedReaction(newerServerState, optimistic, previous)
        )
    }

    @Test
    fun optimisticCommentCountCanBeRolledBackWithoutOverwritingRefresh() {
        val previousCount = 2L
        val optimisticCount = optimisticFeedCommentCount(previousCount)

        assertEquals(3L, optimisticCount)
        assertEquals(
            2L,
            rollbackOptimisticFeedCommentCount(
                currentCount = optimisticCount,
                optimisticCount = optimisticCount,
                previousCount = previousCount
            )
        )
        assertEquals(
            5L,
            rollbackOptimisticFeedCommentCount(
                currentCount = 5L,
                optimisticCount = optimisticCount,
                previousCount = previousCount
            )
        )
    }

    @Test
    fun reactionCountNeverBecomesNegativeDuringOptimisticRemoval() {
        val result = applyOptimisticFeedReaction(
            previous = NexoFeedReactionState(reaction = "sad", count = 0),
            requestedReaction = "sad"
        )

        assertEquals(NexoFeedReactionState(reaction = null, count = 0), result)
    }
}
