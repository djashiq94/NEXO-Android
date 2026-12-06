package com.nexo.community

import androidx.compose.material3.DropdownMenu
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoProfileUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ownerCanPinAndUnpinOwnProfilePost() {
        var requestedPinState: Boolean? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = true,
                        isPinned = false,
                        onToggle = { requestedPinState = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Pin to profile").assertIsDisplayed().performClick()
        assertEquals(true, requestedPinState)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = true,
                        isPinned = true,
                        onToggle = { requestedPinState = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Unpin from profile").assertIsDisplayed().performClick()
        assertEquals(false, requestedPinState)
    }

    @Test
    fun nonOwnerDoesNotSeeProfilePinAction() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = false,
                        isPinned = false,
                        onToggle = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Pin to profile").assertDoesNotExist()
        composeRule.onNodeWithText("Unpin from profile").assertDoesNotExist()
    }

    @Test
    fun ownProfileReelsShowsOwnerEmptyState() {
        var requestedMemberId: String? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileReelsSection(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadMemberVideosPage = { memberId, _, _ ->
                        requestedMemberId = memberId
                        Result.success(emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your Reels").assertIsDisplayed()
        composeRule.onNodeWithText("Your Reels will appear here").assertIsDisplayed()
        assertEquals("owner-id", requestedMemberId)
    }

    @Test
    fun otherMemberReelsShowsPrivacySafeEmptyState() {
        var requestedMemberId: String? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileReelsSection(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberVideosPage = { memberId, _, _ ->
                        requestedMemberId = memberId
                        Result.success(emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reels").assertIsDisplayed()
        composeRule.onNodeWithText("No Reels to show").assertIsDisplayed()
        composeRule.onNodeWithText("This member has no videos available to you.").assertIsDisplayed()
        assertEquals("member-id", requestedMemberId)
    }

    @Test
    fun reelsShowsThrownLoaderErrorAndRetriesSuccessfully() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileReelsSection(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberVideosPage = { _, _, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary video service error")
                        }
                        Result.success(emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary video service error").assertIsDisplayed()
        composeRule.onNodeWithText(" Retry").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No Reels to show").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary video service error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun profileTimelineShowsThrownLoaderErrorAndRetriesCorrectPage() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileTimeline(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberPostsPage = { _, _, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary timeline service error")
                        }
                        NexoPostsResult(success = true, posts = emptyList())
                    },
                    loadPinnedPost = { Result.success(null) },
                    currentUserIdProvider = { null }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary timeline service error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No posts to show").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary timeline service error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun featuredCandidateLoadErrorCanBeRetriedInsideManageDialog() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileFeaturedSection(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadFeaturedItems = { Result.success(emptyList()) },
                    loadCandidateItems = {
                        attempts += 1
                        if (attempts == 1) {
                            Result.failure(IllegalStateException("Temporary featured candidate error"))
                        } else {
                            Result.success(emptyList())
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add featured items").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary featured candidate error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            "No more eligible posts, photos or albums are available."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Temporary featured candidate error").assertDoesNotExist()
        assertEquals(2, attempts)
    }
}
