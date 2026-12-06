package com.nexo.community

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
}
