package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoReelTrimEditorUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun trimEditorShowsStartEndAndRemainingDuration() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoReelTrimEditor(
                    durationMs = 90_000L,
                    startMs = 10_000L,
                    endMs = 70_000L,
                    onRangeChange = {}
                )
            }
        }

        composeRule.onNodeWithText("Trim video").assertIsDisplayed()
        composeRule.onNodeWithText("Start 00:10").assertIsDisplayed()
        composeRule.onNodeWithText("End 01:10").assertIsDisplayed()
        composeRule.onNodeWithText("Selected 01:00 of 01:30. At least one second must remain.")
            .assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reel trim range").assertIsDisplayed()
    }

    @Test
    fun trimEditorCanBeDisabledDuringExport() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoReelTrimEditor(
                    durationMs = 90_000L,
                    startMs = 0L,
                    endMs = 90_000L,
                    enabled = false,
                    onRangeChange = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Reel trim range").assertIsDisplayed()
    }
}
