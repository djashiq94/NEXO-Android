package com.nexo.community

/**
 * Returns only messages that are not already present, preserving the order
 * supplied by the cursor-paged repository response.
 */
internal fun uniqueNexoOlderMessages(
    currentMessages: List<NexoMessageRow>,
    olderPage: List<NexoMessageRow>
): List<NexoMessageRow> {
    val knownIds = currentMessages.mapTo(mutableSetOf()) { it.id }
    return olderPage.filter { knownIds.add(it.id) }
}
