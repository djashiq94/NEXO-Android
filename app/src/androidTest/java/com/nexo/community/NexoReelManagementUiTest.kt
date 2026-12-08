package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isEditable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoReelManagementUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun editDialogReturnsUpdatedCaptionAndAudience() {
        var savedCaption = ""
        var savedAudience = ""

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoReelEditDialog(
                    postId = "reel-post",
                    initialCaption = "Original caption",
                    initialVisibility = "friends",
                    isSaving = false,
                    errorMessage = null,
                    onDismiss = {},
                    onSave = { caption, audience ->
                        savedCaption = caption
                        savedAudience = audience
                    }
                )
            }
        }

        composeRule.onNode(isEditable()).performTextClearance()
        composeRule.onNode(isEditable()).performTextInput("Updated caption")
        composeRule.onNodeWithText("Audience: Friends").performClick()
        composeRule.onNodeWithText("Public").performClick()
        composeRule.onNodeWithText("Save changes").performClick()

        composeRule.runOnIdle {
            assertEquals("Updated caption", savedCaption)
            assertEquals("public", savedAudience)
        }
    }

    @Test
    fun editDialogDisablesChangesWhileSavingAndShowsErrorForRetry() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoReelEditDialog(
                    postId = "reel-post",
                    initialCaption = "Existing caption",
                    initialVisibility = "friends",
                    isSaving = true,
                    errorMessage = "A previous save could not be completed.",
                    onDismiss = {},
                    onSave = { _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Edit Reel").assertIsDisplayed()
        composeRule.onNodeWithText("A previous save could not be completed.")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite
                )
            )
        composeRule.onNodeWithText("Saving…").assertIsNotEnabled()
        composeRule.onNodeWithText("Existing caption").assertIsNotEnabled()
        composeRule.onNodeWithText("Audience: Friends").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun deleteDialogRequiresExplicitConfirmationAndDisablesWhileDeleting() {
        var confirmed = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoReelDeleteDialog(
                    isDeleting = false,
                    errorMessage = "The last deletion attempt failed.",
                    onDismiss = {},
                    onConfirm = { confirmed++ }
                )
            }
        }

        composeRule.onNodeWithText("Delete Reel?").assertIsDisplayed()
        composeRule.onNodeWithText("The last deletion attempt failed.")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite
                )
            )
        composeRule.onNodeWithText("Delete Reel").performClick()
        assertEquals(1, confirmed)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoReelDeleteDialog(
                    isDeleting = true,
                    errorMessage = null,
                    onDismiss = {},
                    onConfirm = {}
                )
            }
        }
        composeRule.onNodeWithText("Deleting…").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").assertIsNotEnabled()
    }
}
