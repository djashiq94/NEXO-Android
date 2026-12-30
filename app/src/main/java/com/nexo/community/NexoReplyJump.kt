package com.nexo.community

internal const val NEXO_REPLY_JUMP_MAX_PAGES = 50

/**
 * Resolve a message's LazyColumn index, accounting for the optional profile intro row.
 * A null result means the referenced message is not in the currently loaded history.
 */
internal fun nexoReplyTargetListIndex(
    messages: List<NexoMessageRow>,
    targetMessageId: String,
    hasProfileIntro: Boolean
): Int? {
    val messageIndex = messages.indexOfFirst { it.id == targetMessageId }
    if (messageIndex < 0) return null
    return messageIndex + if (hasProfileIntro) 1 else 0
}
