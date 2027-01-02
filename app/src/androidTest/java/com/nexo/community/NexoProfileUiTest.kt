package com.nexo.community

import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoProfileUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun privacyChoiceCardAndOptionsExposeSingleAccessibleActions() {
        var selected by mutableStateOf("friends")
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoPrivacyChoice(
                    title = "Who can see your friends list?",
                    description = "Choose who can view this list.",
                    selectedValue = selected,
                    options = listOf(
                        "everyone" to "Everyone",
                        "friends" to "Friends",
                        "only_me" to "Only me"
                    ),
                    onSelect = { selected = it }
                )
            }
        }

        val card = composeRule.onNodeWithText("Who can see your friends list?")
        card.assertIsDisplayed()
        card.assertHasClickAction()
        card.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Choose Who can see your friends list?",
            card.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )
        card.performClick()

        val everyone = composeRule.onNodeWithText("Everyone")
        everyone.assertIsDisplayed()
        everyone.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        )
        everyone.performClick()
        assertEquals("everyone", selected)
        composeRule.onNodeWithText("Who can see your friends list?").assertIsDisplayed()
    }

    @Test
    fun interactiveProfileCountsExposeLabeledButtonActions() {
        var opened = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileCount(
                    value = 12L,
                    label = "Friends",
                    onClick = { opened++ }
                )
            }
        }

        val action = composeRule.onNodeWithText("Friends")
        action.assertIsDisplayed()
        action.assertHasClickAction()
        action.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        assertEquals(
            "Open Friends list",
            action.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        )
        action.performClick()
        assertEquals(1, opened)
    }

    @Test
    fun memberRelationshipDialogFiltersLoadedRowsByNameAndLocation() {
        val members = listOf(
            NexoFriendListMember(
                userId = "member-a",
                memberId = 1,
                firstName = "Amina",
                lastName = "Rahman",
                username = "amina.r",
                city = "Dhaka"
            ),
            NexoFriendListMember(
                userId = "member-b",
                memberId = 2,
                firstName = "Rafi",
                lastName = "Hasan",
                username = "rafi_h",
                hometown = "Chattogram"
            )
        )
        var query = ""

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMemberRelationshipListDialog(
                    memberName = "Test Member",
                    listType = "friends",
                    members = members,
                    isLoading = false,
                    isLoadingMore = false,
                    error = null,
                    hasMore = false,
                    searchQuery = query,
                    onSearchQueryChange = { query = it },
                    onLoadMore = {},
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithText("Amina Rahman").assertIsDisplayed()
        composeRule.onNodeWithTag("member-relationship-search").performTextInput("CHATTOGRAM")
        composeRule.onNodeWithText("Rafi Hasan").assertIsDisplayed()
        composeRule.onNodeWithText("Amina Rahman").assertDoesNotExist()
        composeRule.onNodeWithText("Search all members currently loaded.").assertIsDisplayed()
    }

    @Test
    fun memberRelationshipDialogKeepsLoadMoreWhenCurrentPageHasNoSearchMatch() {
        val members = listOf(
            NexoFriendListMember(
                userId = "member-a",
                memberId = 1,
                firstName = "Amina",
                lastName = "Rahman",
                username = "amina.r"
            )
        )
        var query = ""
        var loadMoreCalls = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoMemberRelationshipListDialog(
                    memberName = "Test Member",
                    listType = "followers",
                    members = members,
                    isLoading = false,
                    isLoadingMore = false,
                    error = null,
                    hasMore = true,
                    searchQuery = query,
                    onSearchQueryChange = { query = it },
                    onLoadMore = { loadMoreCalls++ },
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }

        composeRule.onNodeWithTag("member-relationship-search").performTextInput("not-loaded-yet")
        composeRule.onNodeWithText("No loaded followers match").assertIsDisplayed()
        composeRule.onNodeWithText("Load more").assertIsDisplayed().performClick()
        assertEquals(1, loadMoreCalls)
    }

    @Test
    fun ownerCanPinAndUnpinOwnProfilePost() {
        var requestedPinState: Boolean? = null
        val isPinned = androidx.compose.runtime.mutableStateOf(false)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                DropdownMenu(expanded = true, onDismissRequest = {}) {
                    NexoProfilePinMenuItem(
                        canPinPost = true,
                        isPinned = isPinned.value,
                        onToggle = {
                            requestedPinState = it
                            isPinned.value = it
                        }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Pin to profile").assertIsDisplayed().performClick()
        assertEquals(true, requestedPinState)

        composeRule.waitForIdle()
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
    fun profileMediaPaginationFailureKeepsExistingItemsAndRetriesSameOffset() {
        val firstPage = (1..2).map { index ->
            NexoPostAttachment(
                attachmentId = "media-$index",
                postId = "media-post-$index",
                mediaType = "video",
                mimeType = "video/mp4",
                storageBucket = "nexo-post-media",
                storagePath = "member/media-$index.mp4",
                fileName = "media-$index.mp4",
                fileSizeBytes = 1024L,
                sortOrder = index - 1,
                createdAt = "2026-12-01T10:00:00Z"
            )
        }
        val requestedOffsets = mutableListOf<Int>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileMediaGallery(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    pageSize = 2,
                    loadMediaPage = { _, _, offset ->
                        requestedOffsets += offset
                        when (offset) {
                            0 -> Result.success(firstPage)
                            2 -> if (requestedOffsets.count { it == 2 } == 1) {
                                Result.failure(IllegalStateException("Temporary older media page error"))
                            } else {
                                Result.success(emptyList())
                            }
                            else -> Result.success(emptyList())
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Load more media").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older media page error").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play video").assertExists()
        composeRule.onNodeWithText("Load more media").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older media page error").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Play video").assertExists()
        assertEquals(listOf(0, 2, 2), requestedOffsets)
    }

    @Test
    fun profileMediaOverlappingPagesAdvanceByServerRowsAndKeepLoadMoreAvailable() {
        fun media(attachmentId: String) = NexoPostAttachment(
            attachmentId = attachmentId,
            postId = "media-post-$attachmentId",
            mediaType = "video",
            mimeType = "video/mp4",
            storageBucket = "nexo-post-media",
            storagePath = "member/$attachmentId.mp4",
            fileName = "$attachmentId.mp4",
            fileSizeBytes = 1024L,
            sortOrder = 0,
            createdAt = "2026-12-01T10:00:00Z"
        )

        val firstPage = listOf(media("attachment-1"), media("attachment-2"))
        val overlappingPage = listOf(media("attachment-2"), media("attachment-3"))
        val requestedOffsets = mutableListOf<Int>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NexoProfileMediaGallery(
                        memberUserId = "member-id",
                        isOwnProfile = false,
                        pageSize = 2,
                        loadMediaPage = { _, _, offset ->
                            requestedOffsets += offset
                            when (offset) {
                                0 -> Result.success(firstPage)
                                2 -> Result.success(overlappingPage)
                                else -> Result.success(emptyList())
                            }
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Load more media").performScrollTo().performClick()
        composeRule.waitForIdle()

        // A full server page arrived even though one row overlapped; the UI
        // must retain pagination and request the next page at offset 4.
        composeRule.onNodeWithText("Load more media").assertIsDisplayed()
        composeRule.onNodeWithText("Load more media").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Load more media").assertDoesNotExist()
        assertEquals(listOf(0, 2, 4), requestedOffsets)
    }

    @Test
    fun profileTimelinePaginationFailureKeepsExistingPostsAndRetriesSameOffset() {
        val pageOne = (1..20).map { index ->
            NexoPost(
                postId = "timeline-post-$index",
                authorId = "member-id",
                authorName = "Timeline member",
                content = "Timeline page one item $index",
                visibility = "public",
                createdAt = "2026-12-01T10:00:00Z"
            )
        }
        val requestedOffsets = mutableListOf<Int>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileTimeline(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMemberPostsPage = { _, _, offset ->
                        requestedOffsets += offset
                        when (offset) {
                            0 -> NexoPostsResult(success = true, posts = pageOne)
                            20 -> if (requestedOffsets.count { it == 20 } == 1) {
                                NexoPostsResult(
                                    success = false,
                                    error = "Temporary older timeline page error"
                                )
                            } else {
                                NexoPostsResult(success = true, posts = emptyList())
                            }
                            else -> NexoPostsResult(success = true, posts = emptyList())
                        }
                    },
                    loadPinnedPost = { Result.success(null) },
                    currentUserIdProvider = { null }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Load more posts").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older timeline page error").assertIsDisplayed()
        composeRule.onNodeWithText("Timeline page one item 1").assertIsDisplayed()
        composeRule.onNodeWithText("Load more posts").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older timeline page error").assertDoesNotExist()
        composeRule.onNodeWithText("Timeline page one item 1").assertIsDisplayed()
        assertEquals(listOf(0, 20, 20), requestedOffsets)
    }

    @Test
    fun profileTimelineDeduplicatesOverlappingPagesWithoutChangingServerOffset() {
        val firstPage = (1..20).map { index ->
            NexoPost(
                postId = "timeline-post-$index",
                authorId = "member-id",
                authorName = "Timeline member",
                content = "Timeline item $index",
                visibility = "public",
                createdAt = "2026-12-01T10:00:00Z"
            )
        }
        val overlappingPage = (11..30).map { index ->
            NexoPost(
                postId = "timeline-post-$index",
                authorId = "member-id",
                authorName = "Timeline member",
                content = "Timeline item $index",
                visibility = "public",
                createdAt = "2026-12-01T10:00:00Z"
            )
        }
        val requestedOffsets = mutableListOf<Int>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    NexoProfileTimeline(
                        memberUserId = "member-id",
                        isOwnProfile = false,
                        loadMemberPostsPage = { _, _, offset ->
                            requestedOffsets += offset
                            when (offset) {
                                0 -> NexoPostsResult(success = true, posts = firstPage)
                                20 -> NexoPostsResult(success = true, posts = overlappingPage)
                                else -> NexoPostsResult(success = true, posts = emptyList())
                            }
                        },
                        loadPinnedPost = { Result.success(null) },
                        currentUserIdProvider = { null }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Load more posts").performScrollTo()
        composeRule.onNodeWithText("Load more posts").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Timeline item 30").performScrollTo()
        composeRule.onNodeWithText("Timeline item 30").assertIsDisplayed()
        composeRule.onNodeWithText("Load more posts").performScrollTo()
        composeRule.onNodeWithText("Load more posts").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Load more posts").assertDoesNotExist()
        assertEquals(listOf(0, 20, 40), requestedOffsets)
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
    fun profileMediaTilesExposeLabeledButtonActionsForPhotosAndVideos() {
        val unavailableMedia = listOf(
            NexoPostAttachment(
                attachmentId = "profile-photo",
                postId = "photo-post",
                mediaType = "image",
                mimeType = "image/jpeg",
                storageBucket = "nexo-post-media",
                storagePath = "member/photo.jpg",
                fileName = "photo.jpg",
                fileSizeBytes = 1024L,
                sortOrder = 0,
                createdAt = "2026-12-01T10:00:00Z"
            ),
            NexoPostAttachment(
                attachmentId = "profile-video",
                postId = "video-post",
                mediaType = "video",
                mimeType = "video/mp4",
                storageBucket = "nexo-post-media",
                storagePath = "member/video.mp4",
                fileName = "video.mp4",
                fileSizeBytes = 2048L,
                sortOrder = 1,
                createdAt = "2026-12-01T10:01:00Z"
            )
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileMediaGallery(
                    memberUserId = "member-id",
                    isOwnProfile = false,
                    loadMediaPage = { _, _, _ -> Result.success(unavailableMedia) }
                )
            }
        }

        composeRule.waitForIdle()

        val photo = composeRule.onNodeWithContentDescription("Photo preview unavailable")
        photo.assertIsDisplayed()
        photo.assertHasClickAction()
        photo.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals("Open photo", photo.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        photo.performClick()
        composeRule.onNodeWithText("This media is temporarily unavailable.").assertIsDisplayed()

        val video = composeRule.onNodeWithContentDescription("Video preview unavailable")
        video.assertIsDisplayed()
        video.assertHasClickAction()
        video.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        assertEquals("Play video", video.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        video.performClick()
        composeRule.onNodeWithText("This media is temporarily unavailable.").assertIsDisplayed()
    }

    @Test
    fun switchingAlbumsClearsPreviousPrivatePhotosBeforeLoadingNewAlbum() {
        val albums = listOf(
            NexoProfileAlbum(
                albumId = "album-one",
                ownerId = "owner-id",
                title = "Album one",
                visibility = "friends",
                createdAt = "2026-12-01T10:00:00Z",
                updatedAt = "2026-12-01T10:00:00Z",
                itemCount = 1
            ),
            NexoProfileAlbum(
                albumId = "album-two",
                ownerId = "owner-id",
                title = "Album two",
                visibility = "friends",
                createdAt = "2026-12-02T10:00:00Z",
                updatedAt = "2026-12-02T10:00:00Z",
                itemCount = 0
            )
        )
        val oldPhoto = NexoProfileAlbumItem(
            itemId = "old-item",
            albumId = "album-one",
            storageBucket = "nexo-profile-album-media",
            storagePath = "owner/old-photo.jpg",
            fileName = "old-photo.jpg",
            mimeType = "image/jpeg",
            fileSizeBytes = 1024L,
            sortOrder = 0,
            createdAt = "2026-12-01T10:01:00Z",
            signedUrl = "https://example.invalid/old-photo.jpg"
        )
        val newPhoto = oldPhoto.copy(
            itemId = "new-item",
            albumId = "album-two",
            storagePath = "owner/new-photo.jpg",
            fileName = "new-photo.jpg",
            createdAt = "2026-12-02T10:01:00Z",
            signedUrl = "https://example.invalid/new-photo.jpg"
        )
        val secondAlbumGate = CompletableDeferred<Result<List<NexoProfileAlbumItem>>>()
        val secondAlbumStarted = AtomicBoolean(false)
        var secondAlbumAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoProfileAlbumsScreen(
                    memberUserId = "owner-id",
                    isOwnProfile = true,
                    loadAlbums = { Result.success(albums) },
                    loadAlbumItems = { albumId ->
                        when (albumId) {
                            "album-one" -> Result.success(listOf(oldPhoto))
                            "album-two" -> {
                                secondAlbumAttempts++
                                if (secondAlbumAttempts == 1) {
                                    secondAlbumStarted.set(true)
                                    secondAlbumGate.await()
                                } else {
                                    Result.success(listOf(newPhoto))
                                }
                            }
                            else -> Result.success(emptyList())
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Album one").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 photos · friends").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("old-photo.jpg").assertExists()

        composeRule.onNodeWithContentDescription("Back to albums").performClick()
        composeRule.onNodeWithText("Album two").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) { secondAlbumStarted.get() }

        // The new album shows its own empty/loading state; the prior photo must
        // not remain visible while the private item query is unresolved.
        composeRule.onNodeWithText("0 photos · friends").assertIsDisplayed()
        composeRule.onNodeWithText("Loading album photos…").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("old-photo.jpg").assertDoesNotExist()

        secondAlbumGate.complete(
            Result.failure(IllegalStateException("Album two is temporarily unavailable."))
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Album two is temporarily unavailable.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("old-photo.jpg").assertDoesNotExist()
        composeRule.onNodeWithText("No photos in this album").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 photos · friends").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("new-photo.jpg").assertExists()
        composeRule.onNodeWithContentDescription("old-photo.jpg").assertDoesNotExist()
        assertEquals(2, secondAlbumAttempts)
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

    @Test
    fun facebookProfileTabsRow_switchesAllFiveTabsCleanly() {
        var currentTab = NexoProfileSectionTab.ALL

        composeRule.setContent {
            var selected by androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(NexoProfileSectionTab.ALL)
            }
            NexoTheme(darkMode = false) {
                NexoFacebookProfileTabsRow(
                    selectedTab = selected,
                    onSelectTab = {
                        selected = it
                        currentTab = it
                    }
                )
            }
        }

        listOf(
            "Reels" to NexoProfileSectionTab.REELS,
            "Photos" to NexoProfileSectionTab.PHOTOS,
            "Memories" to NexoProfileSectionTab.MEMORIES,
            "Events" to NexoProfileSectionTab.EVENTS,
            "All" to NexoProfileSectionTab.ALL
        ).forEach { (label, expected) ->
            composeRule.onNodeWithText(label).assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            assertEquals(expected, currentTab)
        }
    }

    @Test
    fun facebookProfileSettingsScreen_displaysDiscoverProToggleAndCopyLink() {
        var proModeEnabled = true

        composeRule.setContent {
            var prefs by androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(
                    NexoProfilePreferences(proModeEnabled = true, verifiedBadgeVisible = true)
                )
            }
            NexoTheme(darkMode = false) {
                NexoFacebookProfileSettingsScreen(
                    userId = "owner-id",
                    profile = NexoProfile(
                        id = "owner-id",
                        memberId = 1001L,
                        firstName = "Ashiqul",
                        lastName = "Islam",
                        username = "ashiq"
                    ),
                    displayName = "Ashiqul Islam",
                    preferences = prefs,
                    onBack = {},
                    onToggleVerifiedBadge = {},
                    onToggleProMode = {
                        proModeEnabled = it
                        prefs = prefs.copy(proModeEnabled = it)
                    },
                    onOpenEditHighlights = {},
                    onOpenProfileStatus = {},
                    onOpenActionButtonDialog = {},
                    onOpenArchive = {},
                    onOpenViewAs = {},
                    onOpenActivityLog = {},
                    onOpenReviewPostsAndTags = {},
                    onOpenPrivacyCenter = {},
                    onOpenDiscover = {},
                    onOpenFanEngagement = {}
                )
            }
        }

        composeRule.onNodeWithText("Profile Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Discover").assertIsDisplayed()
        composeRule.onNodeWithText("Search").assertDoesNotExist()
        composeRule.onNodeWithText("Turn off pro mode").assertIsDisplayed()
        composeRule.onNodeWithText("https://nexo.community/@ashiq").assertIsDisplayed()
        composeRule.onNodeWithText("Copy link").performClick()
        composeRule.onNodeWithText("Link copied").assertIsDisplayed()

        composeRule.onNodeWithText("Turn off pro mode").performClick()
        composeRule.onNodeWithText("Turn off").performClick()
        composeRule.waitForIdle()
        assertEquals(false, proModeEnabled)
        composeRule.onNodeWithText("Turn on pro mode").assertIsDisplayed()
    }

    @Test
    fun facebookProfileActionButtons_switchesBetweenProAndStandardMode() {
        composeRule.setContent {
            var proMode by androidx.compose.runtime.remember {
                androidx.compose.runtime.mutableStateOf(true)
            }
            NexoTheme(darkMode = false) {
                androidx.compose.foundation.layout.Column {
                    NexoFacebookProfileActionButtons(
                        preferences = NexoProfilePreferences(proModeEnabled = proMode),
                        onOpenDashboard = { proMode = false },
                        onClickCustomAction = {},
                        onAddToStory = {},
                        onEditProfile = {},
                        onOpenProfileSettings = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
        composeRule.onNodeWithText("Add to story").assertIsDisplayed()
        composeRule.onNodeWithText("Edit").assertIsDisplayed()

        composeRule.onNodeWithText("Dashboard").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Edit profile").assertIsDisplayed()
        composeRule.onNodeWithText("Dashboard").assertDoesNotExist()
    }
}

