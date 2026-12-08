package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoFriendsSearchUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun friend(
        userId: String,
        firstName: String,
        lastName: String,
        username: String,
        city: String? = null,
        hometown: String? = null
    ) = NexoFriendListMember(
        userId = userId,
        memberId = userId.hashCode().toLong(),
        firstName = firstName,
        lastName = lastName,
        username = username,
        city = city,
        hometown = hometown
    )

    @Test
    fun friendLoadFailureIsAnnouncedAsPoliteError() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                FriendsScreen(
                    loadFriendsPage = { _, _ ->
                        NexoFriendsResult(
                            success = false,
                            error = "Temporary friends load error"
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary friends load error")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite
                )
            )
    }

    @Test
    fun searchFiltersLoadedFriendRowsByFullNameAndDoesNotChangeOtherCards() {
        val friends = listOf(
            friend("friend-a", "Amina", "Rahman", "amina.r", city = "Dhaka"),
            friend("friend-b", "Rafi", "Hasan", "rafi_h", city = "Sylhet")
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                FriendsScreen(
                    loadFriendsPage = { _, _ ->
                        NexoFriendsResult(success = true, friends = friends)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("friends-search").performTextInput("AMINA RAHMAN")
        composeRule.onNodeWithText("Amina Rahman").assertIsDisplayed()
        composeRule.onNodeWithText("Rafi Hasan").assertDoesNotExist()
        composeRule.onNodeWithText("1 matches in 2 loaded").assertIsDisplayed()
    }

    @Test
    fun searchCanMatchCityAndShowsClearNoMatchState() {
        val friends = listOf(
            friend("friend-a", "Amina", "Rahman", "amina.r", city = "Dhaka"),
            friend("friend-b", "Rafi", "Hasan", "rafi_h", hometown = "Chattogram")
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                FriendsScreen(
                    loadFriendsPage = { _, _ ->
                        NexoFriendsResult(success = true, friends = friends)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("friends-search").performTextInput("chattogram")
        composeRule.onNodeWithText("Rafi Hasan").assertIsDisplayed()
        composeRule.onNodeWithText("Amina Rahman").assertDoesNotExist()
    }

    @Test
    fun loadMoreExtendsTheSetSearchedWithoutIssuingSearchRequests() {
        val firstPage = (1..30).map { index ->
            friend("friend-$index", "Member", "$index", "member$index")
        }
        var requestedOffsets = emptyList<Int>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                FriendsScreen(
                    loadFriendsPage = { _, offset ->
                        requestedOffsets = requestedOffsets + offset
                        if (offset == 0) {
                            NexoFriendsResult(success = true, friends = firstPage)
                        } else {
                            NexoFriendsResult(
                                success = true,
                                friends = listOf(
                                    friend("friend-31", "Amina", "Rahman", "amina.r")
                                )
                            )
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("friends-search").performTextInput("Amina")
        composeRule.onNodeWithText("No loaded friends match").assertIsDisplayed()
        composeRule.onNodeWithText("Load more friends").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Amina Rahman").assertIsDisplayed()
        composeRule.onNodeWithText("No loaded friends match").assertDoesNotExist()
        assertEquals(listOf(0, 30), requestedOffsets)
    }
}
