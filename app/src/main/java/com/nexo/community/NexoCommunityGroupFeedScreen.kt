package com.nexo.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexoCommunityGroupFeedScreen(
    group: NexoGroupSummary,
    currentUserId: String? = PostsRepository.currentUserId(),
    fullScreenInsets: Boolean = true,
    onBack: () -> Unit,
    onOpenGroupChat: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val groupId = group.conversation.id
    val groupTitle = group.conversation.title?.takeIf { it.isNotBlank() } ?: "NEXO Group"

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
    var selectedTab by rememberSaveable(groupId, currentUserId) { mutableStateOf(NexoGroupFeedTab.DISCUSSION) }
    var refreshNonce by remember(groupId, currentUserId) { mutableIntStateOf(0) }
    var posts by remember(groupId, currentUserId) { mutableStateOf<List<NexoCommunityGroupPost>>(emptyList()) }
    var loading by remember(groupId, currentUserId) { mutableStateOf(true) }
    var errorMessage by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var statusBanner by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var working by remember(groupId, currentUserId) { mutableStateOf(false) }
    var inFlightReactionPostIds by remember(groupId, currentUserId) { mutableStateOf<Set<String>>(emptySet()) }

    var draftContent by rememberSaveable(groupId, currentUserId) { mutableStateOf("") }
    var draftAnnouncement by rememberSaveable(groupId, currentUserId) { mutableStateOf(false) }

    var showRulesDialog by rememberSaveable(groupId, currentUserId) { mutableStateOf(false) }
    var rulesSubmitError by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var commentsTarget by remember(groupId, currentUserId) { mutableStateOf<NexoCommunityGroupPost?>(null) }
    var deleteTarget by remember(groupId, currentUserId) { mutableStateOf<NexoCommunityGroupPost?>(null) }
    var deleteError by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }
    var reactionPickerPostId by remember(groupId, currentUserId) { mutableStateOf<String?>(null) }

    val effectiveRole = settings.myRole.ifBlank { group.myRole }
    val isAdmin = effectiveRole.equals("admin", ignoreCase = true)
    val showPendingTab = shouldShowNexoGroupPendingTab(effectiveRole, settings.requirePostApproval)

    BackHandler(onBack = onBack)

    val settingsKey = "$groupId:${currentUserId.orEmpty()}"

    LaunchedEffect(groupId, currentUserId, selectedTab, refreshNonce) {
        loading = true
        errorMessage = null
        try {
            if (loadedSettingsForKey != settingsKey) {
                CommunityGroupFeedRepository.loadSettings(groupId)
                    .onSuccess {
                        settings = it
                        loadedSettingsForKey = settingsKey
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Group settings could not be loaded."
                    }
            }
            val effectiveTab = if (
                selectedTab == NexoGroupFeedTab.PENDING &&
                !shouldShowNexoGroupPendingTab(
                    settings.myRole.ifBlank { group.myRole },
                    settings.requirePostApproval
                )
            ) {
                selectedTab = NexoGroupFeedTab.DISCUSSION
                NexoGroupFeedTab.DISCUSSION
            } else {
                selectedTab
            }
            CommunityGroupFeedRepository.loadPosts(groupId, effectiveTab)
                .onSuccess { posts = it }
                .onFailure { err ->
                    errorMessage = err.message ?: "Group feed could not be loaded."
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
        val validationError = validateNexoGroupPostContent(draftContent)
        if (validationError != null) {
            errorMessage = validationError
            return
        }
        if (working) return
        scope.launch {
            working = true
            errorMessage = null
            statusBanner = null
            try {
                CommunityGroupFeedRepository.createPost(
                    conversationId = groupId,
                    content = draftContent,
                    isAnnouncement = isAdmin && draftAnnouncement
                ).onSuccess { created ->
                    draftContent = ""
                    draftAnnouncement = false
                    val nextTab = if (created.approvalStatus == "pending") {
                        statusBanner = "Your post was submitted for group admin approval."
                        NexoGroupFeedTab.PENDING
                    } else {
                        statusBanner = "Published to $groupTitle."
                        NexoGroupFeedTab.DISCUSSION
                    }
                    if (selectedTab != nextTab) {
                        selectedTab = nextTab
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
                            NexoGroupModerationAction.APPROVE -> "Post approved and moved to Discussion."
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
                        if (onError != null) {
                            onError(msg)
                        } else {
                            errorMessage = msg
                        }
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
            .statusBarsPadding()
            .navigationBarsPadding()
    } else {
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    }

    Column(modifier = containerModifier) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to groups")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = groupTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            val memberWord = if (group.memberCount == 1) "member" else "members"
                            append("${group.memberCount} $memberWord")
                            append(" · ")
                            append(effectiveRole.replaceFirstChar { it.uppercase() })
                            if (settings.requirePostApproval) {
                                append(" · Admin approval")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = {
                    rulesSubmitError = null
                    showRulesDialog = true
                }) {
                    Icon(
                        Icons.Default.Gavel,
                        contentDescription = if (isAdmin) "Group rules and moderation settings" else "Group rules"
                    )
                }
                FilledTonalButton(
                    onClick = onOpenGroupChat,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Chat")
                }
            }
        }

        if (loading) {
            NexoLinearProgressIndicator(description = "Loading group feed")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (settings.groupRules.isNotBlank()) {
                item(key = "group-rules-banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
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
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Group rules",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = settings.groupRules,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item(key = "group-composer") {
                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Start a discussion",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        NexoOutlinedTextField(
                            value = draftContent,
                            onValueChange = {
                                if (it.length <= 5000) draftContent = it
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 5,
                            label = { Text("Write something to $groupTitle…") }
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
                                enabled = !working && draftContent.isNotBlank()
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

            if (showPendingTab) {
                item(key = "group-feed-tabs") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexoGroupFeedTab.entries.forEach { tab ->
                            FilterChip(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }

            statusBanner?.let { banner ->
                item(key = "group-status-banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                item(key = "group-error-banner") {
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!loading && posts.isEmpty() && errorMessage == null) {
                item(key = "group-feed-empty") {
                    NexoEmptyState(
                        title = if (selectedTab == NexoGroupFeedTab.PENDING) {
                            "No pending posts"
                        } else {
                            "No group posts yet"
                        },
                        message = if (selectedTab == NexoGroupFeedTab.PENDING) {
                            "Posts waiting for admin review will appear here."
                        } else {
                            "Be the first member to post a discussion, update, or announcement."
                        },
                        icon = Icons.Default.DynamicFeed
                    )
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

                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (post.isPinned || post.isAnnouncement || post.approvalStatus == "pending") {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (post.isPinned) {
                                        NexoGroupFeedBadge(
                                            text = "Pinned",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                                NexoAvatar(
                                    imageUrl = null,
                                    displayName = post.authorName,
                                    size = 40.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = post.authorName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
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
                                            tint = if (post.isPinned) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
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
                                style = MaterialTheme.typography.bodyMedium
                            )

                            if (post.approvalStatus == "approved") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (post.reactionCount == 1L) {
                                            "1 reaction"
                                        } else {
                                            "${post.reactionCount} reactions"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (post.commentCount == 1L) {
                                            "1 comment"
                                        } else {
                                            "${post.commentCount} comments"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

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
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Comment")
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
private fun NexoGroupFeedBadge(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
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
        title = {
            Text(if (isAdmin) "Group moderation & rules" else "Group rules")
        },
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
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = if (isAdmin) {
            {
                TextButton(enabled = !working, onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        } else {
            null
        }
    )
}

@Composable
private fun NexoGroupPostCommentsDialog(
    post: NexoCommunityGroupPost,
    onDismiss: () -> Unit,
    onCommentAdded: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var comments by remember(post.postId) { mutableStateOf<List<NexoCommunityGroupComment>>(emptyList()) }
    var loading by remember(post.postId) { mutableStateOf(true) }
    var submitting by remember(post.postId) { mutableStateOf(false) }
    var errorMessage by remember(post.postId) { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(post.postId) { mutableStateOf("") }

    suspend fun reload() {
        loading = true
        errorMessage = null
        try {
            CommunityGroupFeedRepository.loadComments(post.postId)
                .onSuccess { comments = it }
                .onFailure { err -> errorMessage = err.message ?: "Comments could not be loaded." }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    LaunchedEffect(post.postId) { reload() }

    NexoAlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Comments") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (loading) {
                    NexoLinearProgressIndicator(description = "Loading comments")
                }
                errorMessage?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                if (!loading && comments.isEmpty() && errorMessage == null) {
                    Text(
                        text = "No comments yet. Start the conversation below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    comments.forEach { comment ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = comment.authorName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = comment.body,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                NexoOutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 2000) draft = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = 3,
                    label = { Text("Write a comment…") }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting && draft.isNotBlank(),
                onClick = {
                    val validation = validateNexoGroupCommentBody(draft)
                    if (validation != null) {
                        errorMessage = validation
                        return@Button
                    }
                    scope.launch {
                        submitting = true
                        errorMessage = null
                        try {
                            CommunityGroupFeedRepository.addComment(post.postId, draft)
                                .onSuccess {
                                    draft = ""
                                    onCommentAdded()
                                    reload()
                                }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Comment could not be posted."
                                }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } finally {
                            submitting = false
                        }
                    }
                }
            ) {
                Text(if (submitting) "Sending…" else "Send")
            }
        },
        dismissButton = {
            TextButton(enabled = !submitting, onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
