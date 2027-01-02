package com.nexo.community

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexoShortVideoScreen(
    onOpenMemberProfile: (String) -> Unit,
    onOpenPost: (String) -> Unit
) {
    val context = LocalContext.current
    val accountSlotId = remember { NexoSupabase.activeAccountSlotId() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val currentUserId = remember { MessagingRepository.currentUserId() }
    var reelEditTarget by remember { mutableStateOf<NexoShortVideoItem?>(null) }
    var reelDeleteTarget by remember { mutableStateOf<NexoShortVideoItem?>(null) }
    var savingReelId by remember { mutableStateOf<String?>(null) }
    var deletingReelId by remember { mutableStateOf<String?>(null) }
    var reelEditError by remember { mutableStateOf<String?>(null) }
    var reelDeleteError by remember { mutableStateOf<String?>(null) }
    var feedScope by rememberSaveable { mutableStateOf("all") }
    var lastRequestedFeedScope by rememberSaveable { mutableStateOf<String?>(null) }
    var savedFeedFirstVisibleIndex by rememberSaveable { mutableIntStateOf(0) }
    var savedFeedScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    var isRestoringFeedPosition by remember {
        mutableStateOf(lastRequestedFeedScope == feedScope && savedFeedFirstVisibleIndex > 0)
    }
    var videos by remember { mutableStateOf(emptyList<NexoShortVideoItem>()) }
    var nextVideoOffset by remember(feedScope) { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var activeIndex by remember { mutableStateOf(0) }
    var isMuted by rememberSaveable { mutableStateOf(true) }
    var commentsTarget by remember { mutableStateOf<NexoShortVideoItem?>(null) }
    var shareTarget by remember { mutableStateOf<NexoShortVideoItem?>(null) }
    var reportTarget by remember { mutableStateOf<NexoShortVideoItem?>(null) }
    var showReelCreator by remember { mutableStateOf(false) }
    var showLibraryOverlay by rememberSaveable { mutableStateOf(false) }
    var reelSearchVisible by rememberSaveable { mutableStateOf(false) }
    var reelSearchQuery by rememberSaveable { mutableStateOf("") }
    var savedReelIds by remember(accountSlotId) {
        mutableStateOf(NexoReelsLibraryStore.getSavedIds(context, accountSlotId))
    }
    var sharedReelIds by remember(accountSlotId) {
        mutableStateOf(NexoReelsLibraryStore.getSharedIds(context, accountSlotId))
    }
    var watchedReelIds by remember(accountSlotId) {
        mutableStateOf(NexoReelsLibraryStore.getWatchedIds(context, accountSlotId))
    }
    var cellularDataSaverOn by remember(accountSlotId) {
        mutableStateOf(NexoReelsLibraryStore.isDataSaverOn(context, accountSlotId))
    }
    var followedCreatorIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var followingBusyIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var reactingVideoIds by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(activeIndex, videos.size) {
        videos.getOrNull(activeIndex)?.let { current ->
            if (current.postId !in watchedReelIds) {
                watchedReelIds = NexoReelsLibraryStore.recordWatchedId(context, accountSlotId, current.postId)
            }
        }
    }

    suspend fun loadPage(reset: Boolean, scrollToTop: Boolean = reset) {
        if (reset) {
            isLoading = true
            isLoadingMore = false
            hasMore = true
            errorMessage = null
            loadMoreError = null
            videos = emptyList()
            activeIndex = 0
        } else {
            if (isLoading || isLoadingMore || !hasMore) return
            isLoadingMore = true
            loadMoreError = null
        }

        try {
            if (reset && scrollToTop) listState.scrollToItem(0)
            val offset = if (reset) 0 else nextVideoOffset
            val result = ShortVideoRepository.loadVideos(
                scope = feedScope,
                limit = 20,
                offset = offset
            )
            if (result.isSuccess) {
                val serverPage = result.getOrDefault(emptyList())
                videos = appendUniqueNexoItemsByKey(
                    existing = if (reset) emptyList() else videos,
                    incoming = serverPage
                ) { it.videoAttachmentId }
                nextVideoOffset = advanceNexoPageOffset(offset, serverPage.size)
                hasMore = serverPage.size == 20
                errorMessage = null
            } else {
                val message = result.exceptionOrNull()?.message
                    ?.takeIf { it.isNotBlank() }
                    ?: "Videos couldn't be loaded. Check your connection and try again."
                if (reset) {
                    errorMessage = message
                    hasMore = false
                } else {
                    loadMoreError = message
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            val message = exception.message?.takeIf { it.isNotBlank() }
                ?: "Videos couldn't be loaded. Check your connection and try again."
            if (reset) {
                errorMessage = message
                hasMore = false
            } else {
                loadMoreError = message
            }
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(feedScope) {
        val resetScroll = shouldResetNexoFeedScroll(lastRequestedFeedScope, feedScope)
        val restoreIndex = if (resetScroll) 0 else savedFeedFirstVisibleIndex
        val restoreOffset = if (resetScroll) 0 else savedFeedScrollOffset
        isRestoringFeedPosition = !resetScroll && restoreIndex > 0
        if (resetScroll) {
            savedFeedFirstVisibleIndex = 0
            savedFeedScrollOffset = 0
        }
        lastRequestedFeedScope = feedScope

        try {
            loadPage(reset = true, scrollToTop = resetScroll)
            if (isRestoringFeedPosition) {
                var restorePages = 0
                while (
                    videos.size <= restoreIndex &&
                    hasMore &&
                    loadMoreError == null &&
                    restorePages < NEXO_FEED_SCROLL_RESTORE_MAX_PAGES
                ) {
                    val previousSize = videos.size
                    loadPage(reset = false)
                    restorePages += 1
                    if (videos.size <= previousSize) break
                }
                if (videos.isNotEmpty()) {
                    listState.scrollToItem(restoreIndex.coerceAtMost(videos.lastIndex), restoreOffset)
                }
            }
        } finally {
            isRestoringFeedPosition = false
        }
    }

    LaunchedEffect(listState, feedScope) {
        snapshotFlow {
            Triple(
                listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset,
                videos.size,
                hasMore
            )
        }.collect { (position, count, more) ->
            val (index, offset) = position
            activeIndex = index
            if (!isRestoringFeedPosition && (!isLoading || videos.isNotEmpty())) {
                savedFeedFirstVisibleIndex = index
                savedFeedScrollOffset = offset
            }
            if (
                !isRestoringFeedPosition &&
                count > 0 &&
                more &&
                index >= count - 3 &&
                !isLoading &&
                !isLoadingMore &&
                loadMoreError == null
            ) {
                loadPage(reset = false)
            }
        }
    }

    val foldLayout = LocalNexoFoldLayoutInfo.current
    val tabletopMode = foldLayout.posture == NexoFoldPosture.TABLETOP && foldLayout.isSeparating
    val videoContent: @Composable BoxScope.() -> Unit = {
        when {
            isLoading && videos.isEmpty() -> {
                NexoMediaLoadingPlaceholder(
                    modifier = Modifier.align(Alignment.Center),
                    description = "Loading videos",
                    containerColor = Color.Transparent,
                    indicatorColor = Color.White,
                    shape = RoundedCornerShape(0.dp),
                    message = "Loading videos…",
                    messageColor = Color.White
                )
            }

            videos.isEmpty() && errorMessage != null -> {
                NexoErrorState(
                    message = errorMessage.orEmpty(),
                    onRetry = { scope.launch { loadPage(reset = true) } },
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
            }
            videos.isEmpty() -> {
                NexoEmptyState(
                    title = "No videos to show",
                    message = "Short videos from your community will appear here.",
                    icon = Icons.Default.PlayArrow,
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
            }
            else -> {
                val filteredVideos = remember(videos, reelSearchQuery) {
                    val q = reelSearchQuery.trim()
                    if (q.isEmpty()) videos
                    else videos.filter {
                        it.authorName.contains(q, ignoreCase = true) ||
                            it.content.contains(q, ignoreCase = true) ||
                            it.username.orEmpty().contains(q, ignoreCase = true)
                    }
                }
                if (filteredVideos.isEmpty()) {
                    NexoEmptyState(
                        title = "No matching reels",
                        message = "Try another keyword or clear your search.",
                        icon = Icons.Default.PlayArrow,
                        modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(24.dp)
                    )
                } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    flingBehavior = rememberSnapFlingBehavior(listState),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    itemsIndexed(filteredVideos, key = { _, item -> item.videoAttachmentId }) { index, item ->
                        NexoShortVideoPage(
                            item = item,
                            isActive = index == activeIndex && !showLibraryOverlay,
                            isMuted = isMuted,
                            isOwnReel = item.authorId == currentUserId,
                            isSaved = item.postId in savedReelIds,
                            isFollowingCreator = item.authorId in followedCreatorIds,
                            isFollowBusy = item.authorId in followingBusyIds,
                            onToggleMute = { isMuted = !isMuted },
                            onToggleSave = {
                                savedReelIds = NexoReelsLibraryStore.toggleSavedId(context, accountSlotId, item.postId)
                            },
                            onToggleFollow = {
                                val creatorId = item.authorId
                                if (creatorId !in followingBusyIds && creatorId != currentUserId) {
                                    scope.launch {
                                        followingBusyIds = followingBusyIds + creatorId
                                        try {
                                            val currentlyFollowing = creatorId in followedCreatorIds
                                            val res = if (currentlyFollowing) {
                                                ProfileRepository.unfollowUser(creatorId)
                                            } else {
                                                ProfileRepository.followUser(creatorId)
                                            }
                                            if (res.success) {
                                                followedCreatorIds = if (currentlyFollowing) {
                                                    followedCreatorIds - creatorId
                                                } else {
                                                    followedCreatorIds + creatorId
                                                }
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            // Keep previous follow state on transient error.
                                        } finally {
                                            followingBusyIds = followingBusyIds - creatorId
                                        }
                                    }
                                }
                            },
                            onOpenMemberProfile = onOpenMemberProfile,
                            onOpenPost = { onOpenPost(item.postId) },
                            onReact = { reaction ->
                                scope.launch {
                                    val videoId = item.videoAttachmentId
                                    if (videoId in reactingVideoIds) return@launch
                                    val previous = videos.firstOrNull {
                                        it.videoAttachmentId == videoId
                                    } ?: return@launch
                                    val previousState = NexoFeedReactionState(
                                        reaction = previous.viewerReaction,
                                        count = previous.reactionCount
                                    )
                                    val optimisticState = applyOptimisticFeedReaction(
                                        previous = previousState,
                                        requestedReaction = reaction
                                    )

                                    fun rollbackReaction() {
                                        videos = videos.map { current ->
                                            if (current.videoAttachmentId != videoId) {
                                                current
                                            } else {
                                                val currentState = NexoFeedReactionState(
                                                    reaction = current.viewerReaction,
                                                    count = current.reactionCount
                                                )
                                                val restored = rollbackOptimisticFeedReaction(
                                                    current = currentState,
                                                    optimistic = optimisticState,
                                                    previous = previousState
                                                )
                                                if (restored == currentState) current
                                                else current.copy(
                                                    viewerReaction = restored.reaction,
                                                    reactionCount = restored.count
                                                )
                                            }
                                        }
                                    }

                                    reactingVideoIds = reactingVideoIds + videoId
                                    videos = videos.map { current ->
                                        if (current.videoAttachmentId == videoId) current.copy(
                                            viewerReaction = optimisticState.reaction,
                                            reactionCount = optimisticState.count
                                        ) else current
                                    }

                                    try {
                                        val result = PostsRepository.toggleReaction(item.postId, reaction)
                                        val serverState = result.getOrNull()
                                        if (result.isSuccess && serverState != null) {
                                            videos = videos.map { current ->
                                                if (current.videoAttachmentId == videoId) current.copy(
                                                    reactionCount = serverState.reactionCount,
                                                    viewerReaction = if (serverState.reacted) reaction else null
                                                ) else current
                                            }
                                        } else {
                                            rollbackReaction()
                                            errorMessage = result.exceptionOrNull()?.message
                                                ?: "Reaction could not be confirmed. Please try again."
                                        }
                                    } catch (cancelled: CancellationException) {
                                        rollbackReaction()
                                        throw cancelled
                                    } catch (exception: Exception) {
                                        rollbackReaction()
                                        errorMessage = exception.message?.takeIf { it.isNotBlank() }
                                            ?: "Reaction failed. Please try again."
                                    } finally {
                                        reactingVideoIds = reactingVideoIds - videoId
                                    }
                                }
                            },
                            onComments = { commentsTarget = item },
                            onShare = {
                                sharedReelIds = NexoReelsLibraryStore.recordSharedId(context, accountSlotId, item.postId)
                                shareTarget = item
                            },
                            onReport = { reportTarget = item },
                            canManage = canManageNexoReel(
                                currentUserId = currentUserId,
                                authorId = item.authorId,
                                postId = item.postId,
                                videoPostId = item.videoPostId,
                                sharedPostId = item.sharedPostId
                            ),
                            onEdit = {
                                reelEditError = null
                                reelEditTarget = item
                            },
                            onDelete = {
                                reelDeleteError = null
                                reelDeleteTarget = item
                            },
                            modifier = Modifier.fillParentMaxSize()
                        )
                    }
                }
                }
                if (loadMoreError != null || isLoadingMore) {
                    NexoShortVideoPaginationStatus(
                        loadMoreError = loadMoreError,
                        isLoadingMore = isLoadingMore,
                        onRetry = {
                            loadMoreError = null
                            scope.launch { loadPage(reset = false) }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    )
                }
            }
        }

        NexoReelsTopBar(
            feedScope = feedScope,
            searchVisible = reelSearchVisible,
            searchQuery = reelSearchQuery,
            onSelectScope = { if (feedScope != it) feedScope = it },
            onToggleSearch = {
                reelSearchVisible = !reelSearchVisible
                if (!reelSearchVisible) reelSearchQuery = ""
            },
            onSearchQueryChange = { reelSearchQuery = it },
            onCreateReel = { showReelCreator = true },
            onOpenLibrary = { showLibraryOverlay = true },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (tabletopMode) {
            Column(Modifier.fillMaxSize().background(Color.Black)) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    content = videoContent
                )
                Spacer(Modifier.height(maxOf(NexoSpacing.lg, foldLayout.hingeHeight)))
                NexoTabletopVideoInfo(
                    item = videos.getOrNull(activeIndex),
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                content = videoContent
            )
        }

        if (showLibraryOverlay) {
            NexoReelsLibraryOverlay(
                allVideos = videos,
                savedIds = savedReelIds,
                sharedIds = sharedReelIds,
                watchedIds = watchedReelIds,
                dataSaverEnabled = cellularDataSaverOn,
                currentUserId = currentUserId,
                onSelectVideo = { selected ->
                    reelSearchVisible = false
                    reelSearchQuery = ""
                    val idx = videos.indexOfFirst { it.videoAttachmentId == selected.videoAttachmentId }
                    if (idx >= 0) {
                        scope.launch { listState.scrollToItem(idx) }
                    }
                },
                onOpenOwnProfile = {
                    currentUserId?.let { onOpenMemberProfile(it) }
                },
                onToggleDataSaver = { enabled ->
                    cellularDataSaverOn = enabled
                    NexoReelsLibraryStore.setDataSaverOn(context, accountSlotId, enabled)
                },
                onDismiss = { showLibraryOverlay = false }
            )
        }
    }

    commentsTarget?.let { item ->
        NexoShortVideoCommentsDialog(
            postId = item.postId,
            onDismiss = { commentsTarget = null },
            onCommentAdded = {
                videos = videos.map { current ->
                    if (current.videoAttachmentId == item.videoAttachmentId) {
                        current.copy(commentCount = current.commentCount + 1)
                    } else current
                }
            }
        )
    }
    shareTarget?.let { item ->
        NexoShortVideoShareDialog(item = item, onDismiss = { shareTarget = null })
    }
    reportTarget?.let { item ->
        NexoShortVideoReportDialog(item = item, onDismiss = { reportTarget = null })
    }
    reelEditTarget?.let { item ->
        NexoReelEditDialog(
            postId = item.videoPostId,
            initialCaption = item.content,
            initialVisibility = item.visibility,
            isSaving = savingReelId == item.videoPostId,
            errorMessage = reelEditError,
            onDismiss = { if (savingReelId == null) reelEditTarget = null },
            onSave = { caption, audience ->
                if (savingReelId == null) {
                    scope.launch {
                        savingReelId = item.videoPostId
                        reelEditError = null
                        try {
                            val result = PostsRepository.updatePost(
                                postId = item.videoPostId,
                                content = caption,
                                visibility = audience
                            )
                            if (result.getOrNull() == true) {
                                videos = videos.map { current ->
                                    if (current.videoPostId == item.videoPostId) {
                                        current.copy(content = caption, visibility = audience)
                                    } else current
                                }
                                reelEditTarget = null
                            } else {
                                reelEditError = result.exceptionOrNull()?.message
                                    ?: "The Reel could not be updated. Please try again."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            reelEditError = error.message?.takeIf { it.isNotBlank() }
                                ?: "The Reel could not be updated. Please try again."
                        } finally {
                            savingReelId = null
                        }
                    }
                }
            }
        )
    }

    reelDeleteTarget?.let { item ->
        NexoReelDeleteDialog(
            isDeleting = deletingReelId == item.videoPostId,
            errorMessage = reelDeleteError,
            onDismiss = { if (deletingReelId == null) reelDeleteTarget = null },
            onConfirm = {
                if (deletingReelId == null) {
                    scope.launch {
                        deletingReelId = item.videoPostId
                        reelDeleteError = null
                        try {
                            val result = PostsRepository.deletePost(item.videoPostId)
                            if (result.getOrNull() == true) {
                                videos = videos.filterNot { current ->
                                    current.videoPostId == item.videoPostId
                                }
                                activeIndex = activeIndex.coerceAtMost(
                                    (videos.lastIndex).coerceAtLeast(0)
                                )
                                reelDeleteTarget = null
                            } else {
                                reelDeleteError = result.exceptionOrNull()?.message
                                    ?: "The Reel could not be deleted. Please try again."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            reelDeleteError = error.message?.takeIf { it.isNotBlank() }
                                ?: "The Reel could not be deleted. Please try again."
                        } finally {
                            deletingReelId = null
                        }
                    }
                }
            }
        )
    }

    if (showReelCreator) {
        NexoReelCreatorDialog(
            onDismiss = { showReelCreator = false },
            onPublished = {
                scope.launch { loadPage(reset = true) }
            }
        )
    }
}


@Composable
private fun NexoTabletopVideoInfo(
    item: NexoShortVideoItem?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0xFF101014))
            .padding(NexoSpacing.lg),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "NOW PLAYING",
            color = Color(0xFFB8B8C2),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(NexoSpacing.xs))
        if (item == null) {
            NexoHeadingText(
                text = "NEXO Videos",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                "Video details will appear here when a video is selected.",
                color = Color(0xFFB8B8C2),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            Text(
                item.authorName.ifBlank { "NEXO member" },
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (item.content.isNotBlank()) {
                Spacer(Modifier.height(NexoSpacing.xxs))
                Text(
                    item.content,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(NexoSpacing.xs))
            Text(
                "Swipe up in the video pane to move to the next video.",
                color = Color(0xFFB8B8C2),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}


@Composable
internal fun NexoShortVideoPaginationStatus(
    loadMoreError: String?,
    isLoadingMore: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        loadMoreError != null -> NexoErrorState(
            message = loadMoreError,
            onRetry = onRetry,
            modifier = modifier.padding(NexoSpacing.sm)
        )
        isLoadingMore -> NexoLoadingState(
            message = "Loading more videos…",
            modifier = modifier.padding(NexoSpacing.sm)
        )
    }
}


@Composable
internal fun NexoShortVideoAuthorAction(
    authorName: String,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayName = authorName.ifBlank { "NEXO member" }
    Text(
        displayName,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        modifier = modifier.clickable(
            onClickLabel = "Open $displayName profile",
            role = Role.Button,
            onClick = onOpenProfile
        )
    )
}

@Composable
internal fun NexoShortVideoPlaybackSurface(
    isPaused: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "Video playback"
                stateDescription = if (isPaused) "Paused" else "Playing"
            }
            .clickable(
                enabled = enabled,
                onClickLabel = if (isPaused) "Play video" else "Pause video",
                role = Role.Button,
                onClick = onToggle
            )
    )
}

@Composable
private fun NexoShortVideoPage(
    item: NexoShortVideoItem,
    isActive: Boolean,
    isMuted: Boolean,
    isOwnReel: Boolean = false,
    isSaved: Boolean = false,
    isFollowingCreator: Boolean = false,
    isFollowBusy: Boolean = false,
    onToggleMute: () -> Unit,
    onToggleSave: () -> Unit = {},
    onToggleFollow: () -> Unit = {},
    onOpenMemberProfile: (String) -> Unit,
    onOpenPost: () -> Unit,
    onReact: (String) -> Unit,
    onComments: () -> Unit,
    onShare: () -> Unit,
    onReport: () -> Unit,
    canManage: Boolean = false,
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isPaused by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var isReady by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var hasError by remember(item.videoAttachmentId) { mutableStateOf(false) }
    var retryCount by remember(item.videoAttachmentId) { mutableStateOf(0) }

    Box(modifier.background(Color.Black)) {
        val attachment = item.asAttachment()
        val mediaUnavailable = attachment == null
        if (attachment != null) {
            key(retryCount) {
                NexoShortVideoPlayer(
                    url = item.videoSignedUrl.orEmpty(),
                    isActive = isActive,
                    isPaused = isPaused,
                    isMuted = isMuted,
                    onReady = { isReady = true; hasError = false },
                    onError = { hasError = true; isReady = true }
                )
            }
        }

        NexoShortVideoPlaybackSurface(
            isPaused = isPaused,
            enabled = !hasError && !mediaUnavailable,
            onToggle = { isPaused = !isPaused },
            modifier = Modifier.fillMaxSize()
        )

        if (!isReady && !hasError && !mediaUnavailable) {
            NexoMediaLoadingPlaceholder(
                modifier = Modifier.align(Alignment.Center).size(56.dp),
                description = "Loading video",
                containerColor = Color.Transparent,
                indicatorColor = Color.White,
                shape = RoundedCornerShape(0.dp)
            )
        }
        if (isPaused && isReady && !hasError) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = "Play video",
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.align(Alignment.Center).size(72.dp)
            )
        }
        if (hasError || mediaUnavailable) {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(NexoSpacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
            ) {
                Text(
                    if (mediaUnavailable) "This video is temporarily unavailable."
                    else "This video couldn't be played.",
                    color = Color.White
                )
                NexoTextButton(onClick = {
                    if (mediaUnavailable) onOpenPost()
                    else {
                        hasError = false
                        isReady = false
                        retryCount++
                    }
                }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                    Text(if (mediaUnavailable) "Open post" else " Retry", color = Color.White)
                }
            }
        }

        // Bottom dark cinema gradient scrim for crisp legibility over bright footage
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f))
                    )
                )
        )

        NexoReelBottomCreatorOverlay(
            item = item,
            isOwnReel = isOwnReel,
            isFollowingCreator = isFollowingCreator,
            isFollowBusy = isFollowBusy,
            onOpenProfile = { onOpenMemberProfile(item.authorId) },
            onToggleFollow = onToggleFollow,
            modifier = Modifier.align(Alignment.BottomStart)
        )

        NexoReelActionRail(
            viewerReaction = item.viewerReaction,
            reactionCount = item.reactionCount,
            commentCount = item.commentCount,
            isSaved = isSaved,
            isMuted = isMuted,
            canManage = canManage,
            onQuickReact = onReact,
            onOpenComments = onComments,
            onShare = onShare,
            onToggleSave = onToggleSave,
            onToggleMute = onToggleMute,
            onOpenPost = onOpenPost,
            onReport = onReport,
            onEdit = onEdit,
            onDelete = onDelete,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

@Composable
private fun NexoShortVideoPlayer(
    url: String,
    isActive: Boolean,
    isPaused: Boolean,
    isMuted: Boolean,
    onReady: () -> Unit,
    onError: () -> Unit
) {
    NexoVideoPlayer(
        url = url,
        modifier = Modifier.fillMaxSize(),
        shouldPlay = isActive && !isPaused,
        repeat = true,
        muted = isMuted,
        showControls = false,
        contentScale = ContentScale.Crop,
        onFirstFrame = onReady,
        onError = { onError() }
    )
}


/** Profile-scoped Reels viewer. The backend filters the member and enforces
 * profile privacy, blocks, profile lock and post audience before media signing.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexoProfileReelsSection(
    memberUserId: String,
    isOwnProfile: Boolean,
    modifier: Modifier = Modifier,
    onOpenMemberProfile: (String) -> Unit = {},
    onOpenPost: (String) -> Unit = {},
    loadMemberVideosPage: suspend (String, Int, Int) -> Result<List<NexoShortVideoItem>> = { targetUserId, limit, offset ->
        ShortVideoRepository.loadMemberVideos(targetUserId, limit, offset)
    }
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val currentUserId = remember(memberUserId, isOwnProfile) {
        if (isOwnProfile) MessagingRepository.currentUserId() else null
    }
    var reelEditTarget by remember(memberUserId) { mutableStateOf<NexoShortVideoItem?>(null) }
    var reelDeleteTarget by remember(memberUserId) { mutableStateOf<NexoShortVideoItem?>(null) }
    var savingReelPostId by remember(memberUserId) { mutableStateOf<String?>(null) }
    var deletingReelPostId by remember(memberUserId) { mutableStateOf<String?>(null) }
    var reelEditError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var reelDeleteError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var videos by remember(memberUserId) { mutableStateOf(emptyList<NexoShortVideoItem>()) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isLoadingMore by remember(memberUserId) { mutableStateOf(false) }
    var hasMore by remember(memberUserId) { mutableStateOf(true) }
    var activeIndex by remember(memberUserId) { mutableStateOf(0) }
    var isMuted by remember(memberUserId) { mutableStateOf(true) }
    var errorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var loadMoreError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var commentsTarget by remember(memberUserId) { mutableStateOf<NexoShortVideoItem?>(null) }
    var shareTarget by remember(memberUserId) { mutableStateOf<NexoShortVideoItem?>(null) }
    var reportTarget by remember(memberUserId) { mutableStateOf<NexoShortVideoItem?>(null) }

    suspend fun loadPage(reset: Boolean) {
        if (reset) {
            isLoading = true
            isLoadingMore = false
            hasMore = true
            errorMessage = null
            loadMoreError = null
            videos = emptyList()
            activeIndex = 0
        } else {
            if (isLoading || isLoadingMore || !hasMore) return
            isLoadingMore = true
            loadMoreError = null
        }

        try {
            if (reset) listState.scrollToItem(0)
            val offset = if (reset) 0 else videos.size
            val result = loadMemberVideosPage(memberUserId, 20, offset)
            if (result.isSuccess) {
                val page = result.getOrDefault(emptyList())
                videos = if (reset) page else (videos + page).distinctBy { it.videoAttachmentId }
                hasMore = page.size == 20
                errorMessage = null
            } else {
                val message = result.exceptionOrNull()?.message
                    ?.takeIf { it.isNotBlank() }
                    ?: "This member's Reels couldn't be loaded."
                if (reset) {
                    errorMessage = message
                    hasMore = false
                } else {
                    loadMoreError = message
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "This member's Reels couldn't be loaded."
            if (reset) {
                errorMessage = message
                hasMore = false
            } else {
                loadMoreError = message
            }
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(memberUserId) {
        loadPage(reset = true)
    }

    LaunchedEffect(listState, memberUserId) {
        snapshotFlow { Triple(listState.firstVisibleItemIndex, videos.size, hasMore) }
            .collect { (index, count, more) ->
                activeIndex = index
                if (count > 0 && more && index >= count - 3 && !isLoading && !isLoadingMore && loadMoreError == null) {
                    loadPage(reset = false)
                }
            }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NexoHeadingText(
            if (isOwnProfile) "Your Reels" else "Reels",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        when {
            isLoading && videos.isEmpty() -> {
                NexoLoadingState(
                    message = "Loading Reels…",
                    modifier = Modifier.height(180.dp)
                )
            }
            videos.isEmpty() && errorMessage != null -> {
                NexoErrorState(
                    message = errorMessage.orEmpty(),
                    onRetry = { scope.launch { loadPage(reset = true) } },
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
            }
            videos.isEmpty() -> {
                NexoEmptyState(
                    title = if (isOwnProfile) "Your Reels will appear here" else "No Reels to show",
                    message = if (isOwnProfile) {
                        "Share a short video post and it will appear on your profile."
                    } else {
                        "This member has no videos available to you."
                    },
                    icon = Icons.Default.PlayArrow,
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                )
            }
            else -> {
                Box(
                    Modifier.fillMaxWidth().height(620.dp).background(Color.Black)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = listState,
                        flingBehavior = rememberSnapFlingBehavior(listState),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        itemsIndexed(videos, key = { _, item -> item.videoAttachmentId }) { index, item ->
                            NexoShortVideoPage(
                                item = item,
                                isActive = index == activeIndex,
                                isMuted = isMuted,
                                isOwnReel = isOwnProfile || item.authorId == currentUserId,
                                onToggleMute = { isMuted = !isMuted },
                                onOpenMemberProfile = onOpenMemberProfile,
                                onOpenPost = { onOpenPost(item.postId) },
                                onReact = { reaction ->
                                    scope.launch {
                                        val result = PostsRepository.toggleReaction(item.postId, reaction)
                                        if (result.isSuccess) {
                                            val reactionState = result.getOrThrow()
                                            videos = videos.map { current ->
                                                if (current.videoAttachmentId == item.videoAttachmentId) {
                                                    current.copy(
                                                        reactionCount = reactionState.reactionCount,
                                                        viewerReaction = if (reactionState.reacted) reaction else null
                                                    )
                                                } else current
                                            }
                                        } else {
                                            errorMessage = result.exceptionOrNull()?.message
                                                ?: "Your reaction could not be updated."
                                        }
                                    }
                                },
                                onComments = { commentsTarget = item },
                                onShare = { shareTarget = item },
                                onReport = { reportTarget = item },
                                canManage = isOwnProfile && canManageNexoReel(
                                    currentUserId = currentUserId,
                                    authorId = item.authorId,
                                    postId = item.postId,
                                    videoPostId = item.videoPostId,
                                    sharedPostId = item.sharedPostId
                                ),
                                onEdit = {
                                    reelEditError = null
                                    reelEditTarget = item
                                },
                                onDelete = {
                                    reelDeleteError = null
                                    reelDeleteTarget = item
                                },
                                modifier = Modifier.fillParentMaxSize()
                            )
                        }
                        if (loadMoreError != null || isLoadingMore) {
                            item(key = "short_video_pagination_state") {
                                NexoShortVideoPaginationStatus(
                                    loadMoreError = loadMoreError,
                                    isLoadingMore = isLoadingMore,
                                    onRetry = {
                                        loadMoreError = null
                                        scope.launch { loadPage(reset = false) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    commentsTarget?.let { item ->
        NexoShortVideoCommentsDialog(
            postId = item.postId,
            onDismiss = { commentsTarget = null },
            onCommentAdded = {
                videos = videos.map { current ->
                    if (current.videoAttachmentId == item.videoAttachmentId) {
                        current.copy(commentCount = current.commentCount + 1)
                    } else current
                }
            }
        )
    }
    shareTarget?.let { item ->
        NexoShortVideoShareDialog(item = item, onDismiss = { shareTarget = null })
    }
    reportTarget?.let { item ->
        NexoShortVideoReportDialog(item = item, onDismiss = { reportTarget = null })
    }

    reelEditTarget?.let { item ->
        NexoReelEditDialog(
            postId = item.videoPostId,
            initialCaption = item.content,
            initialVisibility = item.visibility,
            isSaving = savingReelPostId == item.videoPostId,
            errorMessage = reelEditError,
            onDismiss = { if (savingReelPostId == null) reelEditTarget = null },
            onSave = { caption, audience ->
                if (savingReelPostId == null) {
                    scope.launch {
                        savingReelPostId = item.videoPostId
                        reelEditError = null
                        try {
                            val result = PostsRepository.updatePost(
                                postId = item.videoPostId,
                                content = caption,
                                visibility = audience
                            )
                            if (result.getOrNull() == true) {
                                videos = videos.map { current ->
                                    if (current.videoPostId == item.videoPostId) {
                                        current.copy(content = caption, visibility = audience)
                                    } else current
                                }
                                reelEditTarget = null
                            } else {
                                reelEditError = result.exceptionOrNull()?.message
                                    ?: "The Reel could not be updated. Please try again."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            reelEditError = error.message?.takeIf { it.isNotBlank() }
                                ?: "The Reel could not be updated. Please try again."
                        } finally {
                            savingReelPostId = null
                        }
                    }
                }
            }
        )
    }

    reelDeleteTarget?.let { item ->
        NexoReelDeleteDialog(
            isDeleting = deletingReelPostId == item.videoPostId,
            errorMessage = reelDeleteError,
            onDismiss = { if (deletingReelPostId == null) reelDeleteTarget = null },
            onConfirm = {
                if (deletingReelPostId == null) {
                    scope.launch {
                        deletingReelPostId = item.videoPostId
                        reelDeleteError = null
                        try {
                            val result = PostsRepository.deletePost(item.videoPostId)
                            if (result.getOrNull() == true) {
                                videos = videos.filterNot { current ->
                                    current.videoPostId == item.videoPostId
                                }
                                activeIndex = activeIndex.coerceAtMost(
                                    videos.lastIndex.coerceAtLeast(0)
                                )
                                reelDeleteTarget = null
                            } else {
                                reelDeleteError = result.exceptionOrNull()?.message
                                    ?: "The Reel could not be deleted. Please try again."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            reelDeleteError = error.message?.takeIf { it.isNotBlank() }
                                ?: "The Reel could not be deleted. Please try again."
                        } finally {
                            deletingReelPostId = null
                        }
                    }
                }
            }
        )
    }
}
