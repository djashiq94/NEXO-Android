package com.nexo.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private val FbGroupBlue = Color(0xFF0866FF)
private val FbGroupBlueSoft = Color(0xFFE7F3FF)
private val FbGroupBlueSoftDark = Color(0xFF263951)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexoCommunityGroupFeedScreen(
    group: NexoGroupSummary,
    currentUserId: String? = PostsRepository.currentUserId(),
    fullScreenInsets: Boolean = true,
    onBack: () -> Unit,
    onOpenGroupChat: () -> Unit,
    onOpenMemberProfile: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val groupId = group.conversation.id
    val groupTitle = group.conversation.title?.takeIf { it.isNotBlank() } ?: "NEXO Group"
    val settingsKey = "${currentUserId.orEmpty()}|$groupId"
    val dark = isSystemInDarkTheme()
    val surfaceBg = MaterialTheme.colorScheme.surface
    val neutralPillBg = if (dark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)
    val neutralPillFg = if (dark) Color(0xFFE4E6EB) else Color(0xFF050505)

    var settings by remember(groupId, currentUserId) {
        mutableStateOf(
            NexoCommunityGroupSettings(
                conversationId = groupId,
                requirePostApproval = false,
                groupRules = "",
                myRole = group.myRole
            )
        )
    }
    var loadedSettingsForKey by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var selectedDetailTab by rememberSaveable(groupId, currentUserId) {
        mutableStateOf(NexoGroupDetailTab.FEED)
    }
    var refreshNonce by remember(groupId, currentUserId) { mutableIntStateOf(0) }
    var posts by remember(groupId, currentUserId) { mutableStateOf<List<NexoCommunityGroupPost>>(emptyList()) }
    var groupCoverUrl by remember(groupId) { mutableStateOf<String?>(null) }
    var members by remember(groupId) { mutableStateOf<List<NexoGroupMemberDetails>>(emptyList()) }
    var membersLoading by remember(groupId) { mutableStateOf(false) }
    var myProfile by remember(currentUserId) { mutableStateOf<NexoProfile?>(null) }

    var loading by remember(groupId, currentUserId) { mutableStateOf(true) }
    var working by remember(groupId, currentUserId) { mutableStateOf(false) }
    var errorMessage by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var statusBanner by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var inFlightReactionPostIds by remember(groupId, currentUserId) { mutableStateOf<Set<String>>(emptySet()) }

    var draftContent by rememberSaveable(groupId, currentUserId) { mutableStateOf("") }
    var draftAnnouncement by rememberSaveable(groupId, currentUserId) { mutableStateOf(false) }
    var composerExpanded by rememberSaveable(groupId, currentUserId) { mutableStateOf(false) }
    var showRulesDialog by rememberSaveable(groupId, currentUserId) { mutableStateOf(false) }
    var rulesSubmitError by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var commentsTarget by remember(groupId, currentUserId) { mutableStateOf<NexoCommunityGroupPost?>(null) }
    var deleteTarget by remember(groupId, currentUserId) { mutableStateOf<NexoCommunityGroupPost?>(null) }
    var deleteError by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var reactionPickerPostId by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }

    val effectiveRole = settings.myRole.ifBlank { group.myRole }
    val isAdmin = effectiveRole.trim().equals("admin", ignoreCase = true)
    val showPendingTab = shouldShowNexoGroupPendingTab(
        myRole = effectiveRole,
        requirePostApproval = settings.requirePostApproval
    )
    val visibleTabs = remember(showPendingTab) { filterVisibleGroupDetailTabs(showPendingTab) }
    val activeDetailTab = if (selectedDetailTab == NexoGroupDetailTab.PENDING && !showPendingTab) {
        NexoGroupDetailTab.FEED
    } else {
        selectedDetailTab
    }
    val memberPhotoMap = remember(members, currentUserId, myProfile) {
        buildGroupMembersPhotoMap(members, currentUserId, myProfile)
    }

    BackHandler(onBack = onBack)

    // Load group hero metadata (cover photo, members, current user profile) alongside posts.
    LaunchedEffect(groupId, currentUserId, refreshNonce) {
        coroutineScope {
            launch {
                val path = group.conversation.avatarPath?.takeIf { it.isNotBlank() }
                if (path != null) {
                    groupCoverUrl = try {
                        GroupRepository.getMyGroupAvatarSignedUrl(groupId, path)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    groupCoverUrl = null
                }
            }
            launch {
                membersLoading = true
                try {
                    members = GroupRepository.loadGroupMembers(groupId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Graceful fallback: hero & author rows degrade to initials cleanly.
                } finally {
                    membersLoading = false
                }
            }
            launch {
                if (currentUserId != null && myProfile == null) {
                    myProfile = try {
                        ProfileRepository.loadCurrentProfile()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                }
            }
        }
    }

    LaunchedEffect(groupId, currentUserId, activeDetailTab, refreshNonce) {
        loading = true
        errorMessage = null
        try {
            val resolvedSettings = if (loadedSettingsForKey == settingsKey) {
                settings
            } else {
                CommunityGroupFeedRepository.loadSettings(groupId)
                    .onSuccess {
                        settings = it
                        loadedSettingsForKey = settingsKey
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Group settings could not be loaded."
                    }
                    .getOrNull()
            }
            val currentSettings = resolvedSettings ?: settings
            if (activeDetailTab == NexoGroupDetailTab.FEED || activeDetailTab == NexoGroupDetailTab.PENDING) {
                val canViewPending = shouldShowNexoGroupPendingTab(
                    myRole = currentSettings.myRole.ifBlank { group.myRole },
                    requirePostApproval = currentSettings.requirePostApproval
                )
                val effectiveFeedTab = if (activeDetailTab == NexoGroupDetailTab.PENDING && canViewPending) {
                    NexoGroupFeedTab.PENDING
                } else {
                    NexoGroupFeedTab.DISCUSSION
                }
                CommunityGroupFeedRepository.loadPosts(groupId, effectiveFeedTab)
                    .onSuccess { posts = it }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Group feed could not be loaded."
                    }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    fun requestRefresh() {
        refreshNonce += 1
    }

    fun publishPost() {
        if (working) return
        val validation = validateNexoGroupPostContent(draftContent)
        if (validation != null) {
            errorMessage = validation
            return
        }
        scope.launch {
            working = true
            errorMessage = null
            statusBanner = null
            try {
                CommunityGroupFeedRepository.createPost(
                    conversationId = groupId,
                    content = draftContent,
                    isAnnouncement = isAdmin && draftAnnouncement
                ).onSuccess { result ->
                    draftContent = ""
                    draftAnnouncement = false
                    composerExpanded = false
                    val nextTab = if (result.approvalStatus == "pending") {
                        statusBanner = "Your post was submitted for group admin approval."
                        NexoGroupDetailTab.PENDING
                    } else {
                        statusBanner = "Published to $groupTitle."
                        NexoGroupDetailTab.FEED
                    }
                    if (selectedDetailTab != nextTab) {
                        selectedDetailTab = nextTab
                    } else {
                        requestRefresh()
                    }
                }.onFailure { err ->
                    errorMessage = err.message ?: "Could not publish group post."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                working = false
            }
        }
    }

    fun performModeration(
        post: NexoCommunityGroupPost,
        action: NexoGroupModerationAction,
        onError: ((String) -> Unit)? = null,
        onSuccessExtra: (() -> Unit)? = null
    ) {
        if (working) return
        scope.launch {
            working = true
            errorMessage = null
            statusBanner = null
            try {
                CommunityGroupFeedRepository.moderatePost(post.postId, action)
                    .onSuccess {
                        statusBanner = when (action) {
                            NexoGroupModerationAction.APPROVE -> "Post approved and moved to Feed."
                            NexoGroupModerationAction.REJECT -> "Pending post rejected."
                            NexoGroupModerationAction.PIN -> "Post pinned to the top of the group."
                            NexoGroupModerationAction.UNPIN -> "Post unpinned."
                            NexoGroupModerationAction.DELETE -> "Post removed."
                        }
                        onSuccessExtra?.invoke()
                        requestRefresh()
                    }
                    .onFailure { err ->
                        val msg = err.message ?: "Moderation action failed."
                        if (onError != null) onError(msg) else errorMessage = msg
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                working = false
            }
        }
    }

    fun reactToPost(postId: String, reaction: String) {
        if (postId in inFlightReactionPostIds) return
        inFlightReactionPostIds = inFlightReactionPostIds + postId
        scope.launch {
            try {
                CommunityGroupFeedRepository.toggleReaction(postId, reaction)
                    .onSuccess { result ->
                        posts = applyNexoGroupPostReactionUpdate(posts, postId, result)
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Could not update reaction."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                inFlightReactionPostIds = inFlightReactionPostIds - postId
            }
        }
    }

    val containerModifier = if (fullScreenInsets) {
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    } else {
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    }

    Column(modifier = containerModifier) {
        if (loading) {
            NexoLinearProgressIndicator(description = "Loading group feed")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Facebook Group Hero Cover + Overlapping Member Stack + Actions + Tabs
            item(key = "facebook-group-hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(surfaceBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF0866FF),
                                        Color(0xFF1D4ED8),
                                        Color(0xFF0F172A)
                                    )
                                )
                            )
                    ) {
                        if (!groupCoverUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = groupCoverUrl,
                                contentDescription = "$groupTitle cover",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Subtle dark gradient scrims for crisp contrast
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                                    )
                                )
                        )

                        // Translucent Top Header Overlay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (fullScreenInsets) Modifier.statusBarsPadding() else Modifier)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GroupHeroFrostedButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to groups",
                                onClick = onBack
                            )
                            Spacer(Modifier.weight(1f))
                            GroupHeroFrostedButton(
                                icon = Icons.Default.Refresh,
                                contentDescription = "Refresh group",
                                onClick = ::requestRefresh
                            )
                            GroupHeroFrostedButton(
                                icon = Icons.Default.Gavel,
                                contentDescription = if (isAdmin) "Group rules and moderation settings" else "Group rules",
                                onClick = {
                                    rulesSubmitError = null
                                    showRulesDialog = true
                                }
                            )
                        }

                        // Bottom-left Group privacy pill
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Private NEXO Group",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Group Title, Metadata, Description & Member Avatar Stack
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = groupTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildGroupHeroSubtitle(
                                memberCount = group.memberCount,
                                role = effectiveRole,
                                requirePostApproval = settings.requirePostApproval
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                        group.conversation.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Overlapping Member Avatars Strip
                        if (members.isNotEmpty()) {
                            val stackMembers = members.take(5)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        onClickLabel = "View group members",
                                        role = Role.Button
                                    ) { selectedDetailTab = NexoGroupDetailTab.MEMBERS }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width((30 + (stackMembers.size - 1) * 18).dp)
                                        .height(30.dp)
                                ) {
                                    stackMembers.forEachIndexed { idx, member ->
                                        val memberName = resolveGroupMemberDisplayName(
                                            member = member,
                                            currentUserId = currentUserId,
                                            currentUserProfile = myProfile
                                        )
                                        Box(
                                            modifier = Modifier
                                                .offset(x = (idx * 18).dp)
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(surfaceBg)
                                                .padding(1.5.dp)
                                        ) {
                                            NexoMessengerMemberAvatar(
                                                userId = member.membership.userId,
                                                displayName = memberName,
                                                rawPhotoPath = memberPhotoMap[member.membership.userId],
                                                size = 27.dp
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (group.memberCount > stackMembers.size) {
                                        "${formatCompactProfileCount(group.memberCount.toLong())} members"
                                    } else {
                                        "See all members"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Facebook Dual Action Row: Joined ✓ + Chat (Primary Blue)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = neutralPillBg,
                                contentColor = neutralPillFg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable(
                                        onClickLabel = "Group about and rules",
                                        role = Role.Button
                                    ) { selectedDetailTab = NexoGroupDetailTab.RULES }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Joined",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            NexoPrimaryButton(
                                text = "Chat",
                                onClick = onOpenGroupChat,
                                containerColor = FbGroupBlue,
                                contentColor = Color.White,
                                leadingIcon = {
                                    Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                    // Facebook Pill Tab Row: Feed | Pending (if admin/approval) | Members | About & Rules
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleTabs.forEach { tab ->
                            val isSelected = activeDetailTab == tab
                            val pillBg = when {
                                isSelected && dark -> FbGroupBlueSoftDark
                                isSelected -> FbGroupBlueSoft
                                else -> Color.Transparent
                            }
                            val pillFg = when {
                                isSelected && dark -> NexoColors.BrandBlueDark
                                isSelected -> FbGroupBlue
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                color = pillBg,
                                contentColor = pillFg,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .semantics { selected = isSelected }
                                    .clickable(
                                        onClickLabel = "Show ${tab.label}",
                                        role = Role.Tab
                                    ) { selectedDetailTab = tab }
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
            }

            statusBanner?.let { banner ->
                item(key = "group-status-banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (dark) FbGroupBlueSoftDark else FbGroupBlueSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dark) NexoColors.BrandBlueDark else FbGroupBlue,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                item(key = "group-error-banner") {
                    Box(Modifier.padding(horizontal = 12.dp)) {
                        NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Tab Contents
            when (activeDetailTab) {
                NexoGroupDetailTab.FEED, NexoGroupDetailTab.PENDING -> {
                    if (activeDetailTab == NexoGroupDetailTab.FEED && settings.groupRules.isNotBlank()) {
                        item(key = "group-rules-banner") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = surfaceBg,
                                border = BorderStroke(
                                    0.75.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .clickable { selectedDetailTab = NexoGroupDetailTab.RULES }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Gavel,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = FbGroupBlue
                                        )
                                        Text(
                                            text = "Group rules",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = FbGroupBlue
                                        )
                                    }
                                    Text(
                                        text = settings.groupRules,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (activeDetailTab == NexoGroupDetailTab.FEED) {
                        item(key = "group-composer") {
                            Surface(
                                color = surfaceBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val ownName = myProfile?.let {
                                            fullDisplayName(it.firstName, it.lastName, it.username)
                                        } ?: "You"
                                        NexoMessengerMemberAvatar(
                                            userId = currentUserId,
                                            displayName = ownName,
                                            rawPhotoPath = myProfile?.profilePhotoUrl,
                                            size = 40.dp
                                        )
                                        Surface(
                                            color = neutralPillBg.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(22.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { composerExpanded = true }
                                        ) {
                                            Text(
                                                text = if (composerExpanded) "Start a discussion" else "Write something to $groupTitle…",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                            )
                                        }
                                    }

                                    if (composerExpanded || draftContent.isNotEmpty()) {
                                        NexoOutlinedTextField(
                                            value = draftContent,
                                            onValueChange = { if (it.length <= 5000) draftContent = it },
                                            modifier = Modifier.fillMaxWidth(),
                                            minLines = 2,
                                            maxLines = 6,
                                            label = { Text("Share an update with $groupTitle…") }
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            if (isAdmin) {
                                                FilterChip(
                                                    selected = draftAnnouncement,
                                                    onClick = { draftAnnouncement = !draftAnnouncement },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Default.Campaign,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = { Text("Announcement") }
                                                )
                                            } else {
                                                Text(
                                                    text = if (settings.requirePostApproval) {
                                                        "Reviewed by group admins"
                                                    } else {
                                                        "Visible to group members"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Button(
                                                onClick = ::publishPost,
                                                enabled = !working && draftContent.isNotBlank(),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = FbGroupBlue,
                                                    contentColor = Color.White
                                                ),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Post")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (!loading && posts.isEmpty() && errorMessage == null) {
                        item(key = "group-feed-empty") {
                            Box(Modifier.padding(16.dp)) {
                                NexoEmptyState(
                                    title = if (activeDetailTab == NexoGroupDetailTab.PENDING) {
                                        "No pending posts"
                                    } else {
                                        "No group posts yet"
                                    },
                                    message = if (activeDetailTab == NexoGroupDetailTab.PENDING) {
                                        "Posts waiting for admin review will appear here."
                                    } else {
                                        "Be the first member to post a discussion, update, or announcement."
                                    },
                                    icon = Icons.Default.DynamicFeed,
                                    expandToFill = false
                                )
                            }
                        }
                    } else {
                        items(posts, key = { it.postId }) { post ->
                            val capabilities = resolveNexoGroupPostModerationCapabilities(
                                myRole = effectiveRole,
                                isOwnPost = currentUserId != null && post.authorId == currentUserId,
                                approvalStatus = post.approvalStatus,
                                isPinned = post.isPinned
                            )
                            val activeReaction = NexoReactionKind.fromKey(post.viewerReaction)
                            val reactionInFlight = post.postId in inFlightReactionPostIds
                            val formattedTime = remember(post.createdAt) {
                                formatNexoLocalTimestamp(post.createdAt)
                            }
                            val isOwnAuthor = currentUserId != null && post.authorId == currentUserId
                            val authorPresence = rememberObservedPresenceStatus(
                                userId = post.authorId,
                                enabled = !isOwnAuthor
                            )

                            Surface(
                                color = surfaceBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (post.isPinned || post.isAnnouncement || post.approvalStatus == "pending") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (post.isPinned) {
                                                NexoGroupFeedBadge(
                                                    text = "Pinned",
                                                    containerColor = if (dark) FbGroupBlueSoftDark else FbGroupBlueSoft,
                                                    contentColor = if (dark) NexoColors.BrandBlueDark else FbGroupBlue
                                                )
                                            }
                                            if (post.isAnnouncement) {
                                                NexoGroupFeedBadge(
                                                    text = "Announcement",
                                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                                )
                                            }
                                            if (post.approvalStatus == "pending") {
                                                NexoGroupFeedBadge(
                                                    text = "Pending approval",
                                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = !isOwnAuthor) {
                                                    onOpenMemberProfile(post.authorId)
                                                },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            NexoMessengerMemberAvatar(
                                                userId = post.authorId,
                                                displayName = post.authorName,
                                                rawPhotoPath = memberPhotoMap[post.authorId],
                                                size = 42.dp,
                                                presenceStatus = if (!isOwnAuthor && authorPresence == NexoPresenceVisualStatus.ACTIVE) {
                                                    NexoPresenceVisualStatus.ACTIVE
                                                } else {
                                                    null
                                                },
                                                ringBackgroundColor = surfaceBg
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = post.authorName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                formattedTime?.let { stamp ->
                                                    Text(
                                                        text = stamp,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        if (capabilities.canPin || capabilities.canUnpin) {
                                            IconButton(
                                                enabled = !working,
                                                onClick = {
                                                    performModeration(
                                                        post,
                                                        if (post.isPinned) {
                                                            NexoGroupModerationAction.UNPIN
                                                        } else {
                                                            NexoGroupModerationAction.PIN
                                                        }
                                                    )
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Default.PushPin,
                                                    contentDescription = if (post.isPinned) "Unpin post" else "Pin post",
                                                    tint = if (post.isPinned) FbGroupBlue else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (capabilities.canDelete) {
                                            IconButton(
                                                enabled = !working,
                                                onClick = {
                                                    deleteError = null
                                                    deleteTarget = post
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Delete group post",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = post.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    if (post.approvalStatus == "approved") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                if (post.reactionCount > 0L) {
                                                    Text(
                                                        text = activeReaction?.emoji ?: "👍",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Text(
                                                    text = if (post.reactionCount == 1L) "1 reaction" else "${post.reactionCount} reactions",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = if (post.commentCount == 1L) "1 comment" else "${post.commentCount} comments",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }

                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .combinedClickable(
                                                            enabled = !reactionInFlight,
                                                            onClick = {
                                                                val targetReaction = activeReaction?.key ?: "like"
                                                                reactToPost(post.postId, targetReaction)
                                                            },
                                                            onLongClick = {
                                                                if (!reactionInFlight) {
                                                                    reactionPickerPostId = post.postId
                                                                }
                                                            }
                                                        )
                                                        .padding(vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (activeReaction != null) {
                                                        Text(text = activeReaction.emoji)
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            text = activeReaction.label,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = activeReaction.activeColor,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    } else {
                                                        Icon(
                                                            Icons.Default.ThumbUpOffAlt,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            text = "Like",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }

                                                NexoFloatingReactionDock(
                                                    visible = reactionPickerPostId == post.postId,
                                                    selectedReaction = post.viewerReaction,
                                                    onSelect = { reaction ->
                                                        reactToPost(post.postId, reaction)
                                                    },
                                                    onDismiss = { reactionPickerPostId = null }
                                                )
                                            }

                                            TextButton(
                                                onClick = { commentsTarget = post },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    Icons.Default.ChatBubbleOutline,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "Comment",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    } else if (capabilities.canApprove || capabilities.canReject) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { performModeration(post, NexoGroupModerationAction.APPROVE) },
                                                enabled = !working,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = FbGroupBlue,
                                                    contentColor = Color.White
                                                ),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Approve")
                                            }
                                            OutlinedButton(
                                                onClick = { performModeration(post, NexoGroupModerationAction.REJECT) },
                                                enabled = !working,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Reject")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                NexoGroupDetailTab.MEMBERS -> {
                    item(key = "group-members-header") {
                        Surface(color = surfaceBg, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "People (${group.memberCount})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = formatGroupInvitePolicyLabel(group.conversation.memberInvitePolicy),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (membersLoading && members.isEmpty()) {
                        item(key = "group-members-loading") {
                            NexoLoadingState(
                                message = "Loading group members…",
                                modifier = Modifier.fillMaxWidth().padding(24.dp)
                            )
                        }
                    } else if (members.isEmpty()) {
                        item(key = "group-members-empty") {
                            Box(Modifier.padding(16.dp)) {
                                NexoEmptyState(
                                    title = "Members list unavailable",
                                    message = "Tap refresh to reload group members.",
                                    icon = Icons.Default.People,
                                    expandToFill = false
                                )
                            }
                        }
                    } else {
                        items(members, key = { it.membership.userId }) { member ->
                            val isOwnMember = currentUserId != null && member.membership.userId == currentUserId
                            val memberName = resolveGroupMemberDisplayName(member, currentUserId, myProfile)
                            val presence = rememberObservedPresenceStatus(
                                userId = member.membership.userId,
                                enabled = !isOwnMember
                            )
                            val isMemberAdmin = member.membership.memberRole.equals("admin", ignoreCase = true)

                            Surface(
                                color = surfaceBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isOwnMember) {
                                        onOpenMemberProfile(member.membership.userId)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    NexoMessengerMemberAvatar(
                                        userId = member.membership.userId,
                                        displayName = memberName,
                                        rawPhotoPath = memberPhotoMap[member.membership.userId],
                                        size = 48.dp,
                                        presenceStatus = if (!isOwnMember && presence == NexoPresenceVisualStatus.ACTIVE) {
                                            NexoPresenceVisualStatus.ACTIVE
                                        } else {
                                            null
                                        },
                                        ringBackgroundColor = surfaceBg
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isOwnMember) "$memberName (You)" else memberName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isMemberAdmin) {
                                                NexoGroupFeedBadge(
                                                    text = "Admin",
                                                    containerColor = if (dark) FbGroupBlueSoftDark else FbGroupBlueSoft,
                                                    contentColor = if (dark) NexoColors.BrandBlueDark else FbGroupBlue
                                                )
                                            }
                                        }
                                        member.profile?.city?.takeIf { it.isNotBlank() }?.let { city ->
                                            Text(
                                                text = city,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (!isOwnMember) {
                                        Text(
                                            text = "Profile",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FbGroupBlue
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                NexoGroupDetailTab.RULES -> {
                    item(key = "group-about-and-rules") {
                        Surface(
                            color = surfaceBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "About this group",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = group.conversation.description?.takeIf { it.isNotBlank() }
                                        ?: "Private NEXO community group for discussion, updates, and shared conversations.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                GroupInfoRow(Icons.Default.Lock, "Private · Only members can see posts and chat")
                                GroupInfoRow(Icons.Default.Groups, formatGroupInvitePolicyLabel(group.conversation.memberInvitePolicy))
                                GroupInfoRow(
                                    Icons.Default.Gavel,
                                    if (settings.requirePostApproval) "Post approval required by admins" else "Instant member posting enabled"
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                Text(
                                    text = "Group rules",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = settings.groupRules.ifBlank {
                                        "No custom group rules have been set yet. Be kind, respectful, and keep discussions helpful."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isAdmin) {
                                    NexoPrimaryButton(
                                        text = "Manage rules & approval",
                                        onClick = {
                                            rulesSubmitError = null
                                            showRulesDialog = true
                                        },
                                        containerColor = FbGroupBlue,
                                        contentColor = Color.White,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "group-bottom-spacer") {
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showRulesDialog) {
        NexoGroupRulesAndModerationDialog(
            isAdmin = isAdmin,
            initialRequireApproval = settings.requirePostApproval,
            initialRules = settings.groupRules,
            working = working,
            submitError = rulesSubmitError,
            onClearError = { rulesSubmitError = null },
            onDismiss = {
                if (!working) {
                    showRulesDialog = false
                    rulesSubmitError = null
                }
            },
            onSave = { requireApproval, rulesText ->
                scope.launch {
                    working = true
                    rulesSubmitError = null
                    try {
                        CommunityGroupFeedRepository.updateSettings(
                            conversationId = groupId,
                            requirePostApproval = requireApproval,
                            groupRules = rulesText
                        ).onSuccess {
                            settings = settings.copy(
                                requirePostApproval = requireApproval,
                                groupRules = sanitizeNexoGroupRules(rulesText)
                            )
                            loadedSettingsForKey = settingsKey
                            showRulesDialog = false
                            rulesSubmitError = null
                            statusBanner = "Group moderation settings saved."
                        }.onFailure { err ->
                            rulesSubmitError = err.message ?: "Could not save group settings."
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } finally {
                        working = false
                    }
                }
            }
        )
    }

    commentsTarget?.let { targetPost ->
        NexoGroupPostCommentsDialog(
            post = targetPost,
            currentUserId = currentUserId,
            memberPhotoMap = memberPhotoMap,
            onOpenMemberProfile = onOpenMemberProfile,
            onDismiss = { commentsTarget = null },
            onCommentAdded = {
                posts = posts.map { existing ->
                    if (existing.postId == targetPost.postId) {
                        existing.copy(commentCount = existing.commentCount + 1L)
                    } else {
                        existing
                    }
                }
            }
        )
    }

    deleteTarget?.let { targetPost ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = {
                if (!working) {
                    deleteTarget = null
                    deleteError = null
                }
            },
            title = "Delete group post?",
            message = "This removes the post from the group discussion feed.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            destructive = true,
            loading = working,
            errorMessage = deleteError,
            onConfirm = {
                performModeration(
                    post = targetPost,
                    action = NexoGroupModerationAction.DELETE,
                    onError = { msg -> deleteError = msg },
                    onSuccessExtra = {
                        deleteTarget = null
                        deleteError = null
                    }
                )
            }
        )
    }
}

@Composable
private fun GroupHeroFrostedButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color.Black.copy(alpha = 0.44f),
        shape = CircleShape,
        modifier = Modifier
            .size(38.dp)
            .clickable(
                onClickLabel = contentDescription,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun GroupInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun NexoGroupFeedBadge(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun NexoGroupRulesAndModerationDialog(
    isAdmin: Boolean,
    initialRequireApproval: Boolean,
    initialRules: String,
    working: Boolean,
    submitError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Boolean, String) -> Unit
) {
    var requireApproval by rememberSaveable(initialRequireApproval) { mutableStateOf(initialRequireApproval) }
    var rules by rememberSaveable(initialRules) { mutableStateOf(initialRules) }

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isAdmin) "Group moderation & rules" else "Group rules") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                submitError?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                if (isAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Require post approval",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Member posts wait in Pending until a group admin approves them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = requireApproval,
                            onCheckedChange = {
                                onClearError()
                                requireApproval = it
                            },
                            enabled = !working
                        )
                    }
                    NexoOutlinedTextField(
                        value = rules,
                        onValueChange = {
                            if (it.length <= 2000) {
                                onClearError()
                                rules = it
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        label = { Text("Community rules (optional)") }
                    )
                } else {
                    Text(
                        text = initialRules.ifBlank { "No custom group rules have been set yet. Be respectful and stay on topic." },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            if (isAdmin) {
                Button(
                    enabled = !working,
                    onClick = { onSave(requireApproval, rules) }
                ) {
                    Text(if (working) "Saving…" else "Save")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = if (isAdmin) {
            {
                TextButton(enabled = !working, onClick = onDismiss) { Text("Cancel") }
            }
        } else {
            null
        }
    )
}

@Composable
private fun NexoGroupPostCommentsDialog(
    post: NexoCommunityGroupPost,
    currentUserId: String?,
    memberPhotoMap: Map<String, String?>,
    onOpenMemberProfile: (String) -> Unit,
    onDismiss: () -> Unit,
    onCommentAdded: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var comments by remember(post.postId) { mutableStateOf<List<NexoCommunityGroupComment>>(emptyList()) }
    var loading by remember(post.postId) { mutableStateOf(true) }
    var submitting by remember(post.postId) { mutableStateOf(false) }
    var errorMessage by remember(post.postId) { mutableStateOf<String?>(null) }
    var actionError by remember(post.postId) { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(post.postId) { mutableStateOf("") }
    var replyingTo by remember(post.postId) { mutableStateOf<NexoCommunityGroupComment?>(null) }
    var sortOrder by remember(post.postId) { mutableStateOf(NexoCommentSortOrder.MOST_RELEVANT) }
    var reactingIds by remember(post.postId) { mutableStateOf(emptySet<String>()) }
    var downvotingIds by remember(post.postId) { mutableStateOf(emptySet<String>()) }
    var viewerDisplayName by remember { mutableStateOf<String?>(null) }

    suspend fun reload() {
        loading = true
        errorMessage = null
        try {
            if (viewerDisplayName == null) {
                viewerDisplayName = runCatching {
                    val p = ProfileRepository.loadCurrentProfile()
                    listOf(p.firstName, p.lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { p.username }
                }.getOrNull()
            }
            val resV2 = CommunityGroupFeedRepository.loadCommentsV2(post.postId)
            if (resV2.isSuccess) {
                comments = resV2.getOrDefault(emptyList())
            } else {
                CommunityGroupFeedRepository.loadComments(post.postId)
                    .onSuccess { comments = it }
                    .onFailure { err -> errorMessage = err.message ?: "Comments could not be loaded." }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    LaunchedEffect(post.postId) { reload() }

    val mappedComments = remember(comments, sortOrder, post.authorId, currentUserId, memberPhotoMap) {
        val asPostComments = comments.map { c ->
            NexoPostComment(
                commentId = c.commentId,
                authorId = c.authorId,
                authorName = c.authorName,
                profilePhotoUrl = memberPhotoMap[c.authorId],
                body = c.body,
                createdAt = c.createdAt.orEmpty(),
                isOwnComment = c.isOwnComment || (currentUserId != null && c.authorId == currentUserId),
                parentCommentId = c.parentCommentId,
                reactionCount = c.reactionCount,
                viewerReaction = c.viewerReaction
            )
        }
        val extraMap = comments.associateBy(NexoCommunityGroupComment::commentId)
        sortPostComments(asPostComments, sortOrder).map { sorted ->
            val src = extraMap[sorted.commentId]
            NexoCommentUiItem(
                commentId = sorted.commentId,
                parentCommentId = sorted.parentCommentId,
                authorId = sorted.authorId,
                authorName = sorted.authorName,
                profilePhotoUrl = sorted.profilePhotoUrl,
                body = sorted.body,
                createdAt = sorted.createdAt,
                isOwnComment = sorted.isOwnComment,
                isPostAuthor = sorted.authorId == post.authorId,
                isVerified = false,
                isFollowingAuthor = true,
                reactionCount = sorted.reactionCount,
                viewerReaction = sorted.viewerReaction,
                viewerDownvoted = src?.viewerDownvoted == true,
                topReactions = listOfNotNull(sorted.viewerReaction)
            )
        }
    }

    fun submitGroupComment(bodyOverride: String? = null) {
        val rawBody = bodyOverride ?: draft
        val validation = validateNexoGroupCommentBody(rawBody)
        if (validation != null) {
            actionError = validation
            return
        }
        scope.launch {
            submitting = true
            actionError = null
            try {
                val parent = replyingTo
                val res = if (parent == null) {
                    CommunityGroupFeedRepository.addComment(post.postId, rawBody)
                } else {
                    CommunityGroupFeedRepository.addCommentReply(post.postId, parent.commentId, rawBody)
                }
                res.onSuccess {
                    if (bodyOverride == null) draft = ""
                    replyingTo = null
                    onCommentAdded()
                    reload()
                }.onFailure { err ->
                    actionError = err.message ?: "Comment could not be posted."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                submitting = false
            }
        }
    }

    NexoFacebookCommentsBottomSheet(
        postReactionCount = post.reactionCount,
        postShareCount = 0L,
        postTopReactions = listOfNotNull(post.viewerReaction),
        comments = mappedComments,
        sortOrder = sortOrder,
        onSortOrderChange = { sortOrder = it },
        isLoading = loading,
        isLoadingMore = false,
        hasMoreComments = false,
        commentsLoadError = errorMessage,
        olderCommentsLoadError = null,
        commentActionError = actionError,
        onRetryLoad = { scope.launch { reload() } },
        onLoadMore = {},
        viewerDisplayName = viewerDisplayName,
        draftText = draft,
        onDraftChange = { draft = it },
        replyingTo = replyingTo?.let { p -> mappedComments.firstOrNull { it.commentId == p.commentId } },
        onStartReply = { item ->
            val root = item.parentCommentId?.let { rId ->
                comments.firstOrNull { it.commentId == rId }
            } ?: comments.firstOrNull { it.commentId == item.commentId }
            replyingTo = root
            draft = prepareReplyDraftPrefix(draft, item.authorName)
        },
        onCancelReply = { replyingTo = null },
        onSendComment = { submitGroupComment() },
        onQuickStickerSend = { emoji -> submitGroupComment(emoji) },
        isSending = submitting,
        reactingCommentIds = reactingIds,
        downvotingCommentIds = downvotingIds,
        onToggleReaction = { item, reaction ->
            if (item.commentId !in reactingIds) {
                reactingIds = reactingIds + item.commentId
                scope.launch {
                    try {
                        CommunityGroupFeedRepository.toggleCommentReaction(item.commentId, reaction)
                            .onSuccess { res ->
                                comments = comments.map { c ->
                                    if (c.commentId == item.commentId) {
                                        c.copy(
                                            reactionCount = res.reactionCount,
                                            viewerReaction = res.viewerReaction
                                        )
                                    } else c
                                }
                            }
                            .onFailure { err -> actionError = err.message ?: "Reaction failed." }
                    } finally {
                        reactingIds = reactingIds - item.commentId
                    }
                }
            }
        },
        onToggleDownvote = { item ->
            if (item.commentId !in downvotingIds) {
                downvotingIds = downvotingIds + item.commentId
                scope.launch {
                    try {
                        CommunityGroupFeedRepository.toggleCommentDownvote(item.commentId)
                            .onSuccess { res ->
                                comments = comments.map { c ->
                                    if (c.commentId == item.commentId) c.copy(viewerDownvoted = res.viewerDownvoted)
                                    else c
                                }
                            }
                            .onFailure { err -> actionError = err.message ?: "Feedback failed." }
                    } finally {
                        downvotingIds = downvotingIds - item.commentId
                    }
                }
            }
        },
        onOpenMemberProfile = { authorId ->
            if (authorId != currentUserId) {
                onDismiss()
                onOpenMemberProfile(authorId)
            }
        },
        onDismiss = onDismiss
    )
}
