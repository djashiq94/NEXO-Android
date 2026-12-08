package com.nexo.community

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
                var selected by rememberSaveable { mutableStateOf(NexoTab.Home) }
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
    fun navigationDestinationLabelsRemainStable() {
        assertEquals("Home", NexoTab.Home.label)
        assertEquals("Friends", NexoTab.Friends.label)
        assertEquals("Reels", NexoTab.Videos.label)
        assertEquals("Groups", NexoTab.Groups.label)
        assertEquals("Profile", NexoTab.Profile.label)
        assertEquals("Messages", NexoTab.Messages.label)
    }
}
