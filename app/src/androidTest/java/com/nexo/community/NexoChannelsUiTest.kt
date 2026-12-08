package com.nexo.community

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoChannelsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun channelCreationFailureIsShownInsideDialogAndCanBeRetried() {
        var createAttempts = 0
        var openedChannelId: String? = null
        var openedChannelTitle: String? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                ChannelsScreen(
                    onOpenChannel = { id, title ->
                        openedChannelId = id
                        openedChannelTitle = title
                    },
                    loadChannels = { emptyList() },
                    createChannel = { _, _ ->
                        createAttempts++
                        if (createAttempts == 1) {
                            throw IllegalStateException("Temporary channel creation error.")
                        }
                        "created-channel-id"
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create").performClick()
        composeRule.onNodeWithText("Create a public channel").assertIsDisplayed()
        composeRule.onNodeWithText("Channel name").performTextInput("NEXO News")
        composeRule.onNodeWithText("Create channel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary channel creation error.").assertIsDisplayed()
        composeRule.onNodeWithText("Create a public channel").assertIsDisplayed()

        composeRule.onNodeWithText("Create channel").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create a public channel").assertDoesNotExist()
        assertEquals(2, createAttempts)
        assertEquals("created-channel-id", openedChannelId)
        assertEquals("NEXO News", openedChannelTitle)
    }

    @Test
    fun publisherRemoveActionRequestsConfirmationInsteadOfDemotingImmediately() {
        var removeRequested = 0
        var promoteRequested = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoChannelPublisherActionButton(
                    isPublisher = true,
                    enabled = true,
                    onRemovePublisher = { removeRequested += 1 },
                    onPromote = { promoteRequested += 1 }
                )
            }
        }

        composeRule.onNodeWithText("Remove").performClick()
        composeRule.runOnIdle {
            assertEquals(1, removeRequested)
            assertEquals(0, promoteRequested)
        }
    }

    @Test
    fun subscriberPromoteActionRemainsImmediate() {
        var removeRequested = 0
        var promoteRequested = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoChannelPublisherActionButton(
                    isPublisher = false,
                    enabled = true,
                    onRemovePublisher = { removeRequested += 1 },
                    onPromote = { promoteRequested += 1 }
                )
            }
        }

        composeRule.onNodeWithText("Promote").performClick()
        composeRule.runOnIdle {
            assertEquals(0, removeRequested)
            assertEquals(1, promoteRequested)
        }
    }

    @Test
    fun publisherActionsAreDisabledWhileAnotherChangeIsRunning() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                Row {
                    NexoChannelPublisherActionButton(
                        isPublisher = true,
                        enabled = false,
                        onRemovePublisher = {},
                        onPromote = {}
                    )
                    NexoChannelPublisherActionButton(
                        isPublisher = false,
                        enabled = false,
                        onRemovePublisher = {},
                        onPromote = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Remove").assertIsNotEnabled()
        composeRule.onNodeWithText("Promote").assertIsNotEnabled()
    }
}
