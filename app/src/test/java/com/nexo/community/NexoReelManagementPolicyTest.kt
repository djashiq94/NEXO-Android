package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoReelManagementPolicyTest {
    @Test
    fun authorCanManageTheirOriginalVideoPost() {
        assertTrue(
            canManageNexoReel(
                currentUserId = "member-a",
                authorId = "member-a",
                postId = "post-a",
                videoPostId = "post-a",
                sharedPostId = null
            )
        )
    }

    @Test
    fun anotherMembersReelIsReadOnly() {
        assertFalse(
            canManageNexoReel(
                currentUserId = "member-a",
                authorId = "member-b",
                postId = "post-b",
                videoPostId = "post-b",
                sharedPostId = null
            )
        )
    }

    @Test
    fun sharedOrRepostedVideoIsNeverManagedAsTheOriginal() {
        assertFalse(
            canManageNexoReel(
                currentUserId = "member-a",
                authorId = "member-a",
                postId = "post-repost",
                videoPostId = "post-repost",
                sharedPostId = "original-post"
            )
        )
    }

    @Test
    fun mismatchedVideoPostAndFeedPostIdsAreReadOnly() {
        assertFalse(
            canManageNexoReel(
                currentUserId = "member-a",
                authorId = "member-a",
                postId = "feed-row",
                videoPostId = "video-source",
                sharedPostId = null
            )
        )
    }

    @Test
    fun signedOutMembersCannotManageReels() {
        assertFalse(
            canManageNexoReel(
                currentUserId = null,
                authorId = "member-a",
                postId = "post-a",
                videoPostId = "post-a",
                sharedPostId = null
            )
        )
    }
}
