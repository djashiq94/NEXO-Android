package com.nexo.community

internal sealed interface NexoPushDestination {
    data class Conversation(val conversationId: String) : NexoPushDestination
    data class Profile(val userId: String) : NexoPushDestination
    data class Post(val postId: String) : NexoPushDestination
    data object GroupInvitations : NexoPushDestination
    data object Notifications : NexoPushDestination
    data object CallHistory : NexoPushDestination
    data object None : NexoPushDestination
}

/**
 * Resolves only targets already present in the push worker's strict data allowlist.
 * Unknown targets fall back to the in-app notification center rather than guessing.
 */
internal fun resolveNexoPushDestination(
    eventType: String?,
    conversationId: String?,
    targetType: String?,
    targetId: String?,
    notificationId: String?
): NexoPushDestination {
    val event = eventType?.trim()?.lowercase()
    val type = targetType?.trim()?.lowercase()
    val id = targetId?.trim()?.takeIf { it.isNotEmpty() }
    val conversation = conversationId?.trim()?.takeIf { it.isNotEmpty() }

    if (event == "missed_call") return NexoPushDestination.CallHistory

    if (
        event == "group_invitation" &&
        type in setOf("group", "conversation")
    ) {
        return NexoPushDestination.GroupInvitations
    }

    if (id != null) {
        when (type) {
            "profile" -> return NexoPushDestination.Profile(id)
            "post" -> return NexoPushDestination.Post(id)
            "conversation", "group" -> return NexoPushDestination.Conversation(id)
        }
    }

    if (conversation != null) {
        return NexoPushDestination.Conversation(conversation)
    }

    if (
        event in setOf(
            "friend_request",
            "friend_request_accepted",
            "group_invitation",
            "post_comment",
            "post_reaction",
            "new_follower",
            "system_announcement"
        ) ||
        (!notificationId.isNullOrBlank() && event != "incoming_call")
    ) {
        return NexoPushDestination.Notifications
    }

    return NexoPushDestination.None
}
