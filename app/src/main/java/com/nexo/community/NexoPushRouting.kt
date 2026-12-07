package com.nexo.community

internal fun nexoPushNotificationTag(
    notificationId: String?,
    eventType: String?,
    targetType: String?,
    targetId: String?
): String? {
    val event = eventType?.trim()?.lowercase()
    val type = targetType?.trim()?.lowercase()
    val target = targetId?.trim()?.takeIf { it.isNotEmpty() }

    // These match the exact unread grouping keys in the database triggers:
    // post_reaction:<post_id> and post_comment:<post_id>.
    if (
        (event == "post_reaction" || event == "post_comment") &&
        type == "post" &&
        target != null
    ) {
        return "nexo:group:$event:$target"
    }

    return notificationId
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.let { "nexo:push:$it" }
}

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
        (type == "group" || type == "conversation")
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

    val isKnownNotificationEvent =
        event == "friend_request" ||
            event == "friend_request_accepted" ||
            event == "group_invitation" ||
            event == "post_comment" ||
            event == "post_reaction" ||
            event == "new_follower" ||
            event == "system_announcement"

    if (
        isKnownNotificationEvent ||
        (!notificationId.isNullOrBlank() && event != "incoming_call")
    ) {
        return NexoPushDestination.Notifications
    }

    return NexoPushDestination.None
}
