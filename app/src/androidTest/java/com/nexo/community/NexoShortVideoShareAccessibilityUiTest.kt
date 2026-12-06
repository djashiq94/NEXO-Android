package com.nexo.community

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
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
class NexoShortVideoShareAccessibilityUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shareDestinationUsesRadioButtonRoleAndInvokesSelection() {
        var selected = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoShareConversationOption(
                    title = "Design team",
                    subtitle = "Group conversation",
                    selected = false,
                    enabled = true,
                    onSelect = { selected++ }
                )
            }
        }

        val option = composeRule.onNodeWithText("Design team")
        option.assertIsDisplayed()
        option.assertHasClickAction()
        option.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        )
        option.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Selected, false)
        )
        option.performClick()

        assertEquals(1, selected)
    }

    @Test
    fun selectedShareDestinationExposesSelectionAndDisabledState() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoShareConversationOption(
                    title = "Project group",
                    subtitle = "Group conversation",
                    selected = true,
                    enabled = false,
                    onSelect = {}
                )
            }
        }

        val option = composeRule.onNodeWithText("Project group")
        option.assertIsDisplayed()
        option.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        )
        option.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
        )
        option.assertIsNotEnabled()
    }
}
