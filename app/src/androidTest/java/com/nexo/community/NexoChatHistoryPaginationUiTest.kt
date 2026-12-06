package com.nexo.community

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoChatHistoryPaginationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun olderPageFailureDisplaysRetryAndInvokesTheSameLoadAction() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoChatHistoryPaginationStatus(
                    olderMessagesLoadError = "Older messages could not be loaded.",
                    hasOlderMessages = true,
                    isLoadingOlderMessages = false,
                    onLoadOlder = { attempts++ }
                )
            }
        }

        composeRule.onNodeWithText("Older messages could not be loaded.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Load older messages").assertDoesNotExist()
        composeRule.onNodeWithText("Try again").performClick()

        assertEquals(1, attempts)
    }

    @Test
    fun olderPageLoadingDisablesTheLoadActionAndShowsProgressText() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoChatHistoryPaginationStatus(
                    olderMessagesLoadError = null,
                    hasOlderMessages = true,
                    isLoadingOlderMessages = true,
                    onLoadOlder = { attempts++ }
                )
            }
        }

        composeRule.onNodeWithText("Loading older messages…").assertIsDisplayed()
        composeRule.onNodeWithText("Loading older messages…").assertIsNotEnabled()
        assertEquals(0, attempts)
    }
}
