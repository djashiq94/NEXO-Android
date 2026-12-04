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
}
