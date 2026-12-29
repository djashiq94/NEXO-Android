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

    // Incoming calls should reopen the originating conversation so ChatScreen
    // can reconcile the invitation and present Accept/Decline even when the app
    // was backgrounded when the push arrived.
    if (event == "incoming_call" && conversation != null) {
        return NexoPushDestination.Conversation(conversation)
    }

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
            event == "mention" ||
            event == "story_view" ||
            event == "friend_birthday" ||
            event == "missed_call" ||
            event == "system_announcement"

    if (
        isKnownNotificationEvent ||
        (!notificationId.isNullOrBlank() && event != "incoming_call")
    ) {
        return NexoPushDestination.Notifications
    }

    return NexoPushDestination.None
}

internal data class NexoPushDisplayText(
    val title: String,
    val body: String
)

/**
 * Client-side defense-in-depth: message previews stay generic even if a
 * legacy/misconfigured sender supplies message text in FCM title/body fields.
 */
internal fun resolveNexoPushDisplayText(
    notificationType: String?,
    title: String?,
    body: String?
): NexoPushDisplayText {
    val type = notificationType?.trim()?.lowercase()
    if (type == "message" || type == "group_message") {
        return NexoPushDisplayText(
            title = "New message",
            body = "You have a new message."
        )
    }

    return NexoPushDisplayText(
        title = title?.takeIf { it.isNotBlank() } ?: "NEXO",
        body = body?.takeIf { it.isNotBlank() } ?: "You have a new notification."
    )
}
