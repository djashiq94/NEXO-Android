package com.nexo.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    onEditProfile: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onCreatePost: () -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onOpenFeed: () -> Unit = {},
    onOpenDiscover: () -> Unit = {},
    onEditPhotoTarget: (String) -> Unit = { onEditProfile() },
    onCreateStory: () -> Unit = {},
    onCreateReel: () -> Unit = {},
    onGoLive: () -> Unit = {},
    onOpenEventsHub: (Boolean) -> Unit = {},
    onOpenMemoriesHub: () -> Unit = {},
    onOpenPrivacySettings: () -> Unit = {},
    onOpenMemberProfile: (String) -> Unit = {},
    onOpenPost: (String) -> Unit = {},
    onSwitchAccount: (String) -> Unit = {},
    onAddAccount: () -> Unit = {}
) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val accountSlotId = remember { NexoSupabase.activeAccountSlotId() }
    val currentUserId = remember(accountSlotId) {
        runCatching { NexoSupabase.client.auth.currentUserOrNull()?.id }.getOrNull().orEmpty()
    }

    var profile by remember(accountSlotId) { mutableStateOf<NexoProfile?>(null) }
    var privateInfo by remember(accountSlotId) { mutableStateOf<NexoPrivateInfo?>(null) }
    var counts by remember(accountSlotId) { mutableStateOf(NexoProfileCounts()) }
    var privacy by remember(accountSlotId) { mutableStateOf<NexoProfilePrivacy?>(null) }
    var extendedDetails by remember(accountSlotId) { mutableStateOf(NexoProfileExtendedDetails()) }
    var friends by remember(accountSlotId) { mutableStateOf<List<NexoFriendListMember>>(emptyList()) }
    var featuredItems by remember(accountSlotId) { mutableStateOf<List<NexoFeaturedContent>>(emptyList()) }
    val onlineMap = remember(accountSlotId) { mutableStateMapOf<String, Boolean>() }

    var isLoading by remember(accountSlotId) { mutableStateOf(true) }
    var loadError by remember(accountSlotId) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(accountSlotId) { mutableIntStateOf(0) }
    var timelineRefreshNonce by remember(accountSlotId) { mutableIntStateOf(0) }
    var reelsRefreshNonce by remember(accountSlotId) { mutableIntStateOf(0) }

    var selectedTab by rememberSaveable(accountSlotId) { mutableStateOf(NexoProfileSectionTab.ALL) }
    var reelsFilter by rememberSaveable(accountSlotId) { mutableStateOf(NexoProfileReelsFilter.ALL) }
    var photosFilter by rememberSaveable(accountSlotId) { mutableStateOf(NexoProfilePhotosFilter.ALL) }
    var postFilterMode by rememberSaveable(accountSlotId) { mutableStateOf("all") }

    var showProfileSettings by rememberSaveable(accountSlotId) { mutableStateOf(false) }
    var showMemoriesSettings by rememberSaveable(accountSlotId) { mutableStateOf(false) }
    var isSavingPrefs by remember(accountSlotId) { mutableStateOf(false) }
    var prefsError by remember(accountSlotId) { mutableStateOf<String?>(null) }

    // Modal state
    var showNoteDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showLinkDialog by remember(accountSlotId) { mutableStateOf(false) }
    var editingLink by remember(accountSlotId) { mutableStateOf<NexoProfileLink?>(null) }
    var showExperienceDialog by remember(accountSlotId) { mutableStateOf(false) }
    var experienceDialogType by remember(accountSlotId) { mutableStateOf("work") }
    var editingExperience by remember(accountSlotId) { mutableStateOf<NexoProfileExperienceItem?>(null) }
    var showSeeMoreDetailsDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showActionButtonDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showDashboardDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showFiltersDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showManagePostsDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showManageHighlightsDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showArchiveDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showViewAsDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showActivityLogDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showReviewQueueDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showProfileStatusDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showFanEngagementDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showAccountSwitcherDialog by remember(accountSlotId) { mutableStateOf(false) }
    var showLocalReelCreator by remember(accountSlotId) { mutableStateOf(false) }
    var selectedFeaturedMedia by remember(accountSlotId) { mutableStateOf<NexoPostAttachment?>(null) }

    // Followers / Following dialog state
    var relationshipListType by remember(accountSlotId) { mutableStateOf<String?>(null) }
    var relationshipMembers by remember(accountSlotId) { mutableStateOf<List<NexoFriendListMember>>(emptyList()) }
    var relationshipLoading by remember(accountSlotId) { mutableStateOf(false) }
    var relationshipLoadingMore by remember(accountSlotId) { mutableStateOf(false) }
    var relationshipError by remember(accountSlotId) { mutableStateOf<String?>(null) }
    var relationshipHasMore by remember(accountSlotId) { mutableStateOf(true) }
    var relationshipSearchQuery by remember(accountSlotId) { mutableStateOf("") }

    val displayName = remember(profile) {
        listOfNotNull(
            profile?.firstName?.takeIf { it.isNotBlank() },
            profile?.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            profile?.username ?: "NEXO Member"
        }
    }

    suspend fun loadExtendedOnly(uid: String) {
        if (uid.isBlank()) return
        ProfileRepository.loadExtendedProfileDetails(uid).onSuccess {
            extendedDetails = it
        }
    }

    LaunchedEffect(accountSlotId, currentUserId, reloadNonce) {
        isLoading = true
        loadError = null
        try {
            coroutineScope {
                val pDef = async { runCatching { ProfileRepository.loadCurrentProfile() }.getOrNull() }
                val privDef = async { runCatching { ProfileRepository.loadPrivateInfo() }.getOrNull() }
                val countsDef = async { runCatching { ProfileRepository.loadMyProfileCounts() }.getOrNull() }
                val privacyDef = async { runCatching { ProfileRepository.loadPrivacySettings() }.getOrNull() }
                val extDef = async {
                    if (currentUserId.isNotBlank()) ProfileRepository.loadExtendedProfileDetails(currentUserId).getOrNull()
                    else null
                }
                val friendsDef = async { runCatching { FriendsRepository.loadMyFriends(limit = 50, offset = 0) }.getOrNull() }
                val featuredDef = async {
                    if (currentUserId.isNotBlank()) ProfileFeaturedRepository.loadFeatured(currentUserId).getOrNull()
                    else null
                }

                pDef.await()?.let { profile = it }
                privDef.await()?.let { privateInfo = it }
                countsDef.await()?.let { counts = it }
                privacyDef.await()?.let { privacy = it }
                extDef.await()?.let { extendedDetails = it }
                friendsDef.await()?.takeIf { it.success }?.let { friends = it.friends }
                featuredDef.await()?.let { featuredItems = it }
            }
            if (profile == null) {
                loadError = "Unable to load your profile. Pull down or tap Retry."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (err: Exception) {
            loadError = err.message ?: "Unable to load your profile."
        } finally {
            isLoading = false
        }
    }

    // Observe real online status for up to 16 friends (no fake green dots)
    LaunchedEffect(accountSlotId, friends.map { it.userId }) {
        if (currentUserId.isBlank()) return@LaunchedEffect
        friends.take(16).forEach { friend ->
            launch {
                try {
                    PresenceRepository.observeOnlineStatus(friend.userId).collect { online ->
                        onlineMap[friend.userId] = online
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    onlineMap[friend.userId] = false
                }
            }
        }
    }

    fun updatePreferences(
        proMode: Boolean = extendedDetails.preferences.proModeEnabled,
        verifiedVisible: Boolean = extendedDetails.preferences.verifiedBadgeVisible,
        actionLabel: String = extendedDetails.preferences.actionButtonLabel,
        actionUrl: String? = extendedDetails.preferences.actionButtonUrl,
        cameraRollSuggestions: Boolean = extendedDetails.preferences.cameraRollSuggestionsEnabled
    ) {
        if (isSavingPrefs) return
        scope.launch {
            isSavingPrefs = true
            prefsError = null
            ProfileRepository.updateProfilePreferences(
                proModeEnabled = proMode,
                verifiedBadgeVisible = verifiedVisible,
                actionButtonLabel = actionLabel,
                actionButtonUrl = actionUrl,
                cameraRollSuggestionsEnabled = cameraRollSuggestions
            )
                .onSuccess { updated ->
                    extendedDetails = extendedDetails.copy(preferences = updated)
                }
                .onFailure { err ->
                    prefsError = err.message ?: "Settings could not be saved."
                }
            isSavingPrefs = false
        }
    }

    fun loadRelationships(type: String, refresh: Boolean) {
        if (currentUserId.isBlank() || relationshipLoading || (!refresh && relationshipLoadingMore)) return
        scope.launch {
            if (refresh) {
                relationshipLoading = true
                relationshipMembers = emptyList()
                relationshipHasMore = true
                relationshipError = null
            } else {
                relationshipLoadingMore = true
            }
            try {
                val offset = if (refresh) 0 else relationshipMembers.size
                val res = if (type == "friends") {
                    FriendsRepository.loadMyFriends(limit = 30, offset = offset)
                } else {
                    FriendsRepository.loadMemberFollowList(targetUserId = currentUserId, listType = type, limit = 30, offset = offset)
                }
                if (res.success) {
                    relationshipMembers = if (refresh) {
                        res.friends
                    } else {
                        val existing = relationshipMembers.map { it.userId }.toSet()
                        relationshipMembers + res.friends.filterNot { it.userId in existing }
                    }
                    relationshipHasMore = res.friends.size == 30
                } else {
                    relationshipError = res.error ?: "Could not load $type."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (err: Exception) {
                relationshipError = err.message ?: "Could not load $type."
            } finally {
                relationshipLoading = false
                relationshipLoadingMore = false
            }
        }
    }

    BackHandler(enabled = showMemoriesSettings || showProfileSettings || selectedTab != NexoProfileSectionTab.ALL) {
        when {
            showMemoriesSettings -> showMemoriesSettings = false
            showProfileSettings -> showProfileSettings = false
            else -> selectedTab = NexoProfileSectionTab.ALL
        }
    }

    when {
        showMemoriesSettings -> {
            NexoMemoriesSettingsSubScreen(
                cameraRollSuggestionsEnabled = extendedDetails.preferences.cameraRollSuggestionsEnabled,
                saving = isSavingPrefs,
                errorMessage = prefsError,
                onBack = { showMemoriesSettings = false },
                onToggleCameraRollSuggestions = { enabled ->
                    updatePreferences(cameraRollSuggestions = enabled)
                },
                onOpenMemoriesHub = {
                    showMemoriesSettings = false
                    onOpenMemoriesHub()
                }
            )
        }

        showProfileSettings -> {
            NexoFacebookProfileSettingsScreen(
                userId = currentUserId,
                profile = profile,
                displayName = displayName,
                preferences = extendedDetails.preferences,
                onBack = { showProfileSettings = false },
                onToggleVerifiedBadge = { enabled -> updatePreferences(verifiedVisible = enabled) },
                onToggleProMode = { enabled -> updatePreferences(proMode = enabled) },
                onOpenEditHighlights = { showManageHighlightsDialog = true },
                onOpenProfileStatus = { showProfileStatusDialog = true },
                onOpenActionButtonDialog = { showActionButtonDialog = true },
                onOpenArchive = { showArchiveDialog = true },
                onOpenViewAs = { showViewAsDialog = true },
                onOpenActivityLog = { showActivityLogDialog = true },
                onOpenReviewPostsAndTags = { showReviewQueueDialog = true },
                onOpenPrivacyCenter = {
                    showProfileSettings = false
                    onOpenPrivacySettings()
                },
                onOpenDiscover = {
                    showProfileSettings = false
                    onOpenDiscover()
                },
                onOpenFanEngagement = { showFanEngagementDialog = true }
            )
        }

        else -> {
            val onlineFriendIds = onlineMap.filterValues { it }.keys
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .nexoResponsiveWidth(maxWidth = 1080.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
            ) {
                NexoFacebookProfileCoverHero(
                    profile = profile,
                    userId = currentUserId,
                    displayName = displayName,
                    activeNote = extendedDetails.note,
                    preferences = extendedDetails.preferences,
                    onOpenDrawer = onOpenDrawer,
                    onOpenFeed = onOpenFeed,
                    onOpenDiscover = onOpenDiscover,
                    onOpenProfileSettings = { showProfileSettings = true },
                    onEditCoverPhoto = { onEditPhotoTarget("cover") },
                    onEditProfilePhoto = { onEditPhotoTarget("profile") },
                    onEditNote = { showNoteDialog = true },
                    onOpenAccountSwitcher = { showAccountSwitcherDialog = true }
                )

                NexoFacebookProfileIdentitySection(
                    profile = profile,
                    privateInfo = privateInfo,
                    counts = counts,
                    experienceItems = extendedDetails.experienceItems,
                    friends = friends,
                    onOpenFriends = onOpenFriends,
                    onOpenFollowersDialog = {
                        relationshipListType = "followers"
                        relationshipSearchQuery = ""
                        loadRelationships("followers", refresh = true)
                    },
                    onEditProfile = onEditProfile
                )

                NexoFacebookProfileActionButtons(
                    preferences = extendedDetails.preferences,
                    onOpenDashboard = { showDashboardDialog = true },
                    onClickCustomAction = {
                        validateHttpProfileUrl(extendedDetails.preferences.actionButtonUrl)?.let { safeUrl ->
                            runCatching { uriHandler.openUri(safeUrl) }
                        } ?: run { showActionButtonDialog = true }
                    },
                    onAddToStory = onCreateStory,
                    onEditProfile = onEditProfile,
                    onOpenProfileSettings = { showProfileSettings = true }
                )

                if (isLoading && profile == null) {
                    NexoLoadingState(
                        message = "Loading profile…",
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    )
                } else if (loadError != null && profile == null) {
                    Box(Modifier.padding(16.dp)) {
                        NexoErrorState(
                            message = loadError.orEmpty(),
                            onRetry = { reloadNonce++ }
                        )
                    }
                }

                NexoFacebookProfileTabsRow(
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )

                Spacer(Modifier.height(8.dp))

                when (selectedTab) {
                    NexoProfileSectionTab.ALL -> {
                        NexoFacebookProfileDetailsSection(
                            profile = profile,
                            privateInfo = privateInfo,
                            privacy = privacy,
                            links = extendedDetails.links,
                            experienceItems = extendedDetails.experienceItems,
                            onEditProfile = onEditProfile,
                            onOpenSeeMoreDetails = { showSeeMoreDetailsDialog = true },
                            onOpenLink = { safeUrl ->
                                runCatching { uriHandler.openUri(safeUrl) }
                            },
                            onAddOrEditLink = { link ->
                                editingLink = link
                                showLinkDialog = true
                            },
                            onAddOrEditExperience = { type, item ->
                                experienceDialogType = type
                                editingExperience = item
                                showExperienceDialog = true
                            }
                        )

                        Spacer(Modifier.height(8.dp))

                        NexoFacebookProfileFriendsStrip(
                            friends = friends,
                            totalFriendsCount = counts.friendsCount,
                            onlineFriendIds = onlineFriendIds,
                            onOpenFriends = onOpenFriends,
                            onOpenMemberProfile = onOpenMemberProfile
                        )

                        Spacer(Modifier.height(8.dp))

                        NexoFacebookProfileHighlightsStrip(
                            featuredItems = featuredItems,
                            onManageHighlights = { showManageHighlightsDialog = true },
                            onClickFeatured = { item ->
                                when (item.itemType) {
                                    "photo", "album" -> {
                                        item.asViewerMedia()?.let { selectedFeaturedMedia = it }
                                    }
                                    "post" -> {
                                        val pid = item.sourcePostId ?: item.sourceId
                                        if (pid.isNotBlank()) onOpenPost(pid)
                                    }
                                }
                            }
                        )

                        Spacer(Modifier.height(8.dp))

                        val activeFilterLabel = when (postFilterMode) {
                            "photos" -> "Photos"
                            "videos" -> "Videos"
                            "text" -> "Text posts"
                            else -> null
                        }

                        NexoFacebookProfileTimelineComposerBlock(
                            userId = currentUserId,
                            displayName = displayName,
                            profilePhotoUrl = profile?.profilePhotoUrl,
                            activeFilterLabel = activeFilterLabel,
                            onCreatePost = onCreatePost,
                            onCreateReel = { showLocalReelCreator = true },
                            onGoLive = onGoLive,
                            onOpenFilters = { showFiltersDialog = true },
                            onOpenManagePosts = { showManagePostsDialog = true }
                        )

                        if (activeFilterLabel != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Filtered: $activeFilterLabel",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Clear",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { postFilterMode = "all" }
                                    )
                                }
                            }
                        }

                        if (currentUserId.isNotBlank()) {
                            key(accountSlotId, currentUserId, timelineRefreshNonce, postFilterMode) {
                                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    NexoProfileTimeline(
                                        memberUserId = currentUserId,
                                        isOwnProfile = true,
                                        loadMemberPostsPage = { uid, limit, offset ->
                                            val raw = PostsRepository.loadMemberPosts(uid, limit, offset)
                                            if (!raw.success || postFilterMode == "all") {
                                                raw
                                            } else {
                                                val filtered = raw.posts.filter { post ->
                                                    val attachments = PostsRepository.loadPostAttachments(post.postId)
                                                        .getOrDefault(emptyList())
                                                    when (postFilterMode) {
                                                        "photos" -> attachments.any { it.mediaType == "image" }
                                                        "videos" -> attachments.any { it.mediaType == "video" }
                                                        "text" -> attachments.isEmpty()
                                                        else -> true
                                                    }
                                                }
                                                raw.copy(posts = filtered)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    NexoProfileSectionTab.REELS -> {
                        NexoFacebookProfileReelsTab(
                            selectedFilter = reelsFilter,
                            onSelectFilter = { reelsFilter = it },
                            onCreateReel = { showLocalReelCreator = true },
                            onOpenPost = onOpenPost,
                            refreshNonce = reelsRefreshNonce
                        )
                    }

                    NexoProfileSectionTab.PHOTOS -> {
                        if (currentUserId.isNotBlank()) {
                            NexoFacebookProfilePhotosTab(
                                userId = currentUserId,
                                profile = profile,
                                selectedFilter = photosFilter,
                                onSelectFilter = { photosFilter = it },
                                onEditProfilePhoto = { onEditPhotoTarget("profile") },
                                onEditCoverPhoto = { onEditPhotoTarget("cover") }
                            )
                        }
                    }

                    NexoProfileSectionTab.MEMORIES -> {
                        NexoFacebookProfileMemoriesTab(
                            userId = currentUserId,
                            preferences = extendedDetails.preferences,
                            onOpenMemoriesHub = onOpenMemoriesHub,
                            onOpenMemoriesSettings = { showMemoriesSettings = true },
                            onOpenPost = onOpenPost
                        )
                    }

                    NexoProfileSectionTab.EVENTS -> {
                        NexoFacebookProfileEventsTab(
                            onOpenCreateEvent = { onOpenEventsHub(true) },
                            onOpenEventsHub = { onOpenEventsHub(false) }
                        )
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Shared NexoAlertDialog workflows
    if (showNoteDialog) {
        NexoProfileNoteDialog(
            initialNote = extendedDetails.note?.takeIf { isProfileNoteActive(it) },
            onDismiss = { showNoteDialog = false },
            onSaved = { updatedNote ->
                extendedDetails = extendedDetails.copy(note = updatedNote)
                showNoteDialog = false
            }
        )
    }

    if (showLinkDialog) {
        NexoProfileLinkDialog(
            editingLink = editingLink,
            onDismiss = { showLinkDialog = false },
            onSaved = {
                showLinkDialog = false
                scope.launch { loadExtendedOnly(currentUserId) }
            }
        )
    }

    if (showExperienceDialog) {
        NexoProfileExperienceDialog(
            entryType = experienceDialogType,
            editingItem = editingExperience,
            onDismiss = { showExperienceDialog = false },
            onSaved = {
                showExperienceDialog = false
                scope.launch { loadExtendedOnly(currentUserId) }
            }
        )
    }

    if (showSeeMoreDetailsDialog) {
        NexoProfileSeeMoreDetailsDialog(
            profile = profile,
            privateInfo = privateInfo,
            links = extendedDetails.links,
            experienceItems = extendedDetails.experienceItems,
            onEditProfile = onEditProfile,
            onDismiss = { showSeeMoreDetailsDialog = false }
        )
    }

    if (showActionButtonDialog) {
        NexoProfileActionButtonDialog(
            preferences = extendedDetails.preferences,
            onDismiss = { showActionButtonDialog = false },
            onSaved = { updated ->
                extendedDetails = extendedDetails.copy(preferences = updated)
                showActionButtonDialog = false
            }
        )
    }

    if (showDashboardDialog) {
        NexoProfileDashboardDialog(
            counts = counts,
            preferences = extendedDetails.preferences,
            onDismiss = { showDashboardDialog = false },
            onToggleProMode = { enabled -> updatePreferences(proMode = enabled) }
        )
    }

    if (showFiltersDialog) {
        NexoProfilePostFiltersDialog(
            selectedFilterMode = postFilterMode,
            onSelectFilterMode = { postFilterMode = it },
            onDismiss = { showFiltersDialog = false }
        )
    }

    if (showManagePostsDialog && currentUserId.isNotBlank()) {
        NexoProfileManagePostsDialog(
            userId = currentUserId,
            onDismiss = { showManagePostsDialog = false },
            onPostsChanged = { timelineRefreshNonce++ }
        )
    }

    if (showManageHighlightsDialog && currentUserId.isNotBlank()) {
        NexoProfileHighlightsManagerDialog(
            memberUserId = currentUserId,
            initialItems = featuredItems,
            onDismiss = { showManageHighlightsDialog = false },
            onChanged = { featuredItems = it }
        )
    }

    if (showArchiveDialog) {
        NexoProfileArchiveDialog(
            onDismiss = { showArchiveDialog = false },
            onPostRestored = { timelineRefreshNonce++ }
        )
    }

    if (showViewAsDialog) {
        NexoProfileViewAsDialog(
            friends = friends,
            onDismiss = { showViewAsDialog = false }
        )
    }

    if (showActivityLogDialog && currentUserId.isNotBlank()) {
        NexoProfileActivityLogDialog(
            userId = currentUserId,
            onDismiss = { showActivityLogDialog = false }
        )
    }

    if (showReviewQueueDialog) {
        NexoProfileReviewQueueDialog(
            onDismiss = { showReviewQueueDialog = false }
        )
    }

    if (showProfileStatusDialog) {
        NexoProfileStatusDialog(
            privacy = privacy,
            preferences = extendedDetails.preferences,
            onOpenPrivacyCenter = {
                showProfileSettings = false
                onOpenPrivacySettings()
            },
            onDismiss = { showProfileStatusDialog = false }
        )
    }

    if (showFanEngagementDialog) {
        NexoProfileFanEngagementDialog(
            counts = counts,
            onDismiss = { showFanEngagementDialog = false }
        )
    }

    if (showAccountSwitcherDialog) {
        NexoProfileAccountSwitcherDialog(
            onSwitchAccount = onSwitchAccount,
            onAddAccount = onAddAccount,
            onDismiss = { showAccountSwitcherDialog = false }
        )
    }

    relationshipListType?.let { type ->
        NexoMemberRelationshipListDialog(
            memberName = displayName,
            listType = type,
            members = relationshipMembers,
            isLoading = relationshipLoading,
            isLoadingMore = relationshipLoadingMore,
            error = relationshipError,
            hasMore = relationshipHasMore,
            searchQuery = relationshipSearchQuery,
            onSearchQueryChange = { relationshipSearchQuery = it },
            onLoadMore = { loadRelationships(type, refresh = false) },
            onRetry = { loadRelationships(type, refresh = true) },
            onDismiss = { relationshipListType = null }
        )
    }

    if (showLocalReelCreator) {
        NexoReelCreatorDialog(
            onDismiss = { showLocalReelCreator = false },
            onPublished = {
                showLocalReelCreator = false
                reelsRefreshNonce++
                timelineRefreshNonce++
            }
        )
    }

    selectedFeaturedMedia?.let { media ->
        NexoMediaViewer(
            media = media,
            onDismiss = { selectedFeaturedMedia = null }
        )
    }
}
