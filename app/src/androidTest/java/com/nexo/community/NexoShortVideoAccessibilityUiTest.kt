package com.nexo.community

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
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
class NexoShortVideoAccessibilityUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun creatorProfileActionExposesButtonRoleAndInvokesProfileCallback() {
        var opens = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoAuthorAction(
                    authorName = "Reels creator",
                    onOpenProfile = { opens++ }
                )
            }
        }

        val creatorAction = composeRule.onNodeWithText("Reels creator")
        creatorAction.assertIsDisplayed()
        creatorAction.assertHasClickAction()
        creatorAction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        creatorAction.performClick()

        assertEquals(1, opens)
    }

    @Test
    fun blankCreatorNameUsesAccessibleFallbackLabelAndAction() {
        var opens = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoAuthorAction(
                    authorName = " ",
                    onOpenProfile = { opens++ }
                )
            }
        }

        val fallbackAction = composeRule.onNodeWithText("NEXO member")
        fallbackAction.assertIsDisplayed()
        fallbackAction.assertHasClickAction()
        fallbackAction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        fallbackAction.performClick()

        assertEquals(1, opens)
    }
}
