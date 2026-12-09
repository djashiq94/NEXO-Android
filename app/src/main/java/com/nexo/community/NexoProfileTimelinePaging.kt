package com.nexo.community

/**
 * Appends profile-timeline rows without allowing an overlapping server page
 * to create duplicate post cards. The first occurrence keeps its server order.
 */
internal fun appendUniqueNexoProfilePosts(
    existing: List<NexoPost>,
    incoming: List<NexoPost>
): List<NexoPost> = appendUniqueNexoItemsByKey(existing, incoming) { it.postId }

/** Appends a page while retaining first-seen order and removing duplicate keys. */
internal fun <T, K> appendUniqueNexoItemsByKey(
    existing: List<T>,
    incoming: List<T>,
    keyOf: (T) -> K
): List<T> {
    if (incoming.isEmpty()) return existing

    val seenKeys = existing.mapTo(mutableSetOf(), keyOf)
    return buildList(existing.size + incoming.size) {
        addAll(existing)
        incoming.forEach { item ->
            if (seenKeys.add(keyOf(item))) add(item)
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
): Int = advanceNexoPageOffset(currentOffset, serverRowsReceived)

internal fun advanceNexoPageOffset(
    currentOffset: Int,
    serverRowsReceived: Int
): Int {
    val safeOffset = currentOffset.coerceAtLeast(0)
    val safeRowCount = serverRowsReceived.coerceAtLeast(0)
    return (safeOffset.toLong() + safeRowCount.toLong())
        .coerceAtMost(Int.MAX_VALUE.toLong())
        .toInt()
}
