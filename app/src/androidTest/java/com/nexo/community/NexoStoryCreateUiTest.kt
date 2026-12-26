package com.nexo.community

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodes
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoStoryCreateUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun storyCreatorDisablesPublishAndAnnouncesProgressWhileSubmitting() {
        val submissionGate = CompletableDeferred<Unit>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryCreateDialog(
                    onDismiss = {},
                    onSubmit = { _, _, _, _, _ -> submissionGate.await() }
                )
            }
        }

        composeRule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("A test Story")
        composeRule.onNodeWithText("Share story").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Share story").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Publishing story").assertIsDisplayed()

        submissionGate.complete(Unit)
        composeRule.waitForIdle()
    }

    @Test
    fun storyPublishFailureIsAnnouncedAndCanBeRetriedWithoutLosingDraft() {
        var submitAttempts = 0
        var dismissCount = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryCreateDialog(
                    onDismiss = { dismissCount++ },
                    onSubmit = { _, caption, _, _, _ ->
                        assertEquals("A test Story", caption)
                        submitAttempts++
                        if (submitAttempts == 1) {
                            throw IllegalStateException("Temporary Story publish error.")
                        }
                    }
                )
            }
        }

        composeRule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("A test Story")
        composeRule.onNodeWithText("Share story").performClick()
        composeRule.waitForIdle()

        val error = composeRule.onNodeWithText("Temporary Story publish error.")
        error.assertIsDisplayed()
        error.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.LiveRegion,
                LiveRegionMode.Polite
            )
        )
        composeRule.onNodeWithText("A test Story").assertIsDisplayed()
        composeRule.onNodeWithText("Share story").assertIsEnabled()

        composeRule.onNodeWithText("Share story").performClick()
        composeRule.waitForIdle()

        assertEquals(2, submitAttempts)
        assertEquals(1, dismissCount)
    }

    @Test
    fun cancelledStorySubmitClearsSavingAndAllowsRetry() {
        var submitAttempts = 0
        var dismissCount = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryCreateDialog(
                    onDismiss = { dismissCount++ },
                    onSubmit = { _, _, _, _, _ ->
                        submitAttempts++
                        if (submitAttempts == 1) {
                            throw CancellationException("Test cancellation")
                        }
                    }
                )
            }
        }

        composeRule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("A short update")
        composeRule.onNodeWithText("Share story").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Story could not be shared.").assertDoesNotExist()
        composeRule.onNodeWithText("Share story").assertIsDisplayed()
        composeRule.onNodeWithText("Share story").assertIsEnabled()

        composeRule.onNodeWithText("Share story").performClick()
        composeRule.waitForIdle()

        assertEquals(2, submitAttempts)
        assertEquals(1, dismissCount)
    }
}
