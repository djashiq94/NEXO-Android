package com.nexo.community

/**
 * Minimal feed reaction state used for optimistic UI updates. Keeping this
 * transformation pure makes count/reaction rollback behavior deterministic.
 */
internal data class NexoFeedReactionState(
    val reaction: String?,
    val count: Long
)

internal fun applyOptimisticFeedReaction(
    previous: NexoFeedReactionState,
    requestedReaction: String
): NexoFeedReactionState {
    val nextReaction = if (previous.reaction == requestedReaction) null else requestedReaction
    val countDelta = when {
        previous.reaction == null && nextReaction != null -> 1L
        previous.reaction != null && nextReaction == null -> -1L
        else -> 0L
    }
    return NexoFeedReactionState(
        reaction = nextReaction,
        count = (previous.count + countDelta).coerceAtLeast(0L)
    )
}

/**
 * Roll back only if the state still equals this operation's optimistic value.
 * A later refresh/authoritative update must never be overwritten by an older
 * failed request.
 */
internal fun rollbackOptimisticFeedReaction(
    current: NexoFeedReactionState,
    optimistic: NexoFeedReactionState,
    previous: NexoFeedReactionState
): NexoFeedReactionState = if (current == optimistic) previous else current

internal fun optimisticFeedCommentCount(previousCount: Long): Long =
    (previousCount + 1L).coerceAtLeast(0L)

internal fun rollbackOptimisticFeedCommentCount(
    currentCount: Long,
    optimisticCount: Long,
    previousCount: Long
): Long = if (currentCount == optimisticCount) previousCount else currentCount
