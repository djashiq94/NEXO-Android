package com.nexo.community

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoStickerPickerUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectedStickerPackIsExposedAndUpdatesAfterSelection() {
        var selectedPack by mutableStateOf("All")

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                Column {
                    listOf("All", "Faces", "Reactions").forEach { pack ->
                        NexoStickerPackAction(
                            pack = pack,
                            selected = selectedPack == pack,
                            enabled = true,
                            onClick = { selectedPack = pack }
                        )
                    }
                }
            }
        }

        val allPack = composeRule.onNodeWithText("All")
        val facesPack = composeRule.onNodeWithText("Faces")
        allPack.assertIsDisplayed()
        facesPack.assertIsDisplayed()
        allPack.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
        )
        facesPack.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Selected, false)
        )

        facesPack.performClick()
        composeRule.waitForIdle()

        assertEquals("Faces", selectedPack)
        allPack.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Selected, false)
        )
        facesPack.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)
        )
    }
}
