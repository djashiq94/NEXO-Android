package com.nexo.community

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
class NexoShortVideoPaginationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun paginationFailureShowsRetryAndInvokesTheSamePageRetryCallback() {
        var retryCount = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoPaginationStatus(
                    loadMoreError = "Older Reels could not be loaded.",
                    isLoadingMore = false,
                    onRetry = { retryCount++ }
                )
            }
        }

        composeRule.onNodeWithText("Older Reels could not be loaded.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertIsDisplayed().performClick()

        assertEquals(1, retryCount)
    }

    @Test
    fun paginationLoadingUsesSharedLoadingMessage() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoPaginationStatus(
                    loadMoreError = null,
                    isLoadingMore = true,
                    onRetry = {}
                )
            }
        }

        composeRule.onNodeWithText("Loading more videos…").assertIsDisplayed()
    }
}
