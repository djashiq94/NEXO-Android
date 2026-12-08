package com.nexo.community

/**
 * Filters only the conversation summaries already loaded by the authenticated
 * inbox query. Pagination and server-side membership/privacy filtering remain
 * owned by MessagingRepository.
 */
internal fun filterNexoConversations(
    conversations: List<NexoConversationSummary>,
    query: String
): List<NexoConversationSummary> {
    val normalizedQuery = query.trim()
    if (normalizedQuery.isBlank()) return conversations

    return conversations.filter { conversation ->
        listOf(
            conversation.otherUserName,
            conversation.lastMessage.orEmpty(),
            conversation.conversationType
        ).any { value ->
            value.contains(normalizedQuery, ignoreCase = true)
        }
    }
}
