package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoDiscoverUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun memberSearchImeActionRunsSameSearchAndShowsResults() {
        var searchedQuery: String? = null
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { query, _, _ ->
                        searchedQuery = query
                        NexoDiscoverResult(success = true, members = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Amina")
        composeRule.onNodeWithTag("discover-member-search").performImeAction()
        composeRule.waitForIdle()

        assertEquals("Amina", searchedQuery)
        composeRule.onNodeWithText("No members found").assertIsDisplayed()
    }

    @Test
    fun topBarSearchRequestMovesFocusToDiscoverMemberSearch() {
        var focusHandled = false
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    focusSearchInitially = true,
                    onSearchFocusHandled = { focusHandled = true },
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { _, _, _ -> NexoDiscoverResult(success = true) }
                )
            }
        }

        composeRule.onNodeWithTag("discover-member-search").assertIsFocused()
        assertTrue(focusHandled)
    }

    @Test
    fun failedMemberSearchShowsRetryInsteadOfNoResults() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { _, _, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            NexoDiscoverResult(
                                success = false,
                                error = "Temporary discover search failure"
                            )
                        } else {
                            NexoDiscoverResult(success = true, members = emptyList())
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("community")
        composeRule.onNodeWithText("Search Members").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary discover search failure").assertIsDisplayed()
        composeRule.onNodeWithText("No members found").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No members found").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary discover search failure").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun failedIncomingRequestLoadCanBeRetriedWithoutShowingEmptyState() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = {
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary friend-request failure")
                        }
                        emptyList()
                    },
                    searchMembersPage = { _, _, _ ->
                        NexoDiscoverResult(success = true, members = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary friend-request failure").assertIsDisplayed()
        composeRule.onNodeWithText("No pending friend requests").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No pending friend requests").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary friend-request failure").assertDoesNotExist()
        assertEquals(2, attempts)
    }
}
