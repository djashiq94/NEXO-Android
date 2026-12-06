package com.nexo.community

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertDoesNotExist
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
class NexoMessagingPrivacyUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loadsMessageAudiencePreferenceAndSavesNewChoice() {
        var savedSetting: String? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagingReadReceiptPrivacySection(
                    loadReadReceiptPreference = {
                        NexoMessagingResult(success = true, data = true)
                    },
                    updateReadReceiptPreference = {
                        NexoMessagingResult(success = true, data = true)
                    },
                    loadMessagingPrivacy = {
                        NexoMessagingResult(success = true, data = "friends_only")
                    },
                    updateMessagingPrivacy = { setting ->
                        savedSetting = setting
                        NexoMessagingResult(success = true, data = true)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Who can message you?").assertIsDisplayed()
        composeRule.onNodeWithText("Friends only").assertIsDisplayed()
        val everyoneOption = composeRule.onNodeWithText("Everyone")
        everyoneOption.assertHasClickAction()
        everyoneOption.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        )
        composeRule.onNodeWithText(
            "Friends can message directly; others must send a message request."
        ).assertIsDisplayed()

        composeRule.onNodeWithText("Everyone").performClick()
        composeRule.waitForIdle()

        assertEquals("everyone", savedSetting)
        composeRule.onNodeWithText("Read receipts").assertIsDisplayed()
    }

    @Test
    fun failedMessageAudienceSaveRestoresSelectionAndCanBeRetried() {
        var attempts = 0
        val savedSettings = mutableListOf<String>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagingReadReceiptPrivacySection(
                    loadReadReceiptPreference = {
                        NexoMessagingResult(success = true, data = true)
                    },
                    updateReadReceiptPreference = {
                        NexoMessagingResult(success = true, data = true)
                    },
                    loadMessagingPrivacy = {
                        NexoMessagingResult(success = true, data = "friends_only")
                    },
                    updateMessagingPrivacy = { setting ->
                        attempts += 1
                        savedSettings += setting
                        if (attempts == 1) {
                            NexoMessagingResult(
                                success = false,
                                error = "Temporary privacy save error"
                            )
                        } else {
                            NexoMessagingResult(success = true, data = true)
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Nobody").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary privacy save error").assertIsDisplayed()
        composeRule.onNodeWithText("Nobody").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary privacy save error").assertDoesNotExist()
        assertEquals(2, attempts)
        assertEquals(listOf("nobody", "nobody"), savedSettings)
    }

    @Test
    fun failedMessageAudienceLoadCanBeRetried() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagingReadReceiptPrivacySection(
                    loadReadReceiptPreference = {
                        NexoMessagingResult(success = true, data = true)
                    },
                    updateReadReceiptPreference = {
                        NexoMessagingResult(success = true, data = true)
                    },
                    loadMessagingPrivacy = {
                        attempts += 1
                        if (attempts == 1) {
                            NexoMessagingResult(
                                success = false,
                                error = "Temporary privacy load error"
                            )
                        } else {
                            NexoMessagingResult(success = true, data = "nobody")
                        }
                    },
                    updateMessagingPrivacy = {
                        NexoMessagingResult(success = true, data = true)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary privacy load error").assertIsDisplayed()
        composeRule.onNodeWithText("Nobody").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Nobody").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary privacy load error").assertDoesNotExist()
        assertEquals(2, attempts)
    }
}
