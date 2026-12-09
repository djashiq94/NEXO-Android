package com.nexo.community

/**
 * Appends profile-timeline rows without allowing an overlapping server page
 * to create duplicate post cards. The first occurrence keeps its server order.
 */
internal fun appendUniqueNexoProfilePosts(
    existing: List<NexoPost>,
    incoming: List<NexoPost>
): List<NexoPost> {
    if (incoming.isEmpty()) return existing

    val seenPostIds = existing.mapTo(mutableSetOf()) { it.postId }
    return buildList(existing.size + incoming.size) {
        addAll(existing)
        incoming.forEach { post ->
            if (seenPostIds.add(post.postId)) add(post)
        }
    }
}

/**
 * Advances an offset by the number of rows returned by the server, not the
 * number of unique cards left after client-side de-duplication.
 */
internal fun advanceNexoProfileTimelineOffset(
    currentOffset: Int,
    serverRowsReceived: Int
): Int {
    val safeOffset = currentOffset.coerceAtLeast(0)
    val safeRowCount = serverRowsReceived.coerceAtLeast(0)
    return (safeOffset.toLong() + safeRowCount.toLong())
        .coerceAtMost(Int.MAX_VALUE.toLong())
        .toInt()
}
