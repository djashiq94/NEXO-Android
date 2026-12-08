package com.nexo.community

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoAdaptiveMessagesLayoutUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun wideLayoutKeepsInboxAndSelectedConversationVisibleTogether() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAdaptiveMessagesLayout(
                    useTwoPane = true,
                    conversationSelected = true,
                    paneGap = 12.dp,
                    inboxContent = { PaneLabel("Inbox pane") },
                    conversationContent = { PaneLabel("Chat pane") },
                    emptySelectionContent = { PaneLabel("Choose a conversation") }
                )
            }
        }

        composeRule.onNodeWithText("Inbox pane").assertIsDisplayed()
        composeRule.onNodeWithText("Chat pane").assertIsDisplayed()
        composeRule.onNodeWithText("Choose a conversation").assertDoesNotExist()
    }

    @Test
    fun wideLayoutShowsSelectionPromptBesideInboxBeforeOpeningConversation() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAdaptiveMessagesLayout(
                    useTwoPane = true,
                    conversationSelected = false,
                    paneGap = 12.dp,
                    inboxContent = { PaneLabel("Inbox pane") },
                    conversationContent = { PaneLabel("Chat pane") },
                    emptySelectionContent = { PaneLabel("Choose a conversation") }
                )
            }
        }

        composeRule.onNodeWithText("Inbox pane").assertIsDisplayed()
        composeRule.onNodeWithText("Choose a conversation").assertIsDisplayed()
        composeRule.onNodeWithText("Chat pane").assertDoesNotExist()
    }

    @Test
    fun compactLayoutShowsOnlySelectedConversation() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAdaptiveMessagesLayout(
                    useTwoPane = false,
                    conversationSelected = true,
                    paneGap = 12.dp,
                    inboxContent = { PaneLabel("Inbox pane") },
                    conversationContent = { PaneLabel("Chat pane") },
                    emptySelectionContent = { PaneLabel("Choose a conversation") }
                )
            }
        }

        composeRule.onNodeWithText("Chat pane").assertIsDisplayed()
        composeRule.onNodeWithText("Inbox pane").assertDoesNotExist()
        composeRule.onNodeWithText("Choose a conversation").assertDoesNotExist()
    }

    @Test
    fun compactLayoutShowsOnlyInboxWhenNoConversationIsSelected() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoAdaptiveMessagesLayout(
                    useTwoPane = false,
                    conversationSelected = false,
                    paneGap = 12.dp,
                    inboxContent = { PaneLabel("Inbox pane") },
                    conversationContent = { PaneLabel("Chat pane") },
                    emptySelectionContent = { PaneLabel("Choose a conversation") }
                )
            }
        }

        composeRule.onNodeWithText("Inbox pane").assertIsDisplayed()
        composeRule.onNodeWithText("Chat pane").assertDoesNotExist()
        composeRule.onNodeWithText("Choose a conversation").assertDoesNotExist()
    }

    @Composable
    private fun PaneLabel(label: String) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            Text(label)
        }
    }
}
