package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoGroupsFacebookHelpersTest {

    @Test
    fun filterVisibleGroupDetailTabs_includesPendingOnlyWhenVisible() {
        val withPending = filterVisibleGroupDetailTabs(showPendingTab = true)
        assertEquals(listOf("Feed", "Pending", "Members", "About & Rules"), withPending.map { it.label })

        val memberOnly = filterVisibleGroupDetailTabs(showPendingTab = false)
        assertFalse(NexoGroupDetailTab.PENDING in memberOnly)
        assertEquals(listOf("Feed", "Members", "About & Rules"), memberOnly.map { it.label })
    }

    @Test
    fun mergeForYouGroupFeedPosts_filtersPendingDuplicatesAndOrdersNewestFirst() {
        val g1 = NexoGroupSummary(
            conversation = NexoGroupConversation(id = "g1", conversationType = "group", title = "Group 1", createdAt = "2027-01-01T00:00:00Z"),
            memberCount = 12,
            myRole = "admin"
        )
        val g2 = NexoGroupSummary(
            conversation = NexoGroupConversation(id = "g2", conversationType = "group", title = "Group 2", createdAt = "2027-01-01T01:00:00Z"),
            memberCount = 5,
            myRole = "member"
        )
        val merged = mergeForYouGroupFeedPosts(
            groups = listOf(g1, g2),
            postsByGroup = mapOf(
                "g1" to listOf(
                    NexoCommunityGroupPost(postId = "p1", conversationId = "g1", authorId = "u1", content = "Older", approvalStatus = "approved", createdAt = "2027-01-01T10:00:00Z"),
                    NexoCommunityGroupPost(postId = "p2", conversationId = "g1", authorId = "u1", content = "Pending", approvalStatus = "pending", createdAt = "2027-01-02T12:00:00Z")
                ),
                "g2" to listOf(
                    NexoCommunityGroupPost(postId = "p3", conversationId = "g2", authorId = "u2", content = "Newest", approvalStatus = "approved", createdAt = "2027-01-02T09:00:00Z"),
                    NexoCommunityGroupPost(postId = "p1", conversationId = "g1", authorId = "u1", content = "Duplicate", approvalStatus = "approved", createdAt = "2027-01-01T10:00:00Z")
                )
            )
        )
        assertEquals(listOf("p3", "p1"), merged.map { it.post.postId })
        assertEquals("Group 2", merged.first().group.conversation.title)
    }

    @Test
    fun formatGroupInvitePolicyAndHeroSubtitle_formatCleanly() {
        assertEquals("All members can invite", formatGroupInvitePolicyLabel("all_members"))
        assertEquals("Admins only can invite", formatGroupInvitePolicyLabel("admins_only"))
        assertEquals(
            "Private group · 1.2K members · Admin · Approval on",
            buildGroupHeroSubtitle(memberCount = 1250, role = "admin", requirePostApproval = true)
        )
        assertEquals(
            "Private group · 1 member · Member",
            buildGroupHeroSubtitle(memberCount = 1, role = "member", requirePostApproval = false)
        )
    }

    @Test
    fun buildGroupMembersPhotoMap_resolvesOwnAndMemberPhotos() {
        val members = listOf(
            NexoGroupMemberDetails(
                membership = NexoGroupMemberRow(id = "m1", conversationId = "g1", userId = "me", memberRole = "admin"),
                profile = null
            ),
            NexoGroupMemberDetails(
                membership = NexoGroupMemberRow(id = "m2", conversationId = "g1", userId = "friend", memberRole = "member"),
                profile = NexoOtherMemberProfile(userId = "friend", memberId = 2L, firstName = "Tariq", lastName = "Hasan", profilePhotoUrl = "friend/p.jpg")
            )
        )
        val myProfile = NexoProfile(
            id = "me",
            memberId = 1L,
            username = "ashiq",
            firstName = "Ashiq",
            lastName = "Islam",
            profilePhotoUrl = "me/p.jpg"
        )
        val map = buildGroupMembersPhotoMap(members, currentUserId = "me", currentUserProfile = myProfile)
        assertEquals("me/p.jpg", map["me"])
        assertEquals("friend/p.jpg", map["friend"])
        assertTrue(resolveGroupMemberDisplayName(members[0], "me", myProfile).contains("Ashiq"))
        assertEquals("Tariq Hasan", resolveGroupMemberDisplayName(members[1], "me", myProfile))
    }
}
