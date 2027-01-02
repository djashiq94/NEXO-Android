package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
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
    fun loadMoreUsesTheOriginalQueryAndNextServerOffset() {
        val requestedPages = mutableListOf<Pair<String, Int>>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { query, _, offset ->
                        requestedPages += query to offset
                        val count = if (offset == 0) 20 else 1
                        NexoDiscoverResult(
                            success = true,
                            members = (0 until count).map { index ->
                                val memberNumber = offset + index
                                NexoDiscoverMember(
                                    userId = "member-$memberNumber",
                                    memberId = memberNumber.toLong(),
                                    firstName = "Member",
                                    lastName = memberNumber.toString()
                                )
                            }
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Amina")
        composeRule.onNodeWithText("Discover People").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("discover-member-results").performScrollToIndex(19)
        composeRule.onNodeWithText("Load more").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf("Amina" to 0, "Amina" to 20),
            requestedPages
        )
    }

    @Test
    fun editingSearchQueryHidesOldPaginationAndNextSearchStartsAtZero() {
        val requestedPages = mutableListOf<Pair<String, Int>>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { query, _, offset ->
                        requestedPages += query to offset
                        NexoDiscoverResult(
                            success = true,
                            members = (0 until 20).map { index ->
                                NexoDiscoverMember(
                                    userId = "member-$index",
                                    memberId = index.toLong(),
                                    firstName = "Member",
                                    lastName = index.toString()
                                )
                            }
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Amina")
        composeRule.onNodeWithText("Discover People").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("Amina" to 0), requestedPages)

        composeRule.onNodeWithTag("discover-member-search").performTextClearance()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Rafi")
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            "Results are for \"Amina\". Discover again to apply your updated query."
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("discover-member-results").performScrollToIndex(20)
        composeRule.onNodeWithText("Load more").assertDoesNotExist()

        composeRule.onNodeWithText("Discover People").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf("Amina" to 0, "Rafi" to 0),
            requestedPages
        )
        composeRule.onNodeWithText(
            "Results are for \"Amina\". Discover again to apply your updated query."
        ).assertDoesNotExist()
    }

    @Test
    fun publicChannelCategoryHidesPeopleOnlyRequestSection() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = {
                        listOf(
                            NexoIncomingFriendRequest(
                                requestId = "request-1",
                                senderUserId = "member-1",
                                senderMemberId = 101L,
                                firstName = "Amina",
                                lastName = "Rahman"
                            )
                        )
                    },
                    searchMembersPage = { _, _, _ -> NexoDiscoverResult(success = true) },
                    searchChannelsPage = { _, _, _ -> emptyList() }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Incoming Friend Requests").assertIsDisplayed()
        composeRule.onNodeWithText("Public Channels").performClick()
        composeRule.onNodeWithText("Incoming Friend Requests").assertDoesNotExist()
        composeRule.onNodeWithText("Discover public channels").assertIsDisplayed()
    }

    @Test
    fun publicChannelSearchCanFollowAndOpenTheChannel() {
        var searchedQuery: String? = null
        var joinedConversationId: String? = null
        var openedChannel: Pair<String, String>? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { _, _, _ -> NexoDiscoverResult(success = true) },
                    searchChannelsPage = { query, _, offset ->
                        searchedQuery = query
                        assertEquals(0, offset)
                        listOf(
                            NexoBroadcastChannel(
                                conversationId = "channel-1",
                                title = "NEXO Creators",
                                description = "Updates from NEXO creators",
                                subscriberCount = 12L,
                                isSubscribed = false,
                                isPublisher = false
                            )
                        )
                    },
                    joinChannelAction = { conversationId ->
                        joinedConversationId = conversationId
                        true
                    },
                    onOpenChannel = { id, title -> openedChannel = id to title }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Public Channels").performClick()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Creators")
        composeRule.onNodeWithText("Discover Channels").performClick()
        composeRule.waitForIdle()

        assertEquals("Creators", searchedQuery)
        composeRule.onNodeWithText("NEXO Creators").assertIsDisplayed()
        composeRule.onNodeWithText("12 followers").assertIsDisplayed()
        composeRule.onNodeWithText("Follow channel").performClick()
        composeRule.waitForIdle()

        assertEquals("channel-1", joinedConversationId)
        composeRule.onNodeWithText("Open channel").performClick()
        assertEquals("channel-1" to "NEXO Creators", openedChannel)
    }

    @Test
    fun channelPaginationStaysBoundToTheQueryThatProducedTheResults() {
        val requestedPages = mutableListOf<Pair<String, Int>>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    loadIncomingRequestsPage = { emptyList() },
                    searchMembersPage = { _, _, _ -> NexoDiscoverResult(success = true) },
                    searchChannelsPage = { query, _, offset ->
                        requestedPages += query to offset
                        val count = if (offset == 0) 20 else 1
                        (0 until count).map { index ->
                            val channelNumber = offset + index
                            NexoBroadcastChannel(
                                conversationId = "channel-$channelNumber",
                                title = "Channel $channelNumber",
                                subscriberCount = channelNumber.toLong(),
                                isSubscribed = true
                            )
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Public Channels").performClick()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("News")
        composeRule.onNodeWithText("Discover Channels").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("discover-channel-results").performScrollToIndex(20)
        composeRule.onNodeWithText("Load more channels").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("News" to 0, "News" to 20), requestedPages)

        composeRule.onNodeWithTag("discover-member-search").performTextClearance()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Music")
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            "Results are for \"News\". Discover again to apply your updated query."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Load more channels").assertDoesNotExist()

        composeRule.onNodeWithText("Discover Channels").performClick()
        composeRule.waitForIdle()
        assertEquals(
            listOf("News" to 0, "News" to 20, "Music" to 0),
            requestedPages
        )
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
        composeRule.onNodeWithText("Discover People").performClick()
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

    @Test
    fun unifiedAllScopeRunsGlobalDiscoverFromImeAndRoutesResult() {
        var requestedScope: NexoSearchScope? = null
        var openedMarketplace = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DiscoverScreen(
                    initialCategory = NexoSearchScope.ALL.key,
                    showBackButton = true,
                    onOpenMarketplace = { openedMarketplace = true },
                    searchGlobalPage = { query, scope, _ ->
                        requestedScope = scope
                        Result.success(
                            listOf(
                                NexoGlobalSearchResult(
                                    resultType = "marketplace",
                                    resultId = "listing-1",
                                    title = "Mountain Bike $query",
                                    subtitle = "Dhaka • ৳12,000"
                                )
                            )
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Marketplace").assertIsDisplayed()
        composeRule.onNodeWithTag("discover-member-search").performTextInput("Bike")
        composeRule.onNodeWithTag("discover-member-search").performImeAction()
        composeRule.waitForIdle()

        assertEquals(NexoSearchScope.ALL, requestedScope)
        composeRule.onNodeWithText("Mountain Bike Bike").performClick()
        assertTrue(openedMarketplace)
    }
}
