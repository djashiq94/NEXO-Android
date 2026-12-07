package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoPushRoutingTest {
    @Test
    fun friendRequestOpensRequesterProfile() {
        assertEquals(
            NexoPushDestination.Profile("requester-123"),
            resolveNexoPushDestination(
                eventType = "friend_request",
                conversationId = null,
                targetType = "profile",
                targetId = "requester-123",
                notificationId = "queue-job-friend-request"
            )
        )
    }

    @Test
    fun acceptedFriendRequestOpensAcceptingMemberProfile() {
        assertEquals(
            NexoPushDestination.Profile("accepting-member-123"),
            resolveNexoPushDestination(
                eventType = "friend_request_accepted",
                conversationId = null,
                targetType = "profile",
                targetId = "accepting-member-123",
                notificationId = "queue-job-friend-request-accepted"
            )
        )
    }

    @Test
    fun directMessagePreviewIsGenericEvenWhenSenderProvidesBodyText() {
        assertEquals(
            NexoPushDisplayText(
                title = "New message",
                body = "You have a new message."
            ),
            resolveNexoPushDisplayText(
                notificationType = "message",
                title = "Private message title",
                body = "Private message body"
            )
        )
    }

    @Test
    fun groupMessagePreviewIsGenericEvenWhenSenderProvidesBodyText() {
        assertEquals(
            NexoPushDisplayText(
                title = "New message",
                body = "You have a new message."
            ),
            resolveNexoPushDisplayText(
                notificationType = "group_message",
                title = "Private group message title",
                body = "Private group message body"
            )
        )
    }

    @Test
    fun nonMessageNotificationKeepsItsTitleAndBody() {
        assertEquals(
            NexoPushDisplayText(
                title = "Friend request",
                body = "Someone sent you a friend request."
            ),
            resolveNexoPushDisplayText(
                notificationType = "friend_request",
                title = "Friend request",
                body = "Someone sent you a friend request."
            )
        )
    }

    @Test
    fun mentionOpensMentionedPost() {
        assertEquals(
            NexoPushDestination.Post("mentioned-post-123"),
            resolveNexoPushDestination(
                eventType = "mention",
                conversationId = null,
                targetType = "post",
                targetId = "mentioned-post-123",
                notificationId = "queue-job-mention"
            )
        )
    }

    @Test
    fun friendBirthdayOpensBirthdayMembersProfile() {
        assertEquals(
            NexoPushDestination.Profile("birthday-member-123"),
            resolveNexoPushDestination(
                eventType = "friend_birthday",
                conversationId = null,
                targetType = "profile",
                targetId = "birthday-member-123",
                notificationId = "queue-job-birthday"
            )
        )
    }

    @Test
    fun incomingCallOpensItsConversationWithoutAutoAnswering() {
        assertEquals(
            NexoPushDestination.Conversation("conversation-incoming-call"),
            resolveNexoPushDestination(
                eventType = "incoming_call",
                conversationId = "conversation-incoming-call",
                targetType = null,
                targetId = null,
                notificationId = "queue-job-incoming-call"
            )
        )
    }

    @Test
    fun postReactionUsesDatabaseGroupingIdentityInsteadOfQueueJobId() {
        val firstEvent = nexoPushNotificationTag(
            "queue-job-1", "post_reaction", "post", "post-123"
        )
        val groupedEvent = nexoPushNotificationTag(
            "queue-job-2", "post_reaction", "post", "post-123"
        )

        assertEquals("nexo:group:post_reaction:post-123", firstEvent)
        assertEquals(firstEvent, groupedEvent)
    }

    @Test
    fun postCommentUsesItsOwnDatabaseGroupingIdentity() {
        assertEquals(
            "nexo:group:post_comment:post-123",
            nexoPushNotificationTag("queue-job-1", "post_comment", "post", "post-123")
        )
    }

    @Test
    fun differentPostGroupsAndEventTypesReceiveDifferentTags() {
        val first = nexoPushNotificationTag("queue-1", "post_reaction", "post", "post-123")
        val otherPost = nexoPushNotificationTag("queue-2", "post_reaction", "post", "post-456")
        val otherEvent = nexoPushNotificationTag("queue-3", "post_comment", "post", "post-123")

        assertEquals(false, first == otherPost)
        assertEquals(false, first == otherEvent)
    }

    @Test
    fun unverifiedGroupingContractsRetainUniqueQueueIdentity() {
        assertEquals(
            "nexo:push:queue-1",
            nexoPushNotificationTag("queue-1", "new_follower", "profile", "member-123")
        )
        assertEquals(
            "nexo:push:queue-2",
            nexoPushNotificationTag("queue-2", "group_message", "group", "group-123")
        )
    }

    @Test
    fun notificationTagRejectsBlankQueueAndTargetIds() {
        assertEquals(null, nexoPushNotificationTag(null, "new_follower", "profile", "member-123"))
        assertEquals(null, nexoPushNotificationTag("   ", "new_follower", "profile", "member-123"))
        assertEquals(
            "nexo:push:queue-3",
            nexoPushNotificationTag("queue-3", "post_reaction", "post", "  ")
        )
    }

    @Test
    fun postTargetOpensHighlightedHomePost() {
        assertEquals(
            NexoPushDestination.Post("post-123"),
            resolveNexoPushDestination(
                eventType = "post_comment",
                conversationId = null,
                targetType = "post",
                targetId = "post-123",
                notificationId = "notice-1"
            )
        )
    }

    @Test
    fun profileTargetOpensMemberProfile() {
        assertEquals(
            NexoPushDestination.Profile("member-123"),
            resolveNexoPushDestination(
                eventType = "new_follower",
                conversationId = null,
                targetType = "profile",
                targetId = "member-123",
                notificationId = "notice-2"
            )
        )
    }

    @Test
    fun groupInvitationOpensInvitationList() {
        assertEquals(
            NexoPushDestination.GroupInvitations,
            resolveNexoPushDestination(
                eventType = "group_invitation",
                conversationId = null,
                targetType = "conversation",
                targetId = "conversation-123",
                notificationId = "notice-3"
            )
        )
    }

    @Test
    fun ordinaryGroupTargetOpensGroupConversation() {
        assertEquals(
            NexoPushDestination.Conversation("conversation-123"),
            resolveNexoPushDestination(
                eventType = "group_message",
                conversationId = null,
                targetType = "group",
                targetId = "conversation-123",
                notificationId = "notice-4"
            )
        )
    }

    @Test
    fun conversationTargetOpensMessages() {
        assertEquals(
            NexoPushDestination.Conversation("conversation-123"),
            resolveNexoPushDestination(
                eventType = "message",
                conversationId = "conversation-123",
                targetType = "conversation",
                targetId = "conversation-123",
                notificationId = "notice-5"
            )
        )
    }

    @Test
    fun conversationIdWithoutTargetMetadataStillOpensMessages() {
        assertEquals(
            NexoPushDestination.Conversation("conversation-456"),
            resolveNexoPushDestination(
                eventType = null,
                conversationId = "conversation-456",
                targetType = null,
                targetId = null,
                notificationId = "notice-6"
            )
        )
    }

    @Test
    fun unsupportedTargetFallsBackToNotifications() {
        assertEquals(
            NexoPushDestination.Notifications,
            resolveNexoPushDestination(
                eventType = "new_feature_event",
                conversationId = null,
                targetType = "unsupported",
                targetId = "target-123",
                notificationId = "notice-7"
            )
        )
    }

    @Test
    fun incomingCallWithoutConversationKeepsExistingCallUiBehavior() {
        assertEquals(
            NexoPushDestination.None,
            resolveNexoPushDestination(
                eventType = "incoming_call",
                conversationId = null,
                targetType = null,
                targetId = null,
                notificationId = "notice-8"
            )
        )
    }

    @Test
    fun missedCallAlwaysOpensCallHistory() {
        assertEquals(
            NexoPushDestination.CallHistory,
            resolveNexoPushDestination(
                eventType = "missed_call",
                conversationId = "conversation-789",
                targetType = "post",
                targetId = "post-789",
                notificationId = "notice-9"
            )
        )
    }
}
