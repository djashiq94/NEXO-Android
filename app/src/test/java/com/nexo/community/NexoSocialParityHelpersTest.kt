package com.nexo.community

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NexoSocialParityHelpersTest {

    private val now = Instant.parse("2027-01-02T12:00:00Z").toEpochMilli()

    private fun notification(
        id: String,
        hoursAgo: Long,
        readAt: String? = null,
        type: String = "post_reaction",
        category: String = "social",
        targetId: String? = "t-1"
    ): NexoNotificationItem {
        val ts = Instant.ofEpochMilli(now - hoursAgo * 3_600_000L).toString()
        return NexoNotificationItem(
            id = id,
            notificationType = type,
            category = category,
            title = "Title $id",
            createdAt = ts,
            lastEventAt = ts,
            readAt = readAt,
            targetId = targetId
        )
    }

    @Test
    fun `groupNotificationsByTimeBucket separates New, Today, and Earlier accurately`() {
        val items = listOf(
            notification("unread-old", hoursAgo = 48, readAt = null),
            notification("read-recent", hoursAgo = 1, readAt = "2027-01-02T11:30:00Z"),
            notification("read-today", hoursAgo = 8, readAt = "2027-01-02T05:00:00Z"),
            notification("read-earlier", hoursAgo = 36, readAt = "2027-01-01T01:00:00Z")
        )
        val grouped = groupNotificationsByTimeBucket(items, nowEpochMs = now)
        assertEquals(3, grouped.size)
        assertEquals(NexoNotificationTimeBucket.NEW, grouped[0].first)
        assertEquals(listOf("unread-old", "read-recent"), grouped[0].second.map { it.id })
        assertEquals(NexoNotificationTimeBucket.TODAY, grouped[1].first)
        assertEquals(listOf("read-today"), grouped[1].second.map { it.id })
        assertEquals(NexoNotificationTimeBucket.EARLIER, grouped[2].first)
        assertEquals(listOf("read-earlier"), grouped[2].second.map { it.id })
    }

    @Test
    fun `actionable friend request detection requires friend_request type and non-blank targetId`() {
        assertTrue(isActionableFriendRequestNotification(notification("1", 1, type = "friend_request", targetId = "req-1")))
        assertFalse(isActionableFriendRequestNotification(notification("2", 1, type = "friend_request", targetId = null)))
        assertFalse(isActionableFriendRequestNotification(notification("3", 1, type = "post_reaction", targetId = "post-1")))
    }

    @Test
    fun `sortPostComments preserves reply threading under Most Relevant, Newest, and Chronological`() {
        val c1 = NexoPostComment(
            commentId = "c1",
            authorId = "u1",
            body = "First",
            createdAt = "2027-01-01T10:00:00Z",
            reactionCount = 1
        )
        val c1Reply = NexoPostComment(
            commentId = "r1",
            authorId = "u2",
            body = "Reply to c1",
            createdAt = "2027-01-01T10:05:00Z",
            parentCommentId = "c1"
        )
        val c2 = NexoPostComment(
            commentId = "c2",
            authorId = "u3",
            body = "Most liked",
            createdAt = "2027-01-01T11:00:00Z",
            reactionCount = 10
        )
        val c3 = NexoPostComment(
            commentId = "c3",
            authorId = "u4",
            body = "Newest",
            createdAt = "2027-01-01T12:00:00Z",
            reactionCount = 0
        )
        val all = listOf(c1, c1Reply, c2, c3)

        assertEquals(
            listOf("c2", "c1", "r1", "c3"),
            sortPostComments(all, NexoCommentSortOrder.MOST_RELEVANT).map { it.commentId }
        )
        assertEquals(
            listOf("c3", "c2", "c1", "r1"),
            sortPostComments(all, NexoCommentSortOrder.NEWEST).map { it.commentId }
        )
        assertEquals(
            listOf("c1", "r1", "c2", "c3"),
            sortPostComments(all, NexoCommentSortOrder.ALL_CHRONOLOGICAL).map { it.commentId }
        )
    }

    @Test
    fun `extractFirstHttpUrl parses valid links and ignores non-http text`() {
        assertNull(extractFirstHttpUrl("No links here #nexo @friend"))
        assertNull(extractFirstHttpUrl("javascript:alert(1)"))
        val preview = extractFirstHttpUrl("Check out https://www.nexo.community/launch/2027! Awesome")
        assertNotNull(preview)
        assertEquals("https://www.nexo.community/launch/2027", preview?.url)
        assertEquals("nexo.community", preview?.host)
        assertEquals("nexo.community/launch/2027", preview?.displayPath)
    }

    @Test
    fun `buildRichSocialAnnotatedString highlights hashtags, mentions, and links`() {
        val annotated = buildRichSocialAnnotatedString(
            "Hello @amina check #NexoLaunch at https://nexo.community/post/1.",
            accentColor = Color(0xFF1877F2)
        )
        assertEquals(3, annotated.spanStyles.size)
        assertEquals("https://nexo.community/post/abc-123", buildNexoPostShareUrl(" abc-123 "))
    }

    @Test
    fun `paginated notifications deduplicate shifted offset overlaps cleanly`() {
        val page1 = listOf(notification("n1", 1), notification("n2", 2))
        val shiftedPage2 = listOf(notification("n2", 2), notification("n3", 4))
        val merged = (page1 + shiftedPage2).distinctBy(NexoNotificationItem::id)
        assertEquals(listOf("n1", "n2", "n3"), merged.map { it.id })
        val buckets = groupNotificationsByTimeBucket(merged, nowEpochMs = now)
        assertEquals(3, buckets.sumOf { it.second.size })
    }

    @Test
    fun `formatCompactNotificationTime formats elapsed intervals cleanly`() {
        val nowMs = Instant.parse("2027-01-02T12:00:00Z").toEpochMilli()
        assertEquals("", formatCompactNotificationTime(null, nowMs))
        assertEquals("Just now", formatCompactNotificationTime("2027-01-02T11:59:45Z", nowMs))
        assertEquals("26m", formatCompactNotificationTime("2027-01-02T11:34:00Z", nowMs))
        assertEquals("3h", formatCompactNotificationTime("2027-01-02T09:00:00Z", nowMs))
        assertEquals("5d", formatCompactNotificationTime("2026-12-28T12:00:00Z", nowMs))
        assertEquals("2mo", formatCompactNotificationTime("2026-11-01T12:00:00Z", nowMs))
        assertEquals("1y", formatCompactNotificationTime("2025-12-20T12:00:00Z", nowMs))
    }

    @Test
    fun `buildNotificationSummaryAnnotatedText bolds actor and handles grouped events`() {
        val single = NexoNotificationItem(
            id = "s1",
            notificationType = "post_reaction",
            category = "social",
            title = "Post reaction",
            body = "reacted to your photo.",
            createdAt = "2027-01-02T11:30:00Z",
            lastEventAt = "2027-01-02T11:30:00Z",
            actorName = "Amina Rahman",
            eventCount = 1
        )
        val singleAnnotated = buildNotificationSummaryAnnotatedText(single)
        assertEquals("Amina Rahman reacted to your photo.", singleAnnotated.text)
        assertEquals(0, singleAnnotated.spanStyles.first().start)
        assertEquals("Amina Rahman".length, singleAnnotated.spanStyles.first().end)

        val grouped = single.copy(eventCount = 4, body = "liked your reel.")
        assertEquals(
            "Amina Rahman and 3 others liked your reel.",
            buildNotificationSummaryAnnotatedText(grouped).text
        )
    }

    @Test
    fun `resolveNotificationBadgeStyle maps Facebook categories consistently`() {
        assertEquals(Color(0xFFE11D48), resolveNotificationBadgeStyle("reel_like", "social").backgroundColor)
        assertEquals(Color(0xFF1877F2), resolveNotificationBadgeStyle("story_reply", "social").backgroundColor)
        assertEquals(Color(0xFF1877F2), resolveNotificationBadgeStyle("post_reaction", "social").backgroundColor)
        assertEquals(Color(0xFF22C55E), resolveNotificationBadgeStyle("comment_reply", "social").backgroundColor)
        assertEquals(Color(0xFFEA580C), resolveNotificationBadgeStyle("page_invite", "social").backgroundColor)
    }
}
