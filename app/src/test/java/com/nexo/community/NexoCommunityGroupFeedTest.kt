package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCommunityGroupFeedTest {

    @Test
    fun adminCanApproveAndRejectPendingPosts() {
        val caps = resolveNexoGroupPostModerationCapabilities(
            myRole = "admin",
            isOwnPost = false,
            approvalStatus = "pending",
            isPinned = false
        )
        assertTrue(caps.canApprove)
        assertTrue(caps.canReject)
        assertFalse(caps.canPin)
        assertFalse(caps.canUnpin)
        assertTrue(caps.canDelete)
    }

    @Test
    fun adminCanPinAndUnpinApprovedPosts() {
        val unpinned = resolveNexoGroupPostModerationCapabilities(
            myRole = "admin",
            isOwnPost = false,
            approvalStatus = "approved",
            isPinned = false
        )
        assertFalse(unpinned.canApprove)
        assertFalse(unpinned.canReject)
        assertTrue(unpinned.canPin)
        assertFalse(unpinned.canUnpin)
        assertTrue(unpinned.canDelete)

        val pinned = resolveNexoGroupPostModerationCapabilities(
            myRole = "ADMIN",
            isOwnPost = true,
            approvalStatus = "approved",
            isPinned = true
        )
        assertFalse(pinned.canPin)
        assertTrue(pinned.canUnpin)
        assertTrue(pinned.canDelete)
    }

    @Test
    fun regularMemberCanOnlyDeleteOwnPosts() {
        val ownPost = resolveNexoGroupPostModerationCapabilities(
            myRole = "member",
            isOwnPost = true,
            approvalStatus = "approved",
            isPinned = false
        )
        assertFalse(ownPost.canApprove)
        assertFalse(ownPost.canReject)
        assertFalse(ownPost.canPin)
        assertFalse(ownPost.canUnpin)
        assertTrue(ownPost.canDelete)

        val otherPost = resolveNexoGroupPostModerationCapabilities(
            myRole = "member",
            isOwnPost = false,
            approvalStatus = "approved",
            isPinned = false
        )
        assertFalse(otherPost.canDelete)
        assertFalse(otherPost.canPin)
    }

    @Test
    fun pendingTabVisibleToAdminsOrWhenApprovalEnabled() {
        assertTrue(shouldShowNexoGroupPendingTab(myRole = "admin", requirePostApproval = false))
        assertTrue(shouldShowNexoGroupPendingTab(myRole = "member", requirePostApproval = true))
        assertFalse(shouldShowNexoGroupPendingTab(myRole = "member", requirePostApproval = false))
    }

    @Test
    fun postAndCommentValidationEnforcesCharacterBounds() {
        assertNotNull(validateNexoGroupPostContent("   "))
        assertNull(validateNexoGroupPostContent("Welcome to our community group!"))
        assertNotNull(validateNexoGroupPostContent("a".repeat(5001)))

        assertNotNull(validateNexoGroupCommentBody(""))
        assertNull(validateNexoGroupCommentBody("Great update!"))
        assertNotNull(validateNexoGroupCommentBody("b".repeat(2001)))
    }

    @Test
    fun sanitizeGroupRulesTrimsAndCapsAt2000Chars() {
        assertEquals("Be respectful", sanitizeNexoGroupRules("  Be respectful  "))
        assertEquals(2000, sanitizeNexoGroupRules("r".repeat(2500)).length)
    }

    @Test
    fun applyReactionUpdateMutatesOnlyTargetPost() {
        val p1 = NexoCommunityGroupPost(
            postId = "post-1",
            conversationId = "group-1",
            authorId = "u1",
            authorName = "Alice",
            content = "Hello",
            reactionCount = 2,
            viewerReaction = null
        )
        val p2 = NexoCommunityGroupPost(
            postId = "post-2",
            conversationId = "group-1",
            authorId = "u2",
            authorName = "Bob",
            content = "World",
            reactionCount = 5,
            viewerReaction = "like"
        )
        val updated = applyNexoGroupPostReactionUpdate(
            posts = listOf(p1, p2),
            postId = "post-1",
            result = NexoGroupPostReactionResult(
                reacted = true,
                viewerReaction = "love",
                reactionCount = 3
            )
        )
        assertEquals("love", updated[0].viewerReaction)
        assertEquals(3L, updated[0].reactionCount)
        assertEquals("like", updated[1].viewerReaction)
        assertEquals(5L, updated[1].reactionCount)
    }
}
