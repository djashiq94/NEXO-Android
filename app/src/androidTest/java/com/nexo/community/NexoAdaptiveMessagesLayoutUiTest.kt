package com.nexo.community

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

    @Test
    fun compactLayoutRestoresInboxAndKeepsConversationStateIsolated() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                var conversationSelected by remember { mutableStateOf(false) }
                var conversationId by remember { mutableStateOf("chat-a") }

                Column {
                    TextButton(onClick = { conversationSelected = false }) {
                        Text("Return to inbox")
                    }
                    TextButton(onClick = {
                        conversationId = "chat-a"
                        conversationSelected = true
                    }) {
                        Text("Open Chat A")
                    }
                    TextButton(onClick = {
                        conversationId = "chat-b"
                        conversationSelected = true
                    }) {
                        Text("Open Chat B")
                    }

                    NexoAdaptiveMessagesLayout(
                        useTwoPane = false,
                        conversationSelected = conversationSelected,
                        conversationStateKey = conversationId,
                        paneGap = 12.dp,
                        inboxContent = {
                            var inboxCount by rememberSaveable { mutableStateOf(0) }
                            Text("Inbox count: $inboxCount")
                            TextButton(onClick = { inboxCount += 1 }) {
                                Text("Increment inbox")
                            }
                        },
                        conversationContent = {
                            var chatCount by rememberSaveable { mutableStateOf(0) }
                            Text("Conversation $conversationId count: $chatCount")
                            TextButton(onClick = { chatCount += 1 }) {
                                Text("Increment conversation")
                            }
                        },
                        emptySelectionContent = { PaneLabel("Choose a conversation") }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Increment inbox").performClick()
        composeRule.onNodeWithText("Inbox count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Open Chat A").performClick()
        composeRule.onNodeWithText("Conversation chat-a count: 0").assertIsDisplayed()
        composeRule.onNodeWithText("Increment conversation").performClick()

        composeRule.onNodeWithText("Open Chat B").performClick()
        composeRule.onNodeWithText("Conversation chat-b count: 0").assertIsDisplayed()
        composeRule.onNodeWithText("Increment conversation").performClick()

        composeRule.onNodeWithText("Return to inbox").performClick()
        composeRule.onNodeWithText("Inbox count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Open Chat A").performClick()
        composeRule.onNodeWithText("Conversation chat-a count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Open Chat B").performClick()
        composeRule.onNodeWithText("Conversation chat-b count: 1").assertIsDisplayed()
    }

    @Test
    fun compactMessagesInboxAndConversationStateRestoreAfterSavedStateRecreation() {
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            NexoTheme(darkMode = false) {
                var conversationSelected by rememberSaveable { mutableStateOf(false) }
                var conversationId by rememberSaveable { mutableStateOf("chat-a") }

                Column {
                    TextButton(onClick = { conversationSelected = false }) {
                        Text("Return to inbox")
                    }
                    TextButton(onClick = {
                        conversationId = "chat-a"
                        conversationSelected = true
                    }) {
                        Text("Open Chat A")
                    }

                    NexoAdaptiveMessagesLayout(
                        useTwoPane = false,
                        conversationSelected = conversationSelected,
                        conversationStateKey = conversationId,
                        paneGap = 12.dp,
                        inboxContent = {
                            var inboxCount by rememberSaveable { mutableStateOf(0) }
                            Text("Restored inbox count: $inboxCount")
                            TextButton(onClick = { inboxCount += 1 }) {
                                Text("Increment restored inbox")
                            }
                        },
                        conversationContent = {
                            var chatCount by rememberSaveable { mutableStateOf(0) }
                            Text("Restored Chat A count: $chatCount")
                            TextButton(onClick = { chatCount += 1 }) {
                                Text("Increment restored Chat A")
                            }
                        },
                        emptySelectionContent = { PaneLabel("Choose a conversation") }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Increment restored inbox").performClick()
        composeRule.onNodeWithText("Open Chat A").performClick()
        composeRule.onNodeWithText("Increment restored Chat A").performClick()
        composeRule.onNodeWithText("Restored Chat A count: 1").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Restored Chat A count: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Return to inbox").performClick()
        composeRule.onNodeWithText("Restored inbox count: 1").assertIsDisplayed()
        composeRule.onNodeWithText("Open Chat A").performClick()
        composeRule.onNodeWithText("Restored Chat A count: 1").assertIsDisplayed()
    }

    @Composable
    private fun PaneLabel(label: String) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            Text(label)
        }
    }
}
