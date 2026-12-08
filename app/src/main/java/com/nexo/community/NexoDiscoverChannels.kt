package com.nexo.community

/**
 * Removes duplicate channel conversation IDs while preserving the first server
 * occurrence and its ordering across adjacent discovery pages.
 */
internal fun appendUniqueNexoBroadcastChannels(
    existing: List<NexoBroadcastChannel>,
    incoming: List<NexoBroadcastChannel>
): List<NexoBroadcastChannel> {
    val knownConversationIds = existing.mapTo(mutableSetOf()) { it.conversationId }
    return incoming.filter { knownConversationIds.add(it.conversationId) }
}
