package com.nexo.community

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoMessagesInboxUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun conversationSearchFiltersLoadedRowsByNameAndRecentMessage() {
        val conversations = listOf(
            NexoConversationSummary(
                conversationId = "search-a",
                conversationType = "direct",
                otherUserName = "Amina Rahman",
                lastMessage = "Ready for the meeting?"
            ),
            NexoConversationSummary(
                conversationId = "search-b",
                conversationType = "direct",
                otherUserName = "Rafi Hasan",
                lastMessage = "Please send the document"
            )
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = { NexoFriendsResult(success = true, friends = emptyList()) },
                    loadUnreadCountsPage = { NexoMessagingResult(success = true, data = emptyList()) },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = conversations)
                    },
                    loadRequestsPage = { NexoMessagingResult(success = true, data = emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("messages-search").performTextInput("DOCUMENT")
        composeRule.onNodeWithText("Rafi Hasan").assertIsDisplayed()
        composeRule.onNodeWithText("Amina Rahman").assertDoesNotExist()
        composeRule.onNodeWithText("1 unread messages").assertDoesNotExist()
    }

    @Test
    fun inboxSearchKeepsLoadMoreAvailableAndAddsNextPageMatches() {
        val firstPage = (1..30).map { index ->
            NexoConversationSummary(
                conversationId = "page-$index",
                conversationType = "direct",
                otherUserName = "Member $index",
                lastMessage = "Message $index"
            )
        }
        var requestedOffsets = emptyList<Int>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = { NexoFriendsResult(success = true, friends = emptyList()) },
                    loadUnreadCountsPage = { NexoMessagingResult(success = true, data = emptyList()) },
                    loadConversationsPage = { _, _, _, offset, _ ->
                        requestedOffsets = requestedOffsets + offset
                        NexoMessagingResult(
                            success = true,
                            data = if (offset == 0) firstPage else listOf(
                                NexoConversationSummary(
                                    conversationId = "page-31",
                                    conversationType = "direct",
                                    otherUserName = "Amina Rahman",
                                    lastMessage = "Found on page two"
                                )
                            )
                        )
                    },
                    loadRequestsPage = { NexoMessagingResult(success = true, data = emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("messages-search").performTextInput("Amina")
        composeRule.onNodeWithText("No loaded conversations match").assertIsDisplayed()
        composeRule.onNodeWithText("Load more conversations").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Amina Rahman").assertIsDisplayed()
        composeRule.onNodeWithText("No loaded conversations match").assertDoesNotExist()
        assertEquals(listOf(0, 30), requestedOffsets)
    }

    @Test
    fun conversationRowAnnouncesUnreadCountAndReadState() {
        val unreadConversation = NexoConversationSummary(
            conversationId = "conversation-unread-a11y",
            conversationType = "direct",
            otherUserId = "member-unread",
            otherUserName = "Unread teammate",
            lastMessage = "Please review this",
            unreadCount = 4
        )
        val readConversation = NexoConversationSummary(
            conversationId = "conversation-read-a11y",
            conversationType = "direct",
            otherUserId = "member-read",
            otherUserName = "Read teammate",
            lastMessage = "Thanks",
            unreadCount = 0
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = { NexoFriendsResult(success = true, friends = emptyList()) },
                    loadUnreadCountsPage = { NexoMessagingResult(success = true, data = emptyList()) },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = listOf(unreadConversation, readConversation))
                    },
                    loadRequestsPage = { NexoMessagingResult(success = true, data = emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Unread teammate").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "4 unread messages")
        )
        composeRule.onNodeWithText("Read teammate").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "No unread messages")
        )
    }

    @Test
    fun conversationRowExposesLabelledButtonAction() {
        var openedConversation: NexoConversationSummary? = null
        val conversation = NexoConversationSummary(
            conversationId = "conversation-a11y",
            conversationType = "direct",
            otherUserId = "member-a11y",
            otherUserName = "NEXO teammate",
            lastMessage = "See you soon"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = { openedConversation = it },
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = listOf(conversation))
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        val action = composeRule.onNodeWithText("NEXO teammate")
        action.assertIsDisplayed()
        action.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Open conversation with NEXO teammate",
            action.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )
        action.performClick()
        assertEquals(conversation, openedConversation)
    }

    @Test
    fun failedFriendLookupDoesNotBecomeAnEmptyInboxAndCanBeRetried() {
        var friendAttempts = 0
        var conversationAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        friendAttempts += 1
                        if (friendAttempts == 1) {
                            NexoFriendsResult(
                                success = false,
                                error = "Temporary friends lookup error"
                            )
                        } else {
                            NexoFriendsResult(success = true, friends = emptyList())
                        }
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        conversationAttempts += 1
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary friends lookup error").assertIsDisplayed()
        composeRule.onNodeWithText("No conversations yet").assertDoesNotExist()
        assertEquals(0, conversationAttempts)

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No conversations yet").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary friends lookup error").assertDoesNotExist()
        assertEquals(2, friendAttempts)
        assertEquals(1, conversationAttempts)
    }

    @Test
    fun callHistoryFailureCanBeRetriedAndMissedCallIsFilterable() {
        var historyAttempts = 0
        val missedCall = NexoCallHistoryItem(
            call = NexoCallSessionRow(
                id = "call-1",
                conversationId = "conversation-1",
                callType = "audio",
                status = "missed",
                createdAt = "2026-12-06T07:30:00Z",
                initiatedBy = "other-user"
            ),
            participant = NexoCallParticipantRow(
                id = "participant-1",
                callId = "call-1",
                userId = "current-user",
                status = "missed",
                invitedAt = "2026-12-06T07:30:00Z"
            )
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadCallHistoryPage = { _, _ ->
                        historyAttempts += 1
                        if (historyAttempts == 1) {
                            NexoCallHistoryPage(
                                success = false,
                                error = "Temporary call history error"
                            )
                        } else {
                            NexoCallHistoryPage(
                                success = true,
                                items = listOf(missedCall),
                                hasMore = false
                            )
                        }
                    },
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Call history").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary call history error").assertIsDisplayed()
        composeRule.onNodeWithText("No missed calls yet.").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        val conversationAction = composeRule.onNodeWithText("Conversation")
        conversationAction.assertIsDisplayed()
        conversationAction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Open conversation with Conversation",
            conversationAction.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )
        composeRule.onNodeWithText("Missed call · Audio").assertIsDisplayed()
        assertEquals(2, historyAttempts)

        composeRule.onNodeWithText("Missed").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Missed call · Audio").assertIsDisplayed()
    }

    @Test
    fun incomingMessageRequestCanBeReportedAsAUserWithoutMessageId() {
        var reportedReason: String? = null
        var reportedDetails: String? = null
        var reportedMessageId: String? = "not-called"
        var reportedUserId: String? = null
        val request = NexoMessageRequestRow(
            requestId = "request-1",
            conversationId = "conversation-request-1",
            requesterId = "requester-1",
            recipientId = "current-user",
            status = "pending",
            direction = "incoming",
            requesterName = "Request sender"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = listOf(request))
                    },
                    submitUserReport = { reason, details, messageId, userId ->
                        reportedReason = reason
                        reportedDetails = details
                        reportedMessageId = messageId
                        reportedUserId = userId
                        NexoMessagingResult(success = true, data = "report-1")
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Message requests (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Request sender").assertIsDisplayed()
        composeRule.onNodeWithText("Report").performClick()
        composeRule.onNodeWithText("Report message request").assertIsDisplayed()
        val spamReason = composeRule.onNodeWithText("Spam or scam")
        spamReason.assertIsDisplayed()
        spamReason.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        )
        spamReason.performClick()
        composeRule.onNodeWithText("Submit report").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            "Report submitted. Thank you for helping keep NEXO safe."
        ).assertIsDisplayed()
        assertEquals("spam_scam", reportedReason)
        assertEquals(null, reportedDetails)
        assertEquals(null, reportedMessageId)
        assertEquals("requester-1", reportedUserId)
    }

    @Test
    fun messageRequestReportFailureStaysInDialogAndCanBeRetried() {
        var submitAttempts = 0
        val request = NexoMessageRequestRow(
            requestId = "request-2",
            conversationId = "conversation-request-2",
            requesterId = "requester-2",
            recipientId = "current-user",
            status = "pending",
            direction = "incoming",
            requesterName = "Another sender"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = listOf(request))
                    },
                    submitUserReport = { _, _, _, _ ->
                        submitAttempts += 1
                        if (submitAttempts == 1) {
                            NexoMessagingResult(
                                success = false,
                                error = "Temporary report service error"
                            )
                        } else {
                            NexoMessagingResult(success = true, data = "report-2")
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Report").performClick()
        composeRule.onNodeWithText("Spam or scam").performClick()
        composeRule.onNodeWithText("Submit report").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary report service error").assertIsDisplayed()
        composeRule.onNodeWithText("Report message request").assertIsDisplayed()

        composeRule.onNodeWithText("Submit report").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Report submitted. Thank you for helping keep NEXO safe.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Temporary report service error").assertDoesNotExist()
        assertEquals(2, submitAttempts)
    }

    @Test
    fun incomingMessageRequestCanBeBlockedAndDeclinedInOrder() {
        var requestLoads = 0
        val actionOrder = mutableListOf<String>()
        val request = NexoMessageRequestRow(
            requestId = "request-block-1",
            conversationId = "conversation-block-1",
            requesterId = "requester-block-1",
            recipientId = "current-user",
            status = "pending",
            direction = "incoming",
            requesterName = "Unwanted sender"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        requestLoads += 1
                        NexoMessagingResult(
                            success = true,
                            data = if (requestLoads == 1) listOf(request) else emptyList()
                        )
                    },
                    respondToMessageRequestAction = { requestId, accept ->
                        actionOrder += "${if (accept) "accept" else "decline"}:$requestId"
                        NexoMessagingResult(success = true, data = true)
                    },
                    blockMemberAction = { memberId ->
                        actionOrder += "block:$memberId"
                        true
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Block & decline").performClick()
        composeRule.onNodeWithText("Block member and decline request?").assertIsDisplayed()
        composeRule.onNodeWithText("Confirm block").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Member blocked and message request declined.").assertIsDisplayed()
        composeRule.onNodeWithText("Unwanted sender").assertDoesNotExist()
        assertEquals(
            listOf("decline:request-block-1", "block:requester-block-1"),
            actionOrder
        )
    }

    @Test
    fun failedBlockAfterDeclineShowsPartialCompletionClearly() {
        var requestLoads = 0
        var blockAttempts = 0
        val request = NexoMessageRequestRow(
            requestId = "request-partial-1",
            conversationId = "conversation-partial-1",
            requesterId = "requester-partial-1",
            recipientId = "current-user",
            status = "pending",
            direction = "incoming",
            requesterName = "Partially blocked sender"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        requestLoads += 1
                        NexoMessagingResult(
                            success = true,
                            data = if (requestLoads == 1) listOf(request) else emptyList()
                        )
                    },
                    respondToMessageRequestAction = { _, _ ->
                        NexoMessagingResult(success = true, data = true)
                    },
                    blockMemberAction = {
                        blockAttempts += 1
                        false
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Block & decline").performClick()
        composeRule.onNodeWithText("Confirm block").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            "The request was declined, but the member could not be blocked. Block them from their profile."
        ).assertIsDisplayed().assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.LiveRegion,
                LiveRegionMode.Polite
            )
        )
        assertEquals(1, blockAttempts)
    }

    @Test
    fun requestFiltersSeparateIncomingSentAndHistory() {
        val requests = listOf(
            NexoMessageRequestRow(
                requestId = "incoming-pending",
                conversationId = "conversation-incoming-pending",
                requesterId = "incoming-sender",
                recipientId = "current-user",
                status = "pending",
                direction = "incoming",
                requesterName = "Incoming sender"
            ),
            NexoMessageRequestRow(
                requestId = "outgoing-pending",
                conversationId = "conversation-outgoing-pending",
                requesterId = "current-user",
                recipientId = "outgoing-recipient",
                status = "pending",
                direction = "outgoing"
            ),
            NexoMessageRequestRow(
                requestId = "incoming-declined",
                conversationId = "conversation-incoming-declined",
                requesterId = "old-sender",
                recipientId = "current-user",
                status = "declined",
                direction = "incoming",
                requesterName = "Old sender"
            ),
            NexoMessageRequestRow(
                requestId = "outgoing-accepted",
                conversationId = "conversation-outgoing-accepted",
                requesterId = "current-user",
                recipientId = "former-recipient",
                status = "accepted",
                direction = "outgoing"
            )
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    onOpenConversation = {},
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = requests)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pending (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Incoming (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Sent (1)").assertIsDisplayed()
        composeRule.onNodeWithText("History (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Incoming sender").assertIsDisplayed()
        composeRule.onNodeWithText("Your message request is waiting for the recipient to accept.")
            .assertIsDisplayed()

        composeRule.onNodeWithText("Sent (1)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your message request is waiting for the recipient to accept.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Incoming sender").assertDoesNotExist()

        composeRule.onNodeWithText("History (2)").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Request history").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Declined · You declined Old sender's message request."
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Accepted · Your message request was accepted."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Block & decline").assertDoesNotExist()
    }

    @Test
    fun missedCallRequestOpensHistoryDialog() {
        var handled = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                MessagesScreen(
                    openCallHistoryRequested = true,
                    onCallHistoryRequestHandled = { handled += 1 },
                    onOpenConversation = {},
                    loadCallHistoryPage = { _, _ ->
                        NexoCallHistoryPage(success = true, items = emptyList())
                    },
                    loadFriendsPage = {
                        NexoFriendsResult(success = true, friends = emptyList())
                    },
                    loadUnreadCountsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadConversationsPage = { _, _, _, _, _ ->
                        NexoMessagingResult(success = true, data = emptyList())
                    },
                    loadRequestsPage = {
                        NexoMessagingResult(success = true, data = emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Call history").assertIsDisplayed()
        composeRule.onNodeWithText("No missed calls yet.").assertIsDisplayed()
        assertEquals(1, handled)
    }
}
