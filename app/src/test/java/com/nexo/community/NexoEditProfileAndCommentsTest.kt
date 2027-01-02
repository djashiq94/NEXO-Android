package com.nexo.community

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NexoEditProfileAndCommentsTest {

    @Test
    fun formatFacebookCommentAgeFormatsSecondsMinutesHoursDaysWeeks() {
        val now = Instant.parse("2027-01-02T12:00:00Z")
        assertEquals("Just now", formatFacebookCommentAge("2027-01-02T11:59:45Z", now))
        assertEquals("29m", formatFacebookCommentAge("2027-01-02T11:31:00Z", now))
        assertEquals("4h", formatFacebookCommentAge("2027-01-02T08:00:00Z", now))
        assertEquals("3d", formatFacebookCommentAge("2026-12-30T12:00:00Z", now))
        assertEquals("2w", formatFacebookCommentAge("2026-12-19T12:00:00Z", now))
        assertEquals("Just now", formatFacebookCommentAge(null, now))
    }

    @Test
    fun pureEmojiStickerDetectorMatchesSingleAndClusterEmojisOnly() {
        assertTrue(isPureEmojiStickerComment("👍"))
        assertTrue(isPureEmojiStickerComment("❤️❤️😂"))
        assertFalse(isPureEmojiStickerComment("Onk moja 👍"))
        assertFalse(isPureEmojiStickerComment(""))
        assertFalse(isPureEmojiStickerComment("Hello world"))
    }

    @Test
    fun replyAnnotatedStringHighlightsParentAuthorMentionPrefix() {
        val accent = Color(0xFF1877F2)
        val annotated = buildFacebookCommentBodyAnnotatedString(
            body = "Azad Bhuiyan Nice post #highlight",
            parentAuthorName = "Azad Bhuiyan",
            accentColor = accent
        )
        assertTrue(annotated.spanStyles.any { it.start == 0 && it.end == "Azad Bhuiyan".length && it.item.color == accent })
        assertTrue(annotated.spanStyles.any { it.start == annotated.text.indexOf("#highlight") })
    }

    @Test
    fun prepareReplyDraftPrefixDoesNotDuplicateParentName() {
        assertEquals("Md Sarowar Hossain ", prepareReplyDraftPrefix("", "Md Sarowar Hossain"))
        assertEquals(
            "Md Sarowar Hossain Hello",
            prepareReplyDraftPrefix("Md Sarowar Hossain Hello", "Md Sarowar Hossain")
        )
        assertEquals("", prepareReplyDraftPrefix("", "NEXO member"))
    }

    @Test
    fun splitBirthdayParsesIsoDateCleanly() {
        val split = splitBirthdayForFacebookDisplay("1993-08-30")
        assertNotNull(split)
        assertEquals("August 30", split?.first)
        assertEquals("1993", split?.second)
        assertNull(splitBirthdayForFacebookDisplay("   "))
    }

    @Test
    fun formatRelationshipSummaryHandlesPartnerAndSingleStates() {
        assertEquals("Married to Lutfur Nahar Kanta", formatRelationshipSummary("Married", "Lutfur Nahar Kanta"))
        assertEquals("Single", formatRelationshipSummary("Single", ""))
        assertEquals("Add relationship status", formatRelationshipSummary("", ""))
    }

    @Test
    fun buildPinnedIntroSummaryPrefersPinnedKeysThenFallsBack() {
        val profile = NexoProfile(
            id = "u1",
            memberId = 1L,
            username = "iamaropu",
            firstName = "Ashiqur",
            lastName = "Opu",
            city = "Dhaka, Bangladesh",
            hometown = "Jessore"
        )
        val work = NexoProfileExperienceItem(entryType = "work", organization = "Gildan")
        val details = NexoProfileAboutDetails(pinnedDetailKeys = listOf("Gildan", "KUET"))
        assertEquals("Gildan · KUET", buildPinnedIntroSummary(profile, details, listOf(work)))

        val fallback = buildPinnedIntroSummary(profile, NexoProfileAboutDetails(), listOf(work))
        assertTrue(fallback.contains("Gildan"))
        assertTrue(fallback.contains("Lives in Dhaka, Bangladesh"))
    }

    @Test
    fun highSchoolAndBadgesHelpersWorkAsExpected() {
        val hs = NexoProfileExperienceItem(entryType = "high_school", organization = "JJI High School")
        val legacyHs = NexoProfileExperienceItem(entryType = "education", organization = "RK High", roleOrDegree = "High school diploma")
        val uni = NexoProfileExperienceItem(entryType = "education", organization = "KUET", roleOrDegree = "B.Sc")
        assertTrue(isHighSchoolItem(hs))
        assertTrue(isHighSchoolItem(legacyHs))
        assertFalse(isHighSchoolItem(uni))

        val unverified = NexoProfile(id = "u", memberId = 1L, username = "test", firstName = "Test", lastName = "User")
        assertEquals("You haven't earned any badges this week.", buildEarnedBadgesSummary(unverified))
        assertEquals("Verified Email · Verified Phone", buildEarnedBadgesSummary(unverified.copy(emailVerified = true, phoneVerified = true)))
    }
}
