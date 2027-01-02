package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoProfileFacebookHelpersTest {

    @Test
    fun formatCompactProfileCount_formatsSmallThousandsAndMillions() {
        assertEquals("0", formatCompactProfileCount(null))
        assertEquals("0", formatCompactProfileCount(-5L))
        assertEquals("537", formatCompactProfileCount(537L))
        assertEquals("1K", formatCompactProfileCount(1_000L))
        assertEquals("3.1K", formatCompactProfileCount(3_142L))
        assertEquals("1.2M", formatCompactProfileCount(1_250_000L))
    }

    @Test
    fun buildNexoProfileShareUrl_usesHandleOrFallbackUserId() {
        assertEquals(
            "https://nexo.community/@ashiqul_islam",
            buildNexoProfileShareUrl("ashiqul_islam", "user-123")
        )
        assertEquals(
            "https://nexo.community/@ashiq",
            buildNexoProfileShareUrl(" @ashiq ", "user-123")
        )
        assertEquals(
            "https://nexo.community/profile/user-123",
            buildNexoProfileShareUrl("  ", "user-123")
        )
    }

    @Test
    fun validateHttpProfileUrl_acceptsHttpAndHttpsAndRejectsUnsafeSchemes() {
        assertEquals("https://linkedin.com/in/ashiq", validateHttpProfileUrl("  https://linkedin.com/in/ashiq  "))
        assertEquals("http://example.org", validateHttpProfileUrl("http://example.org"))
        assertNull(validateHttpProfileUrl("javascript:alert(1)"))
        assertNull(validateHttpProfileUrl("intent://profile#Intent"))
        assertNull(validateHttpProfileUrl("https://has spaces.example.com"))
        assertNull(validateHttpProfileUrl("not a url"))
    }

    @Test
    fun isProfileNoteActive_respects24HourExpiry() {
        val nowMs = 1_800_000_000_000L
        val activeNote = NexoProfileNote(
            noteText = "Building NEXO!",
            expiresAt = java.time.Instant.ofEpochMilli(nowMs + 60_000L).toString()
        )
        val expiredNote = NexoProfileNote(
            noteText = "Old note",
            expiresAt = java.time.Instant.ofEpochMilli(nowMs - 60_000L).toString()
        )
        val blankNote = NexoProfileNote(noteText = "   ")

        assertTrue(isProfileNoteActive(activeNote, nowMs))
        assertFalse(isProfileNoteActive(expiredNote, nowMs))
        assertFalse(isProfileNoteActive(blankNote, nowMs))
        assertFalse(isProfileNoteActive(null, nowMs))
    }

    @Test
    fun formatBirthdayMonthDay_formatsIsoDatesWithoutExposingYear() {
        assertEquals("November 18", formatBirthdayMonthDay("1994-11-18"))
        assertEquals("January 2", formatBirthdayMonthDay("1998-01-02T00:00:00Z"))
        assertNull(formatBirthdayMonthDay("  "))
    }

    @Test
    fun buildProfileExperienceInlineEntries_combinesStructuredAndLegacyWithoutDuplicates() {
        val items = listOf(
            NexoProfileExperienceItem(id = "1", entryType = "work", organization = "Banglalink"),
            NexoProfileExperienceItem(id = "2", entryType = "education", organization = "BRAC University")
        )
        val entries = buildProfileExperienceInlineEntries(
            experienceItems = items,
            legacyWorkplace = "banglalink",
            legacyEducation = "Dhaka College"
        )
        assertEquals(
            listOf(
                "work" to "Banglalink",
                "education" to "BRAC University",
                "education" to "Dhaka College"
            ),
            entries
        )
    }

    @Test
    fun resolvePrimaryProfileActionMode_prefersProDashboardThenActionButton() {
        assertEquals("dashboard", resolvePrimaryProfileActionMode(NexoProfilePreferences(proModeEnabled = true, actionButtonLabel = "Book")))
        assertEquals("action_button", resolvePrimaryProfileActionMode(NexoProfilePreferences(proModeEnabled = false, actionButtonLabel = "Book now")))
        assertEquals("standard", resolvePrimaryProfileActionMode(NexoProfilePreferences(proModeEnabled = false, actionButtonLabel = "")))
    }

    @Test
    fun profileTabs_matchExpectedOrderAndLabels() {
        assertEquals(
            listOf("All", "Reels", "Photos", "Memories", "Events"),
            NexoProfileSectionTab.entries.map { it.label }
        )
    }

    @Test
    fun resolveVisibleOtherProfileTabs_hidesFriendsTabWhenFriendListPrivate() {
        val allowedTabs = resolveVisibleOtherProfileTabs(canViewFriendList = true)
        assertTrue(NexoOtherProfileSectionTab.FRIENDS in allowedTabs)
        assertEquals(listOf("All", "Reels", "Photos", "Videos", "Friends", "About"), allowedTabs.map { it.label })

        val hiddenTabs = resolveVisibleOtherProfileTabs(canViewFriendList = false)
        assertFalse(NexoOtherProfileSectionTab.FRIENDS in hiddenTabs)
        assertEquals(listOf("All", "Reels", "Photos", "Videos", "About"), hiddenTabs.map { it.label })
    }

    @Test
    fun resolveOtherProfilePresenceDisplay_hidesOnlineGreenStateWhenBlockedOrRestricted() {
        assertEquals(false to "Blocked", resolveOtherProfilePresenceDisplay(isBlockedByMe = true, isRestrictedByMe = false, isMemberOnline = true, formattedLastSeen = "Last seen today"))
        assertEquals(false to "Restricted", resolveOtherProfilePresenceDisplay(isBlockedByMe = false, isRestrictedByMe = true, isMemberOnline = true, formattedLastSeen = "Last seen today"))
        assertEquals(true to "Online", resolveOtherProfilePresenceDisplay(isBlockedByMe = false, isRestrictedByMe = false, isMemberOnline = true, formattedLastSeen = "Last seen today"))
        assertEquals(false to "Last seen today", resolveOtherProfilePresenceDisplay(isBlockedByMe = false, isRestrictedByMe = false, isMemberOnline = false, formattedLastSeen = "Last seen today"))
    }

    @Test
    fun memberProfileDisplayAdapters_preserveIdentityAndPrivateFieldsSafely() {
        val member = NexoOtherMemberProfile(
            userId = "u-9",
            memberId = 42L,
            username = "ashiq",
            firstName = "Ashiq",
            lastName = "Islam",
            profilePhotoUrl = "u-9/avatar.jpg",
            coverPhotoUrl = "u-9/cover.jpg",
            bio = "Android engineer",
            city = "Dhaka",
            hometown = "Cumilla",
            workplace = "NEXO",
            education = "BRACU",
            dateOfBirth = "1994-11-18"
        )
        val profile = member.toDisplayProfile()
        val priv = member.toDisplayPrivateInfo()
        assertEquals("u-9", profile.id)
        assertEquals("Ashiq", profile.firstName)
        assertEquals("Dhaka", profile.city)
        assertEquals("NEXO", priv.workplace)
        assertEquals("BRACU", priv.education)
        assertEquals("1994-11-18", priv.dateOfBirth)
    }
}
