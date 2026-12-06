package com.nexo.community

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoProfileUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ownerCanPinAndUnpinOwnProfilePost() {
        var requestedPinState: Boolean? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = true,
                        isPinned = false,
                        onToggle = { requestedPinState = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Pin to profile").assertIsDisplayed().performClick()
        assertEquals(true, requestedPinState)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = true,
                        isPinned = true,
                        onToggle = { requestedPinState = it }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Unpin from profile").assertIsDisplayed().performClick()
        assertEquals(false, requestedPinState)
    }

    @Test
    fun nonOwnerDoesNotSeeProfilePinAction() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = false,
                        isPinned = false,
                        onToggle = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Pin to profile").assertDoesNotExist()
        composeRule.onNodeWithText("Unpin from profile").assertDoesNotExist()
    }

    @Test
    fun friendProfileShowsFriendsActionAndInvokesUnfriendPromptCallback() {
        var friendsButtonTapped = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOtherMemberProfileActions(
                    member = NexoOtherMemberProfile(
                        userId = "friend-id",
                        memberId = 101,
                        isFriend = true,
                        isFollowing = true
                    ),
                    isBlockedByMe = false,
                    isRestrictedByMe = false,
                    isActionLoading = false,
                    isMessagingLoading = false,
                    hasIncomingRequestId = false,
                    hasOutgoingRequestId = false,
                    onFriendButton = { friendsButtonTapped = true },
                    onRespondToRequest = {},
                    onCancelRequest = {},
                    onSendFriendRequest = {},
                    onMessage = {},
                    onToggleFollow = {},
                    onToggleBlock = {},
                    onToggleRestriction = {}
                )
            }
        }

        composeRule.onNodeWithText("Friends").assertIsDisplayed().performClick()
        assertTrue(friendsButtonTapped)
        composeRule.onNodeWithText("Following").assertIsDisplayed()
    }

    @Test
    fun nonFriendProfileShowsAddFriendAndFollowActions() {
        var addFriendTapped = false
        var followTapped = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOtherMemberProfileActions(
                    member = NexoOtherMemberProfile(
                        userId = "non-friend-id",
                        memberId = 102
                    ),
                    isBlockedByMe = false,
                    isRestrictedByMe = false,
                    isActionLoading = false,
                    isMessagingLoading = false,
                    hasIncomingRequestId = false,
                    hasOutgoingRequestId = false,
                    onFriendButton = {},
                    onRespondToRequest = {},
                    onCancelRequest = {},
                    onSendFriendRequest = { addFriendTapped = true },
                    onMessage = {},
                    onToggleFollow = { followTapped = true },
                    onToggleBlock = {},
                    onToggleRestriction = {}
                )
            }
        }

        composeRule.onNodeWithText("Add Friend").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Follow").assertIsDisplayed().performClick()
        assertTrue(addFriendTapped)
        assertTrue(followTapped)
    }

    @Test
    fun blockedMemberProfileDisablesRelationshipActionsButKeepsUnblock() {
        var unblockTapped = false
        var forbiddenActionTapped = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOtherMemberProfileActions(
                    member = NexoOtherMemberProfile(
                        userId = "blocked-id",
                        memberId = 103,
                        isFriend = true,
                        isFollowing = true
                    ),
                    isBlockedByMe = true,
                    isRestrictedByMe = false,
                    isActionLoading = false,
                    isMessagingLoading = false,
                    hasIncomingRequestId = false,
                    hasOutgoingRequestId = false,
                    onFriendButton = { forbiddenActionTapped = true },
                    onRespondToRequest = { forbiddenActionTapped = true },
                    onCancelRequest = { forbiddenActionTapped = true },
                    onSendFriendRequest = { forbiddenActionTapped = true },
                    onMessage = { forbiddenActionTapped = true },
                    onToggleFollow = { forbiddenActionTapped = true },
                    onToggleBlock = { unblockTapped = true },
                    onToggleRestriction = { forbiddenActionTapped = true }
                )
            }
        }

        composeRule.onNodeWithText("Friends").assertIsNotEnabled()
        composeRule.onNodeWithText("Message").assertIsNotEnabled()
        composeRule.onNodeWithText("Following").assertIsNotEnabled()
        composeRule.onNodeWithText("Unblock").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Restrict").assertIsNotEnabled()
        assertTrue(unblockTapped)
        assertEquals(false, forbiddenActionTapped)
        composeRule.onNodeWithText(
            "You have blocked this member. Direct messages and relationship actions are disabled."
        ).assertIsDisplayed()
    }

    @Test
    fun incomingPendingRequestShowsAcceptAndRejectCallbacks() {
        val responses = mutableListOf<Boolean>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOtherMemberProfileActions(
                    member = NexoOtherMemberProfile(
                        userId = "incoming-requester",
                        memberId = 104,
                        incomingRequestPending = true
                    ),
                    isBlockedByMe = false,
                    isRestrictedByMe = false,
                    isActionLoading = false,
                    isMessagingLoading = false,
                    hasIncomingRequestId = true,
                    hasOutgoingRequestId = false,
                    onFriendButton = {},
                    onRespondToRequest = { responses += it },
                    onCancelRequest = {},
                    onSendFriendRequest = {},
                    onMessage = {},
                    onToggleFollow = {},
                    onToggleBlock = {},
                    onToggleRestriction = {}
                )
            }
        }

        composeRule.onNodeWithText("Accept").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Reject").assertIsDisplayed().performClick()
        assertEquals(listOf(true, false), responses)
    }

    @Test
    fun outgoingPendingRequestOffersCancelRequest() {
        var cancelled = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOtherMemberProfileActions(
                    member = NexoOtherMemberProfile(
                        userId = "outgoing-recipient",
                        memberId = 105,
                        outgoingRequestPending = true
                    ),
                    isBlockedByMe = false,
                    isRestrictedByMe = false,
                    isActionLoading = false,
                    isMessagingLoading = false,
                    hasIncomingRequestId = false,
                    hasOutgoingRequestId = true,
                    onFriendButton = {},
                    onRespondToRequest = {},
                    onCancelRequest = { cancelled = true },
                    onSendFriendRequest = {},
                    onMessage = {},
                    onToggleFollow = {},
                    onToggleBlock = {},
                    onToggleRestriction = {}
                )
            }
        }

        composeRule.onNodeWithText("Cancel Request").assertIsDisplayed().performClick()
        assertTrue(cancelled)
    }

    @Test
    fun restrictedFriendKeepsMessagingAndRelationshipStateUnchanged() {
        var messageTapped = false
        var removeRestrictionTapped = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoOtherMemberProfileActions(
                    member = NexoOtherMemberProfile(
                        userId = "restricted-friend",
                        memberId = 106,
                        isFriend = true,
                        isFollowing = true
                    ),
                    isBlockedByMe = false,
                    isRestrictedByMe = true,
                    isActionLoading = false,
                    isMessagingLoading = false,
                    hasIncomingRequestId = false,
                    hasOutgoingRequestId = false,
                    onFriendButton = {},
                    onRespondToRequest = {},
                    onCancelRequest = {},
                    onSendFriendRequest = {},
                    onMessage = { messageTapped = true },
                    onToggleFollow = {},
                    onToggleBlock = {},
                    onToggleRestriction = { removeRestrictionTapped = true }
                )
            }
        }

        composeRule.onNodeWithText("Message").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Remove restriction").assertIsDisplayed().performClick()
        composeRule.onNodeWithText(
            "This member is restricted. Your friendship and follow status are unchanged."
        ).assertIsDisplayed()
        assertTrue(messageTapped)
        assertTrue(removeRestrictionTapped)
        composeRule.onNodeWithText("Following").assertIsDisplayed()
    }

    @Test
    fun privateProfileGateHidesProfileContentFromUnapprovedViewer() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMemberProfilePrivacyGate(canViewProfileDetails = false) {
                    Text("Private profile timeline fixture")
                }
            }
        }

        composeRule.onNodeWithText("This profile is locked or private").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Only approved viewers can see this member’s full profile information, posts and media. Send a friend request to connect if you know them."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Private profile timeline fixture").assertDoesNotExist()
    }

    @Test
    fun approvedProfileViewerCanSeePrivacyGatedContent() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMemberProfilePrivacyGate(canViewProfileDetails = true) {
                    Text("Approved profile timeline fixture")
                }
            }
        }

        composeRule.onNodeWithText("Approved profile timeline fixture").assertIsDisplayed()
        composeRule.onNodeWithText("This profile is locked or private").assertDoesNotExist()
    }

    @Test
    fun memberProfileRouteOpensAndReturnsToPreviousContent() {
        composeRule.setContent {
            var selectedMemberId by remember { mutableStateOf<String?>(null) }
            NexoTheme(darkMode = false) {
                androidx.compose.foundation.layout.Column {
                    NexoPrimaryButton(
                        text = "Open member profile",
                        onClick = { selectedMemberId = "route-member-id" }
                    )
                    NexoMemberProfileRoute(
                        userId = selectedMemberId,
                        onBack = { selectedMemberId = null },
                        onOpenConversation = { _, _ -> },
                        profileContent = { memberId, onBack, _ ->
                            Text("Profile fixture for $memberId")
                            NexoTextButton(onClick = onBack) {
                                Text("Back to previous screen")
                            }
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Open member profile").performClick()
        composeRule.onNodeWithText("Profile fixture for route-member-id").assertIsDisplayed()
        composeRule.onNodeWithText("Back to previous screen").performClick()
        composeRule.onNodeWithText("Profile fixture for route-member-id").assertDoesNotExist()
        composeRule.onNodeWithText("Open member profile").assertIsDisplayed()
    }

    @Test
    fun ownProfileReelsShowsOwnerEmptyState() {
        var requestedMemberId: String? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileReelsSection(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadMemberVideosPage = { memberId, _, _ ->
                        requestedMemberId = memberId
                        Result.success(emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your Reels").assertIsDisplayed()
        composeRule.onNodeWithText("Your Reels will appear here").assertIsDisplayed()
        assertEquals("owner-id", requestedMemberId)
    }

    @Test
    fun otherMemberReelsShowsPrivacySafeEmptyState() {
        var requestedMemberId: String? = null

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileReelsSection(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberVideosPage = { memberId, _, _ ->
                        requestedMemberId = memberId
                        Result.success(emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reels").assertIsDisplayed()
        composeRule.onNodeWithText("No Reels to show").assertIsDisplayed()
        composeRule.onNodeWithText("This member has no videos available to you.").assertIsDisplayed()
        assertEquals("member-id", requestedMemberId)
    }

    @Test
    fun reelsShowsThrownLoaderErrorAndRetriesSuccessfully() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileReelsSection(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberVideosPage = { _, _, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary video service error")
                        }
                        Result.success(emptyList())
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary video service error").assertIsDisplayed()
        composeRule.onNodeWithText(" Retry").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No Reels to show").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary video service error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun profileTimelineShowsThrownLoaderErrorAndRetriesCorrectPage() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileTimeline(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberPostsPage = { _, _, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary timeline service error")
                        }
                        NexoPostsResult(success = true, posts = emptyList())
                    },
                    loadPinnedPost = { Result.success(null) },
                    currentUserIdProvider = { null }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary timeline service error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No posts to show").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary timeline service error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun featuredLoadFailureDoesNotAppearAsAnEmptyProfileAndCanBeRetried() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileFeaturedSection(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadFeaturedItems = {
                        attempts++
                        if (attempts == 1) {
                            Result.failure(IllegalStateException("Temporary featured load error"))
                        } else {
                            Result.success(emptyList())
                        }
                    },
                    loadCandidateItems = { Result.success(emptyList()) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary featured load error").assertIsDisplayed()
        composeRule.onNodeWithText("No featured items yet").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No featured items yet").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary featured load error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun featuredMutationFailureStaysAnActionErrorAndCanBeRetried() {
        var addAttempts = 0
        val candidate = NexoFeaturedContent(
            itemType = "post",
            sourceId = "post-id",
            title = "Candidate post"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileFeaturedSection(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadFeaturedItems = { Result.success(emptyList()) },
                    loadCandidateItems = { Result.success(listOf(candidate)) },
                    addFeaturedItem = { _, _ ->
                        addAttempts++
                        if (addAttempts == 1) {
                            Result.failure(IllegalStateException("Temporary featured save error"))
                        } else {
                            Result.success(true)
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add featured items").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary featured save error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()

        composeRule.onNodeWithText("Add").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary featured save error").assertDoesNotExist()
        assertEquals(2, addAttempts)
    }

    @Test
    fun featuredCandidateLoadErrorCanBeRetriedInsideManageDialog() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileFeaturedSection(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadFeaturedItems = { Result.success(emptyList()) },
                    loadCandidateItems = {
                        attempts += 1
                        if (attempts == 1) {
                            Result.failure(IllegalStateException("Temporary featured candidate error"))
                        } else {
                            Result.success(emptyList())
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Add featured items").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary featured candidate error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(
            "No more eligible posts, photos or albums are available."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Temporary featured candidate error").assertDoesNotExist()
        assertEquals(2, attempts)
    }
}
