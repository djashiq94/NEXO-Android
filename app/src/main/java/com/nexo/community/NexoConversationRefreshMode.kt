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
