package com.nexo.community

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
class NexoGroupsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun revokeInvitationActionRequestsConfirmationInsteadOfRevokingImmediately() {
        var confirmationRequests = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoGroupInvitationRevokeActionButton(
                    enabled = true,
                    onRequestConfirmation = { confirmationRequests++ }
                )
            }
        }

        composeRule.onNodeWithText("Revoke").performClick()
        composeRule.runOnIdle {
            assertEquals(1, confirmationRequests)
        }
    }

    @Test
    fun revokeInvitationActionIsDisabledWhileAnotherGroupActionRuns() {
        var confirmationRequests = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoGroupInvitationRevokeActionButton(
                    enabled = false,
                    onRequestConfirmation = { confirmationRequests++ }
                )
            }
        }

        composeRule.onNodeWithText("Revoke").assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(0, confirmationRequests)
        }
    }

    @Test
    fun removeMemberActionRequestsConfirmation() {
        var confirmationRequests = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoGroupMemberRemoveActionButton(
                    enabled = true,
                    onRequestConfirmation = { confirmationRequests++ }
                )
            }
        }

        composeRule.onNodeWithText("Remove").performClick()
        composeRule.runOnIdle {
            assertEquals(1, confirmationRequests)
        }
    }

    @Test
    fun removeMemberActionIsDisabledWhileAnotherGroupActionRuns() {
        var confirmationRequests = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoGroupMemberRemoveActionButton(
                    enabled = false,
                    onRequestConfirmation = { confirmationRequests++ }
                )
            }
        }

        composeRule.onNodeWithText("Remove").assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(0, confirmationRequests)
        }
    }
}
