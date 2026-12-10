package com.nexo.community

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoNavigationStateUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectedRootDestinationRestoresAfterSavedStateRecreation() {
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            NexoTheme(darkMode = false) {
                var selected by rememberNexoSelectedTab()
                Column {
                    Text("Current destination: ${selected.label}")
                    TextButton(onClick = { selected = NexoTab.Messages }) {
                        Text("Open Messages")
                    }
                    TextButton(onClick = { selected = NexoTab.Profile }) {
                        Text("Open Profile")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Open Messages").performClick()
        composeRule.onNodeWithText("Current destination: Messages").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Current destination: Messages").assertIsDisplayed()
    }

    @Test
    fun tabLocalSaveableStateReturnsAfterSwitchingDestinationsWithoutCrossingAccounts() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                var selected by rememberNexoSelectedTab()
                var accountId by remember { mutableStateOf("account-a") }

                Column {
                    TextButton(onClick = { selected = NexoTab.Home }) {
                        Text("Go Home")
                    }
                    TextButton(onClick = { selected = NexoTab.Friends }) {
                        Text("Go Friends")
                    }
                    TextButton(onClick = { selected = NexoTab.Messages }) {
                        Text("Go Messages")
                    }
                    TextButton(onClick = { accountId = "account-b" }) {
                        Text("Switch account")
                    }

                    NexoAccountTabContent(
                        accountId = accountId,
                        tab = selected
                    ) {
                        if (selected == NexoTab.Messages) {
                            var messagesCounter by rememberSaveable { mutableStateOf(0) }
                            Text("Messages saved count: $messagesCounter")
                            TextButton(onClick = { messagesCounter += 1 }) {
                                Text("Increment Messages")
                            }
                        } else {
                            var counter by rememberSaveable { mutableStateOf(0) }
                            Text("${selected.label} saved count: $counter")
                            TextButton(onClick = { counter += 1 }) {
                                Text("Increment ${selected.label}")
                            }
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Increment Home").performClick()
        composeRule.onNodeWithText("Increment Home").performClick()
        composeRule.onNodeWithText("Home saved count: 2").assertIsDisplayed()

        composeRule.onNodeWithText("Go Friends").performClick()
        composeRule.onNodeWithText("Friends saved count: 0").assertIsDisplayed()
        composeRule.onNodeWithText("Increment Friends").performClick()
        composeRule.onNodeWithText("Friends saved count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Go Home").performClick()
        composeRule.onNodeWithText("Home saved count: 2").assertIsDisplayed()

        composeRule.onNodeWithText("Go Friends").performClick()
        composeRule.onNodeWithText("Friends saved count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Go Messages").performClick()
        composeRule.onNodeWithText("Messages saved count: 0").assertIsDisplayed()
        composeRule.onNodeWithText("Increment Messages").performClick()
        composeRule.onNodeWithText("Messages saved count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Go Home").performClick()
        composeRule.onNodeWithText("Home saved count: 2").assertIsDisplayed()
        composeRule.onNodeWithText("Go Messages").performClick()
        composeRule.onNodeWithText("Messages saved count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Switch account").performClick()
        composeRule.onNodeWithText("Go Friends").performClick()
        composeRule.onNodeWithText("Friends saved count: 0").assertIsDisplayed()
        composeRule.onNodeWithText("Increment Friends").performClick()
        composeRule.onNodeWithText("Friends saved count: 1").assertIsDisplayed()

        composeRule.onNodeWithText("Go Home").performClick()
        composeRule.onNodeWithText("Home saved count: 0").assertIsDisplayed()
        composeRule.onNodeWithText("Go Messages").performClick()
        composeRule.onNodeWithText("Messages saved count: 0").assertIsDisplayed()
    }

    @Test
    fun accountScopedTabStateRestoresWhenOwnerKeyIsSavedAcrossProcessRecreation() {
        val restorationTester = StateRestorationTester(composeRule)

        restorationTester.setContent {
            NexoTheme(darkMode = false) {
                var selected by rememberNexoSelectedTab()
                var accountId by rememberSaveable { mutableStateOf("account-a") }

                Column {
                    Text("Active owner: $accountId")
                    NexoAccountTabContent(
                        accountId = accountId,
                        tab = selected
                    ) {
                        var counter by rememberSaveable { mutableStateOf(0) }
                        Text("Restored owner tab count: $counter")
                        TextButton(onClick = { counter += 1 }) {
                            Text("Increase restored count")
                        }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Increase restored count").performClick()
        composeRule.onNodeWithText("Restored owner tab count: 1").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithText("Active owner: account-a").assertIsDisplayed()
        composeRule.onNodeWithText("Restored owner tab count: 1").assertIsDisplayed()
    }

    @Test
    fun navigationDestinationLabelsRemainStable() {
        assertEquals("Home", NexoTab.Home.label)
        assertEquals("Friends", NexoTab.Friends.label)
        assertEquals("Reels", NexoTab.Videos.label)
        assertEquals("Groups", NexoTab.Groups.label)
        assertEquals("Profile", NexoTab.Profile.label)
        assertEquals("Messages", NexoTab.Messages.label)
    }
}
