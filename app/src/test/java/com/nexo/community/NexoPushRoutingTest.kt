package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoPushRoutingTest {
    @Test
    fun notificationTagIsStableForSameDatabaseNotificationId() {
        val firstPost = nexoPushNotificationTag("notification-123")
        val updatedPost = nexoPushNotificationTag("notification-123")

        assertEquals("nexo:notification-123", firstPost)
        assertEquals(firstPost, updatedPost)
    }

    @Test
    fun notificationTagTrimsWhitespaceAndRejectsBlankIds() {
        assertEquals("nexo:notification-123", nexoPushNotificationTag("  notification-123  "))
        assertEquals(null, nexoPushNotificationTag(null))
        assertEquals(null, nexoPushNotificationTag("   "))
    }

    @Test
    fun differentNotificationRowsReceiveDifferentTags() {
        assertEquals(
            false,
            nexoPushNotificationTag("notification-123") ==
                nexoPushNotificationTag("notification-456")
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
                targetType = "group",
                targetId = "group-123",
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
