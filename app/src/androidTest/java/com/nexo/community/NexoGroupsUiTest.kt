package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
    fun groupSearchFiltersLoadedGroupsByTitleAndDescription() {
        val groups = listOf(
            NexoGroupSummary(
                conversation = NexoGroupConversation(
                    id = "group-study",
                    conversationType = "group",
                    title = "NEXO Study",
                    description = "Weekly academic reading",
                    createdAt = "2026-12-01T10:00:00Z"
                ),
                memberCount = 4,
                myRole = "member"
            ),
            NexoGroupSummary(
                conversation = NexoGroupConversation(
                    id = "group-cycling",
                    conversationType = "group",
                    title = "NEXO Community",
                    description = "Weekend cycling club",
                    createdAt = "2026-12-02T10:00:00Z"
                ),
                memberCount = 8,
                myRole = "admin"
            )
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                GroupsScreen(
                    onOpenGroup = { _, _ -> },
                    loadGroups = { groups },
                    loadInvitations = { emptyList() }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("NEXO Study").assertIsDisplayed()
        composeRule.onNodeWithText("NEXO Community").assertIsDisplayed()

        composeRule.onNodeWithTag("groups-search").performTextInput("cycling")

        composeRule.onNodeWithText("NEXO Community").assertIsDisplayed()
        composeRule.onNodeWithText("Weekend cycling club").assertIsDisplayed()
        composeRule.onNodeWithText("NEXO Study").assertDoesNotExist()
    }

    @Test
    fun groupSearchShowsSpecificEmptyStateWhenNoJoinedGroupMatches() {
        val group = NexoGroupSummary(
            conversation = NexoGroupConversation(
                id = "group-study",
                conversationType = "group",
                title = "NEXO Study",
                description = "Weekly academic reading",
                createdAt = "2026-12-01T10:00:00Z"
            ),
            memberCount = 4,
            myRole = "member"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                GroupsScreen(
                    onOpenGroup = { _, _ -> },
                    loadGroups = { listOf(group) },
                    loadInvitations = { emptyList() }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("groups-search").performTextInput("unmatched query")

        composeRule.onNodeWithText("No matching groups").assertIsDisplayed()
        composeRule.onNodeWithText("No groups yet").assertDoesNotExist()
        composeRule.onNodeWithText("NEXO Study").assertDoesNotExist()
    }

    @Test
    fun groupsRemainVisibleWhenInvitationReadFailsAndCanRetry() {
        val group = NexoGroupSummary(
            conversation = NexoGroupConversation(
                id = "group-1",
                conversationType = "group",
                title = "NEXO Study",
                createdAt = "2026-12-01T10:00:00Z"
            ),
            memberCount = 4,
            myRole = "member"
        )
        val invitation = NexoGroupInvitation(
            invitationId = "invitation-1",
            conversationId = "group-2",
            groupTitle = "NEXO Cycling",
            invitedBy = "member-2",
            createdAt = "2026-12-01T11:00:00Z"
        )
        var invitationAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                GroupsScreen(
                    onOpenGroup = { _, _ -> },
                    loadGroups = { listOf(group) },
                    loadInvitations = {
                        invitationAttempts++
                        if (invitationAttempts == 1) {
                            throw IllegalStateException("Invitations are temporarily unavailable.")
                        }
                        listOf(invitation)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("NEXO Study").assertIsDisplayed()
        composeRule.onNodeWithText("No groups yet").assertDoesNotExist()

        composeRule.onNodeWithText("Invitations (1)").performClick()
        composeRule.onNodeWithText("Invitations are temporarily unavailable.").assertIsDisplayed()
        composeRule.onNodeWithText("No pending invitations").assertDoesNotExist()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("NEXO Cycling").assertIsDisplayed()
        composeRule.onNodeWithText("Invitations are temporarily unavailable.").assertDoesNotExist()
        assertEquals(2, invitationAttempts)
    }

    @Test
    fun invitationsRemainVisibleWhenGroupReadFailsAndCanRetry() {
        val group = NexoGroupSummary(
            conversation = NexoGroupConversation(
                id = "group-1",
                conversationType = "group",
                title = "NEXO Study",
                createdAt = "2026-12-01T10:00:00Z"
            ),
            memberCount = 4,
            myRole = "member"
        )
        val invitation = NexoGroupInvitation(
            invitationId = "invitation-1",
            conversationId = "group-2",
            groupTitle = "NEXO Cycling",
            invitedBy = "member-2",
            createdAt = "2026-12-01T11:00:00Z"
        )
        var groupAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                GroupsScreen(
                    onOpenGroup = { _, _ -> },
                    loadGroups = {
                        groupAttempts++
                        if (groupAttempts == 1) {
                            throw IllegalStateException("Groups are temporarily unavailable.")
                        }
                        listOf(group)
                    },
                    loadInvitations = { listOf(invitation) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Groups are temporarily unavailable.").assertIsDisplayed()
        composeRule.onNodeWithText("No groups yet").assertDoesNotExist()

        composeRule.onNodeWithText("Invitations (1)").performClick()
        composeRule.onNodeWithText("NEXO Cycling").assertIsDisplayed()

        composeRule.onNodeWithText("My groups (0)").performClick()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("NEXO Study").assertIsDisplayed()
        composeRule.onNodeWithText("Groups are temporarily unavailable.").assertDoesNotExist()
        assertEquals(2, groupAttempts)
    }

    @Test
    fun groupCreationFailureIsShownInsideDialogAndCanBeRetried() {
        var createAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                GroupsScreen(
                    onOpenGroup = { _, _ -> },
                    loadGroups = { emptyList() },
                    loadInvitations = { emptyList() },
                    createGroup = { _, _ ->
                        createAttempts++
                        if (createAttempts == 1) {
                            throw IllegalStateException("Temporary group creation error.")
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create").performClick()
        composeRule.onNodeWithText("Create a group").assertIsDisplayed()
        composeRule.onNodeWithText("Group name").performTextInput("NEXO Study")
        composeRule.onNodeWithText("Create group").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary group creation error.").assertIsDisplayed()
        composeRule.onNodeWithText("Create a group").assertIsDisplayed()

        composeRule.onNodeWithText("Create group").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create a group").assertDoesNotExist()
        assertEquals(2, createAttempts)
    }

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
