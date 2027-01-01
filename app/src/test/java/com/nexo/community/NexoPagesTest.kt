package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoPagesTest {

    @Test
    fun pagesFilterKeysMatchBackendContract() {
        assertEquals(
            listOf("discover", "following", "mine"),
            NexoPagesFilter.entries.map { it.filterKey }
        )
    }

    @Test
    fun normalizeAndSuggestHandleProduceValidLowercaseSlugs() {
        assertEquals("dhaka-runners", suggestNexoPageHandleFromName("  Dhaka Runners!!  "))
        assertEquals("nexo_creators.2027", normalizeNexoPageHandle("NEXO_Creators.2027"))
        assertEquals(40, normalizeNexoPageHandle("a".repeat(60)).length)
        assertEquals("my-", sanitizeNexoPageHandleInput("my-"))
        assertEquals("my-page-", sanitizeNexoPageHandleInput("My Page "))
    }

    @Test
    fun validatePageDraftChecksHandleNameAndWebsiteProtocol() {
        assertNotNull(
            validateNexoPageDraft(
                name = "X",
                handle = "valid_handle",
                category = "Community",
                bio = "",
                websiteUrl = "",
                locationText = ""
            )
        )
        assertNotNull(
            validateNexoPageDraft(
                name = "NEXO Builders",
                handle = "ab",
                category = "Community",
                bio = "",
                websiteUrl = "",
                locationText = ""
            )
        )
        assertNotNull(
            validateNexoPageDraft(
                name = "NEXO Builders",
                handle = "---",
                category = "Community",
                bio = "",
                websiteUrl = "",
                locationText = ""
            )
        )
        assertNotNull(
            validateNexoPageDraft(
                name = "NEXO Builders",
                handle = "nexo-builders",
                category = "Community",
                bio = "",
                websiteUrl = "javascript:alert(1)",
                locationText = ""
            )
        )
        assertNotNull(
            validateNexoPageDraft(
                name = "NEXO Builders",
                handle = "nexo-builders",
                category = "Community",
                bio = "",
                websiteUrl = "https://",
                locationText = ""
            )
        )
        assertNull(
            validateNexoPageDraft(
                name = "NEXO Builders",
                handle = "nexo-builders",
                category = "Technology",
                bio = "Android builders community",
                websiteUrl = "https://nexo.community",
                locationText = "Dhaka"
            )
        )
    }

    @Test
    fun validatePagePostContentEnforcesBounds() {
        assertNotNull(validateNexoPagePostContent("  "))
        assertNull(validateNexoPagePostContent("Launching our weekend sprint!"))
        assertNotNull(validateNexoPagePostContent("p".repeat(5001)))
    }

    @Test
    fun applyFollowAndLikeUpdatesMutateOnlyTargetRows() {
        val page1 = NexoPageItem(
            pageId = "page-1",
            ownerUserId = "owner-1",
            name = "NEXO Creators",
            handle = "nexo-creators",
            followerCount = 10,
            isFollowing = false
        )
        val page2 = page1.copy(pageId = "page-2", handle = "other-page")
        val updatedPages = applyNexoPageFollowUpdate(
            pages = listOf(page1, page2),
            pageId = "page-1",
            result = NexoPageFollowResult(isFollowing = true, followerCount = 11)
        )
        assertTrue(updatedPages[0].isFollowing)
        assertEquals(11L, updatedPages[0].followerCount)
        assertFalse(updatedPages[1].isFollowing)
        assertEquals(10L, updatedPages[1].followerCount)

        val post1 = NexoPagePost(
            postId = "pp-1",
            pageId = "page-1",
            pageName = "NEXO Creators",
            pageHandle = "nexo-creators",
            content = "Hello followers!",
            likeCount = 4,
            viewerLiked = false
        )
        val updatedPosts = applyNexoPagePostLikeUpdate(
            posts = listOf(post1),
            postId = "pp-1",
            result = NexoPagePostLikeResult(liked = true, likeCount = 5)
        )
        assertTrue(updatedPosts[0].viewerLiked)
        assertEquals(5L, updatedPosts[0].likeCount)
    }
}
