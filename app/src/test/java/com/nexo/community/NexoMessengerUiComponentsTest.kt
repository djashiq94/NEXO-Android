package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NexoMessengerUiComponentsTest {

    @Test
    fun bubbleGroupingCombinesConsecutiveSameSenderWithinThreeMinutes() {
        val inputs = listOf(
            NexoBubbleGroupingInput("m1", "u1", "2027-01-01T10:00:00Z"),
            NexoBubbleGroupingInput("m2", "u1", "2027-01-01T10:01:00Z"),
            NexoBubbleGroupingInput("m3", "u1", "2027-01-01T10:02:30Z"),
            NexoBubbleGroupingInput("m4", "u2", "2027-01-01T10:02:45Z"),
            NexoBubbleGroupingInput("m5", "u2", "2027-01-01T10:10:00Z")
        )

        val positions = computeNexoMessageBubblePositions(inputs)

        assertEquals(NexoBubblePosition.TOP, positions["m1"])
        assertEquals(NexoBubblePosition.MIDDLE, positions["m2"])
        assertEquals(NexoBubblePosition.BOTTOM, positions["m3"])
        assertEquals(NexoBubblePosition.SINGLE, positions["m4"])
        assertEquals(NexoBubblePosition.SINGLE, positions["m5"])
    }

    @Test
    fun deletedOrSystemMessagesBreakBubbleGroups() {
        val inputs = listOf(
            NexoBubbleGroupingInput("m1", "u1", "2027-01-01T10:00:00Z"),
            NexoBubbleGroupingInput("m2", "u1", "2027-01-01T10:00:20Z", isDeleted = true),
            NexoBubbleGroupingInput("m3", "u1", "2027-01-01T10:00:40Z"),
            NexoBubbleGroupingInput("m4", "u1", "2027-01-01T10:00:50Z")
        )

        val positions = computeNexoMessageBubblePositions(inputs)

        assertEquals(NexoBubblePosition.SINGLE, positions["m1"])
        assertEquals(NexoBubblePosition.SINGLE, positions["m2"])
        assertEquals(NexoBubblePosition.TOP, positions["m3"])
        assertEquals(NexoBubblePosition.BOTTOM, positions["m4"])
    }

    @Test
    fun bubbleCornerRadiiMatchMessengerStackedGeometry() {
        assertEquals(NexoBubbleCorners(18, 18, 18, 18), nexoMessageBubbleCorners(true, NexoBubblePosition.SINGLE))
        assertEquals(NexoBubbleCorners(18, 18, 4, 18), nexoMessageBubbleCorners(true, NexoBubblePosition.TOP))
        assertEquals(NexoBubbleCorners(18, 4, 4, 18), nexoMessageBubbleCorners(true, NexoBubblePosition.MIDDLE))
        assertEquals(NexoBubbleCorners(18, 4, 18, 18), nexoMessageBubbleCorners(true, NexoBubblePosition.BOTTOM))

        assertEquals(NexoBubbleCorners(18, 18, 18, 4), nexoMessageBubbleCorners(false, NexoBubblePosition.TOP))
        assertEquals(NexoBubbleCorners(4, 18, 18, 4), nexoMessageBubbleCorners(false, NexoBubblePosition.MIDDLE))
        assertEquals(NexoBubbleCorners(4, 18, 18, 18), nexoMessageBubbleCorners(false, NexoBubblePosition.BOTTOM))
    }

    @Test
    fun latestSeenOutgoingMessageSelectsLastReadMineNonDeleted() {
        val inputs = listOf(
            NexoBubbleGroupingInput("m1", "me", "2027-01-01T10:00:00Z"),
            NexoBubbleGroupingInput("m2", "other", "2027-01-01T10:01:00Z"),
            NexoBubbleGroupingInput("m3", "me", "2027-01-01T10:02:00Z"),
            NexoBubbleGroupingInput("m4", "me", "2027-01-01T10:03:00Z", isDeleted = true),
            NexoBubbleGroupingInput("m5", "me", "2027-01-01T10:04:00Z")
        )

        assertEquals(
            "m3",
            findLatestSeenOutgoingMessageId(inputs, "me", setOf("m1", "m3", "m4"))
        )
        assertNull(
            findLatestSeenOutgoingMessageId(inputs, "me", emptySet())
        )
    }

    @Test
    fun inboxConversationFilteringSupportsAllPriorityUnreadAndGroups() {
        val conversations = listOf(
            NexoConversationSummary("c1", "direct", "u1", "Alice", null, unreadCount = 2),
            NexoConversationSummary("c2", "group", null, "Dev Squad", null, unreadCount = 0),
            NexoConversationSummary("c3", "channel", null, "NEXO News", null, unreadCount = 5),
            NexoConversationSummary("c4", "direct", "u2", "Bob", null, unreadCount = 0)
        )

        assertEquals(4, filterNexoInboxConversations(conversations, NexoInboxFilter.ALL, setOf("c4")).size)
        assertEquals(listOf("c4"), filterNexoInboxConversations(conversations, NexoInboxFilter.PRIORITY, setOf("c4")).map { it.conversationId })
        assertEquals(listOf("c1", "c3"), filterNexoInboxConversations(conversations, NexoInboxFilter.UNREAD, emptySet()).map { it.conversationId })
        assertEquals(listOf("c2", "c3"), filterNexoInboxConversations(conversations, NexoInboxFilter.GROUPS, emptySet()).map { it.conversationId })
    }

    @Test
    fun postgresOffsetTimestampsGroupWithinThreeMinutesAndSplitBeyond() {
        val inputs = listOf(
            NexoBubbleGroupingInput("m1", "u1", "2027-01-01T10:00:00+00:00"),
            NexoBubbleGroupingInput("m2", "u1", "2027-01-01T10:02:00+00:00"),
            NexoBubbleGroupingInput("m3", "u1", "2027-01-01T10:06:00+00:00")
        )

        val positions = computeNexoMessageBubblePositions(inputs)

        assertEquals(NexoBubblePosition.TOP, positions["m1"])
        assertEquals(NexoBubblePosition.BOTTOM, positions["m2"])
        assertEquals(NexoBubblePosition.SINGLE, positions["m3"])
    }

    @Test
    fun unparseableTimestampsFailClosedAndDoNotMergeMessages() {
        val inputs = listOf(
            NexoBubbleGroupingInput("m1", "u1", ""),
            NexoBubbleGroupingInput("m2", "u1", "not-a-timestamp")
        )

        val positions = computeNexoMessageBubblePositions(inputs)

        assertEquals(NexoBubblePosition.SINGLE, positions["m1"])
        assertEquals(NexoBubblePosition.SINGLE, positions["m2"])
    }
}
