package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoFacebookFeedReelsFriendsTest {

    @Test
    fun hasUnsavedPostComposerContent_detectsTextMediaFeelingAndLocation() {
        assertFalse(hasUnsavedPostComposerContent("", 0, null, null))
        assertFalse(hasUnsavedPostComposerContent("   \n ", 0, "  ", ""))
        assertTrue(hasUnsavedPostComposerContent("Hello NEXO!", 0, null, null))
        assertTrue(hasUnsavedPostComposerContent("", 1, null, null))
        assertTrue(hasUnsavedPostComposerContent("", 0, "Happy", null))
        assertTrue(hasUnsavedPostComposerContent("", 0, null, "Dhaka"))
    }

    @Test
    fun savedPostDraft_isNotEmptyReflectsFields() {
        assertFalse(NexoSavedPostDraft().isNotEmpty)
        assertFalse(NexoSavedPostDraft(text = "  ", feeling = "", location = " ").isNotEmpty)
        assertTrue(NexoSavedPostDraft(text = "Draft text").isNotEmpty)
        assertTrue(NexoSavedPostDraft(feeling = "Excited").isNotEmpty)
        assertTrue(NexoSavedPostDraft(location = "Chittagong").isNotEmpty)
    }

    @Test
    fun formatCompactSocialCount_formatsCountsLikeFacebookReels() {
        assertEquals("0", formatCompactSocialCount(-5))
        assertEquals("0", formatCompactSocialCount(0))
        assertEquals("42", formatCompactSocialCount(42))
        assertEquals("999", formatCompactSocialCount(999))
        assertEquals("1K", formatCompactSocialCount(1_000))
        assertEquals("8.6K", formatCompactSocialCount(8_600))
        assertEquals("12.4K", formatCompactSocialCount(12_400))
        assertEquals("1M", formatCompactSocialCount(1_000_000))
        assertEquals("1.5M", formatCompactSocialCount(1_500_000))
    }

    @Test
    fun sortNexoFriends_ordersByDefaultOnlineNameAndNewest() {
        val alice = NexoFriendListMember(
            userId = "u-alice",
            memberId = 1L,
            username = "alice",
            firstName = "Alice",
            lastName = "Rahman",
            friendSince = "2025-05-01T10:00:00Z"
        )
        val zara = NexoFriendListMember(
            userId = "u-zara",
            memberId = 2L,
            username = "zara",
            firstName = "Zara",
            lastName = "Khan",
            friendSince = "2026-11-15T10:00:00Z"
        )
        val bob = NexoFriendListMember(
            userId = "u-bob",
            memberId = 3L,
            username = "bob",
            firstName = "Bob",
            lastName = "Islam",
            friendSince = "2026-01-20T10:00:00Z"
        )
        val list = listOf(zara, bob, alice)

        assertEquals(
            listOf("u-zara", "u-bob", "u-alice"),
            sortNexoFriends(list, NexoFriendsSortOrder.DEFAULT, setOf("u-bob")).map { it.userId }
        )
        assertEquals(
            listOf("u-bob", "u-zara", "u-alice"),
            sortNexoFriends(list, NexoFriendsSortOrder.ONLINE_FIRST, setOf("u-bob", "u-zara")).map { it.userId }
        )
        assertEquals(
            listOf("u-alice", "u-bob", "u-zara"),
            sortNexoFriends(list, NexoFriendsSortOrder.NAME_ASC, emptySet()).map { it.userId }
        )
        assertEquals(
            listOf("u-zara", "u-bob", "u-alice"),
            sortNexoFriends(list, NexoFriendsSortOrder.NEWEST, emptySet()).map { it.userId }
        )
    }

    @Test
    fun formatFriendRequestAge_formatsRelativeUnitsSafely() {
        val now = java.time.Instant.parse("2027-01-02T12:00:00Z").toEpochMilli()
        assertEquals("", formatFriendRequestAge(null, now))
        assertEquals("", formatFriendRequestAge("   ", now))
        assertEquals("", formatFriendRequestAge("not-a-timestamp", now))
        assertEquals("Just now", formatFriendRequestAge("2027-01-02T11:59:40Z", now))
        assertEquals("15m", formatFriendRequestAge("2027-01-02T11:45:00Z", now))
        assertEquals("5h", formatFriendRequestAge("2027-01-02T07:00:00Z", now))
        assertEquals("3d", formatFriendRequestAge("2026-12-30T12:00:00Z", now))
        assertEquals("2w", formatFriendRequestAge("2026-12-19T12:00:00Z", now))
    }

    @Test
    fun fullDisplayName_fallsBackGracefully() {
        assertEquals("Ashiq Rahman", fullDisplayName("Ashiq", "Rahman", "ashiq94"))
        assertEquals("Ashiq", fullDisplayName("Ashiq", null, "ashiq94"))
        assertEquals("ashiq94", fullDisplayName("", " ", "ashiq94"))
        assertEquals("NEXO Member", fullDisplayName(null, null, " "))
    }
}
