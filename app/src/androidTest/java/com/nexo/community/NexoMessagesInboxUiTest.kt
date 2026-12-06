package com.nexo.community

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoMessagesInboxUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun failedFriendLookupDoesNotBecomeAnEmptyInboxAndCanBeRetried() {
        var friendAttempts = 0
        var conversationAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        friendAttempts += 1
                        if (friendAttempts == 1) {
                            NexoFriendsResult(
                                success = false,
                                error = "Temporary friends lookup error"
                            )
                        } else {
                            NexoFriendsResult(success = true, friends = emptyList())
                        }
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        conversationAttempts += 1
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary friends lookup error").assertIsDisplayed()
        composeRule.onNodeWithText("No conversations yet").assertDoesNotExist()
        assertEquals(0, conversationAttempts)

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No conversations yet").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary friends lookup error").assertDoesNotExist()
        assertEquals(2, friendAttempts)
        assertEquals(1, conversationAttempts)
    }

    @Test
    fun callHistoryFailureCanBeRetriedAndMissedCallIsFilterable() {
        var historyAttempts = 0
        val missedCall = NexoCallHistoryItem(
            call = NexoCallSessionRow(
                id = "call-1",
                conversationId = "conversation-1",
                callType = "audio",
                status = "missed",
                createdAt = "2026-12-06T07:30:00Z",
                initiatedBy = "other-user"
            ),
            participant = NexoCallParticipantRow(
                id = "participant-1",
                callId = "call-1",
                userId = "current-user",
                status = "missed",
                invitedAt = "2026-12-06T07:30:00Z"
            )
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadCallHistoryPage = { _, _ ->
                        historyAttempts += 1
                        if (historyAttempts == 1) {
                            NexoCallHistoryPage(
                                success = false,
                                error = "Temporary call history error"
                            )
                        } else {
                            NexoCallHistoryPage(
                                success = true,
                                items = listOf(missedCall),
                                hasMore = false
                            )
                        }
                    },
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Call history").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary call history error").assertIsDisplayed()
        composeRule.onNodeWithText("No missed calls yet.").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Conversation").assertIsDisplayed()
        composeRule.onNodeWithText("Missed call · Audio").assertIsDisplayed()
        assertEquals(2, historyAttempts)

        composeRule.onNodeWithText("Missed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Missed call · Audio").assertIsDisplayed()
    }

    @Test
    fun missedCallRequestOpensHistoryDialog() {
        var handled = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    openCallHistoryRequested = true,
                    onCallHistoryRequestHandled = { handled += 1 },
                    onOpenConversation = {},
                    loadCallHistoryPage = { _, _ ->
                        NexoCallHistoryPage(success = true, items = emptyList())
                    },
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Call history").assertIsDisplayed()
        composeRule.onNodeWithText("Your recent calls will appear here.").assertIsDisplayed()
        assertEquals(1, handled)
    }
}
