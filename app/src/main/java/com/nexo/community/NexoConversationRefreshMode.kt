package com.nexo.community

/**
 * Controls which conversation-level collections a message refresh also reloads.
 * Routine message refreshes leave relatively static settings and collections alone.
 */
internal enum class NexoConversationRefreshMode(
    val includeConversationSettings: Boolean,
    val includeStarredAndPinned: Boolean
) {
    MESSAGES_ONLY(
        includeConversationSettings = false,
        includeStarredAndPinned = false
    ),
    FULL(
        includeConversationSettings = true,
        includeStarredAndPinned = true
    )
}

/**
 * Starred/pinned IDs are only used to decorate actions on loaded message rows.
 * Avoid those collection requests when the current page has no messages.
 */
internal fun shouldLoadNexoConversationCollections(
    refreshMode: NexoConversationRefreshMode,
    loadedMessageCount: Int
): Boolean = refreshMode.includeStarredAndPinned && loadedMessageCount > 0
