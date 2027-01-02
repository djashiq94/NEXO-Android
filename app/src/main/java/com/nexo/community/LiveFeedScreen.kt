package com.nexo.community

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.text.format.DateUtils
import java.time.Instant
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext


private fun formatNexoPostTime(value: String): String {
    return runCatching {
        DateUtils.getRelativeTimeSpanString(
            Instant.parse(value).toEpochMilli(),
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS
        ).toString()
    }.getOrElse {
        value.replace("T", " ").take(16)
    }
}

private fun hasValidatedInternet(connectivityManager: ConnectivityManager): Boolean {
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private data class SelectedPostMediaFile(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

private data class SelectedCommentMediaFile(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

private fun readSelectedCommentMedia(context: android.content.Context, uri: Uri): SelectedCommentMediaFile {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri)?.lowercase()
        ?: throw IllegalArgumentException("The selected file type could not be identified.")
    require(NexoCommentMediaRules.isSupportedMimeType(mimeType)) {
        "Choose a JPG, PNG, WebP, GIF or MP4 file."
    }
    val fileName = resolver.query(
        uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getString(cursor.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME))
        } else null
    } ?: "comment-media"
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= NexoCommentMediaRules.MAX_FILE_SIZE_BYTES) { "Comment media must be 25 MB or smaller." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IllegalArgumentException("The selected file could not be read.")
    require(bytes.isNotEmpty()) { "The selected file is empty." }
    return SelectedCommentMediaFile(uri, fileName, mimeType, bytes)
}

private fun readSelectedPostMedia(context: android.content.Context, uri: android.net.Uri): SelectedPostMediaFile {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri)?.lowercase()
        ?: throw IllegalArgumentException("The selected file type could not be identified.")
    require(mimeType in setOf("image/jpeg", "image/png", "image/webp", "video/mp4")) {
        "Only JPG, PNG, WebP images and MP4 videos are supported."
    }
    val fileName = resolver.query(
        uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getString(cursor.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME))
        } else null
    } ?: "media"
    val bytes = resolver.openInputStream(uri)?.use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 25 * 1024 * 1024) { "Each photo or video must be 25 MB or smaller." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    } ?: throw IllegalArgumentException("The selected file could not be read.")
    require(bytes.isNotEmpty()) { "The selected file is empty." }
    return SelectedPostMediaFile(fileName, mimeType, bytes)
}

@Composable
fun LiveFeedScreen(
    onOpenMemberProfile: (String) -> Unit = {},
    highlightPostId: String? = null,
    onNotificationPostHandled: () -> Unit = {},
    onOpenPost: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val currentUserId = remember { PostsRepository.currentUserId() }
    var posts by remember { mutableStateOf(emptyList<NexoPost>()) }
    var reactingPostIds by remember { mutableStateOf(emptySet<String>()) }
    var commentingPostIds by remember { mutableStateOf(emptySet<String>()) }
    var highlightedPostId by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var backgroundStyle by remember { mutableStateOf<String?>(null) }
    var composerFeeling by rememberSaveable { mutableStateOf<String?>(null) }
    var composerLocation by rememberSaveable { mutableStateOf<String?>(null) }
    var visibility by remember { mutableStateOf("friends") }
    var defaultPostVisibility by remember { mutableStateOf("friends") }
    var defaultStoryVisibility by remember { mutableStateOf("friends") }
    var visibilityMenu by remember { mutableStateOf(false) }
    var customPostAudienceIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var hasMorePosts by remember { mutableStateOf(true) }
    var feedCursor by remember { mutableStateOf<NexoFeedCursor?>(null) }
    var feedScope by rememberSaveable { mutableStateOf("all") }
    var lastRequestedFeedScope by rememberSaveable { mutableStateOf<String?>(null) }
    var savedFeedFirstVisibleIndex by rememberSaveable { mutableIntStateOf(0) }
    var savedFeedScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    var isRestoringFeedPosition by remember {
        mutableStateOf(lastRequestedFeedScope == feedScope && savedFeedFirstVisibleIndex > 0)
    }
    var favoriteMemberIds by remember { mutableStateOf(emptySet<String>()) }
    var savedPostIds by remember { mutableStateOf(emptySet<String>()) }
    var showResetFeedDialog by remember { mutableStateOf(false) }
    var feedRequestToken by remember { mutableIntStateOf(0) }
    var posting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var composerExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedMediaUris by remember { mutableStateOf(emptyList<Uri>()) }
    var friends by remember { mutableStateOf(emptyList<NexoFriendListMember>()) }
    var audienceFriends by remember { mutableStateOf(emptyList<NexoCustomFriendAudienceMember>()) }
    var friendsLoading by remember { mutableStateOf(true) }
    var friendsError by remember { mutableStateOf<String?>(null) }
    val onlineStatuses = remember { mutableStateMapOf<String, Boolean>() }
    val friendPhotoUrls = remember { mutableStateMapOf<String, String>() }
    var stories by remember { mutableStateOf(emptyList<NexoStoryRow>()) }
    var storiesLoading by remember { mutableStateOf(true) }
    var storiesError by remember { mutableStateOf<String?>(null) }
    var showStoryCreator by remember { mutableStateOf(false) }
    var viewingStories by remember { mutableStateOf<List<NexoStoryRow>?>(null) }
    val context = LocalContext.current
    val connectivityManager = remember(context) {
        context.getSystemService(ConnectivityManager::class.java)
    }
    var networkAvailable by remember(connectivityManager) {
        mutableStateOf(connectivityManager?.let(::hasValidatedInternet) == true)
    }
    var previousNetworkAvailable by remember(connectivityManager) {
        mutableStateOf(networkAvailable)
    }
    DisposableEffect(connectivityManager) {
        val manager = connectivityManager
        if (manager == null) {
            onDispose { }
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                private fun publishAvailability(available: Boolean) {
                    scope.launch { networkAvailable = available }
                }

                override fun onAvailable(network: Network) {
                    publishAvailability(hasValidatedInternet(manager))
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    publishAvailability(
                        networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                    )
                }

                override fun onLost(network: Network) {
                    publishAvailability(hasValidatedInternet(manager))
                }
            }
            var registered = false
            try {
                manager.registerDefaultNetworkCallback(callback)
                registered = true
            } catch (exception: Exception) {
                NexoDiagnostics.record("feed_network_observer_failed", "register_default_network_callback", exception)
            }
            onDispose {
                if (registered) {
                    runCatching { manager.unregisterNetworkCallback(callback) }
                }
            }
        }
    }
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        selectedMediaUris = uris.take(10)
        if (uris.isNotEmpty()) backgroundStyle = null
    }

    suspend fun loadFeedPage(refresh: Boolean) {
        if (!refresh && (loading || loadingMore || !hasMorePosts)) return

        if (refresh) {
            feedRequestToken += 1
            loading = true
            loadingMore = false
            error = null
        } else {
            loadingMore = true
            error = null
        }

        val requestToken = feedRequestToken
        val requestedScope = feedScope
        try {
            if (refresh) {
                feedCursor = null
                hasMorePosts = false
            }
            val result = PostsRepository.loadFeedCursor(
                scope = requestedScope,
                limit = 30,
                cursor = if (refresh) null else feedCursor
            )
            if (requestToken == feedRequestToken && requestedScope == feedScope) {
                if (result.isSuccess) {
                    val page = result.getOrThrow()
                    posts = if (refresh) {
                        page.posts
                    } else {
                        (posts + page.posts).distinctBy { it.postId }
                    }
                    feedCursor = page.nextCursor
                    hasMorePosts = page.hasMore && page.nextCursor != null
                    error = null
                } else {
                    val failure = result.exceptionOrNull()
                    NexoDiagnostics.record(
                        "feed_load_failed",
                        buildNexoFeedFailureDetail(requestedScope, refresh),
                        failure
                    )
                    error = failure?.message?.takeIf { it.isNotBlank() }
                        ?: "Unable to load the feed. Please try again."
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            if (requestToken == feedRequestToken && requestedScope == feedScope) {
                NexoDiagnostics.record(
                    "feed_load_failed",
                    buildNexoFeedFailureDetail(requestedScope, refresh),
                    exception
                )
                error = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to load the feed. Please try again."
            }
        } finally {
            if (requestToken == feedRequestToken) {
                loading = false
                loadingMore = false
            }
        }
    }

    fun refresh() {
        scope.launch { loadFeedPage(refresh = true) }
    }

    fun loadMorePosts() {
        if (loading || loadingMore || !hasMorePosts) return
        scope.launch { loadFeedPage(refresh = false) }
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            if (!isRestoringFeedPosition && (!loading || posts.isNotEmpty())) {
                savedFeedFirstVisibleIndex = index
                savedFeedScrollOffset = offset
            }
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
            listState.scrollToItem(0)
        }
        lastRequestedFeedScope = feedScope

        try {
            loadFeedPage(refresh = true)
            if (isRestoringFeedPosition) {
                var restorePages = 0
                while (
                    posts.size <= restoreIndex &&
                    hasMorePosts &&
                    error == null &&
                    restorePages < NEXO_FEED_SCROLL_RESTORE_MAX_PAGES
                ) {
                    val previousSize = posts.size
                    loadFeedPage(refresh = false)
                    restorePages += 1
                    if (posts.size <= previousSize) break
                }
                if (posts.isNotEmpty()) {
                    listState.scrollToItem(restoreIndex, restoreOffset)
                }
            }
        } finally {
            isRestoringFeedPosition = false
        }
    }

    suspend fun loadHomeStories() {
        storiesLoading = true
        storiesError = null
        try {
            stories = StoriesRepository.loadFeed()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            storiesError = exception.message?.takeIf { it.isNotBlank() }
                ?: "Stories could not be loaded. Please try again."
        } finally {
            storiesLoading = false
        }
    }

    suspend fun loadHomeFriends() {
        friendsLoading = true
        friendsError = null
        try {
            val result = FriendsRepository.loadMyFriends(limit = 20, offset = 0)
            if (result.success) {
                friends = result.friends
            } else {
                friendsError = result.error?.takeIf { it.isNotBlank() }
                    ?: "Friends could not be loaded. Please try again."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            friendsError = exception.message?.takeIf { it.isNotBlank() }
                ?: "Friends could not be loaded. Please try again."
        } finally {
            friendsLoading = false
        }
    }

    LaunchedEffect(networkAvailable) {
        val wasAvailable = previousNetworkAvailable
        previousNetworkAvailable = networkAvailable
        if (
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = wasAvailable,
                isNetworkAvailable = networkAvailable,
                hasError = error != null,
                initialLoadPending = feedRequestToken > 0 && loading && posts.isEmpty()
            )
        ) {
            loadFeedPage(refresh = true)
        }
    }

    LaunchedEffect(Unit) {
        try {
            val privacyDefaults = ProfileRepository.loadPrivacySettings()
            defaultPostVisibility = privacyDefaults.defaultPostVisibility
            defaultStoryVisibility = privacyDefaults.defaultStoryVisibility
            visibility = privacyDefaults.defaultPostVisibility
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Friends remains the safe composer default if privacy settings cannot load.
        }
        favoriteMemberIds = PostsRepository.loadFavoriteMembers().getOrDefault(emptySet())
        try {
            audienceFriends = FriendsRepository.loadAllCustomFriendAudienceMembers()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            audienceFriends = emptyList()
        }
        loadHomeStories()
        loadHomeFriends()
    }

    LaunchedEffect(posts.map { it.postId }) {
        val visibleIds = posts.map { it.postId }.distinct()
        if (visibleIds.isEmpty()) {
            savedPostIds = emptySet()
            return@LaunchedEffect
        }
        val result = SavedItemsRepository.loadSavedItemIds("post", visibleIds)
        if (result.isSuccess) {
            savedPostIds = result.getOrDefault(emptySet())
        }
    }

    // Resolve notification targets with the server's existing visibility rule,
    // then move the feed to the exact post and highlight it briefly.
    LaunchedEffect(highlightPostId) {
        val requestedPostId = highlightPostId?.takeIf { it.isNotBlank() }
            ?: return@LaunchedEffect

        while (loading || storiesLoading) delay(50)

        val targetPost = posts.firstOrNull { it.postId == requestedPostId }
            ?: PostsRepository.loadNotificationPost(requestedPostId).getOrNull()

        if (targetPost == null) {
            error = "This post is unavailable or is no longer visible to your account."
            onNotificationPostHandled()
            return@LaunchedEffect
        }

        if (posts.none { it.postId == requestedPostId }) {
            posts = listOf(targetPost) + posts
        }

        delay(180)
        val postIndex = posts.indexOfFirst { it.postId == requestedPostId }
        if (postIndex >= 0) {
            val precedingItems = 5 + if (storiesError != null) 1 else 0
            listState.animateScrollToItem(precedingItems + postIndex)
            highlightedPostId = requestedPostId
            delay(4500)
            highlightedPostId = null
        }
        onNotificationPostHandled()
    }

    // Subscribe only to the first 12 visible quick connections. Each private
    // presence channel applies the target member's existing visibility rules.
    LaunchedEffect(friends.map { it.userId }) {
        onlineStatuses.clear()
        friends.take(12).forEach { friend ->
            launch {
                PresenceRepository.observeOnlineStatus(friend.userId).collect { online ->
                    onlineStatuses[friend.userId] = online
                }
            }
        }
    }

    // The privacy-filtered friends RPC only returns a photo path when the
    // target member's profile settings allow it. Sign only those approved paths.
    LaunchedEffect(friends.map { it.userId to it.profilePhotoUrl }) {
        friendPhotoUrls.clear()
        friends.take(12).forEach { friend ->
            val path = friend.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            launch {
                try {
                    friendPhotoUrls[friend.userId] =
                        ProfileRepository.getOtherMemberPhotoSignedUrl(friend.userId, path)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Fall back to initials if a private image is unavailable.
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().nexoResponsiveWidth(maxWidth = 1120.dp),
        contentPadding = PaddingValues(start = NexoSpacing.xs, end = NexoSpacing.xs, top = NexoSpacing.xs, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
    ) {
    if (!networkAvailable) {
        item {
            NexoSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "You're offline",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        if (posts.isEmpty()) {
                            "Connect to the internet to load your feed. NEXO will retry automatically when you're back online."
                        } else {
                            "You're viewing posts already loaded. New posts will appear when your connection returns."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

        item {
            NexoSurfaceCard {
                Column(Modifier.padding(NexoSpacing.md)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Create post", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        if (composerExpanded) {
                            NexoTextButton(onClick = {
                                composerExpanded = false
                                draft = ""
                                backgroundStyle = null
                                composerFeeling = null
                                composerLocation = null
                                selectedMediaUris = emptyList()
                            }) { Text("Clear") }
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                    NexoOutlinedTextField(
                        value = draft,
                        onValueChange = {
                            draft = it.take(5000)
                            if (it.length > 280) backgroundStyle = null
                        },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) composerExpanded = true },
                        placeholder = { Text("What's on your mind?") },
                        minLines = if (composerExpanded) 3 else 1,
                        maxLines = if (composerExpanded) 6 else 2,
                        shape = MaterialTheme.shapes.medium
                    )
                    Spacer(Modifier.height(6.dp))
                    NexoPostComposerMetaRow(
                        feeling = composerFeeling,
                        location = composerLocation,
                        enabled = !posting,
                        onFeelingChanged = {
                            composerFeeling = it
                            if (it != null) composerExpanded = true
                        },
                        onLocationChanged = {
                            composerLocation = it
                            if (it != null) composerExpanded = true
                        }
                    )
                    if (selectedMediaUris.isEmpty() && draft.length <= 280) {
                        Text(
                            "Text background",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(NexoPostBackgroundStyles.presets, key = { it.id }) { preset ->
                                FilterChip(
                                    selected = backgroundStyle == preset.id,
                                    onClick = {
                                        backgroundStyle = if (backgroundStyle == preset.id) null else preset.id
                                    },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                        backgroundStyle?.let { style ->
                            NexoPostBackgroundSurface(
                                styleId = style,
                                content = draft.ifBlank { "What's on your mind?" },
                                modifier = Modifier.fillMaxWidth(),
                                minHeight = 132.dp
                            )
                        }
                    }
                    if (selectedMediaUris.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(selectedMediaUris.size) { index ->
                                val uri = selectedMediaUris[index]
                                val mime = remember(uri) { context.contentResolver.getType(uri).orEmpty() }
                                Box(
                                    Modifier.size(88.dp).clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    if (mime.startsWith("image/")) {
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = "Selected photo",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        NexoVideoPoster(
                                            source = uri.toString(),
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                            description = "Selected post video"
                                        )
                                    }
                                    NexoIconActionButton(
                                        image = Icons.Default.Close,
                                        contentDescription = "Remove media",
                                        onClick = { selectedMediaUris = selectedMediaUris.filterIndexed { i, _ -> i != index } },
                                        modifier = Modifier.align(Alignment.TopEnd),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                    NexoDivider()
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)
                    ) {
                        NexoTextButton(
                            onClick = {
                                mediaPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                )
                            },
                            enabled = !posting && selectedMediaUris.size < 10,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = Color(0xFF45BD62))
                            Spacer(Modifier.width(5.dp))
                            Text(if (selectedMediaUris.isEmpty()) "Photo/video" else "Media ${selectedMediaUris.size}/10")
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            NexoTextButton(
                                onClick = { visibilityMenu = true },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    when (visibility) {
                                        "public" -> "Public"
                                        "followers" -> "Followers"
                                        "only_me" -> "Only me"
                                        "custom" -> "Custom"
                                        else -> "Friends"
                                    },
                                    maxLines = 1
                                )
                            }
                            DropdownMenu(expanded = visibilityMenu, onDismissRequest = { visibilityMenu = false }) {
                                listOf(
                                    "public" to "Public",
                                    "friends" to "Friends",
                                    "followers" to "Followers",
                                    "only_me" to "Only me",
                                    "custom" to "Custom"
                                ).forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.second) },
                                        onClick = { visibility = option.first; visibilityMenu = false }
                                    )
                                }
                            }
                        }
                        NexoPrimaryButton(
                            text = if (posting) "Posting" else "Post",
                            enabled = (draft.isNotBlank() || selectedMediaUris.isNotEmpty()) &&
                                !posting && (visibility != "custom" || customPostAudienceIds.isNotEmpty()),
                            loading = posting,
                            onClick = {
                                val mediaToUpload = selectedMediaUris.toList()
                                val caption = draft
                                val selectedBackground = backgroundStyle
                                val selectedFeeling = composerFeeling
                                val selectedLocation = composerLocation
                                val selectedCustomAudience = customPostAudienceIds.toSet()
                                scope.launch {
                                    posting = true
                                    error = null
                                    try {
                                        if (mediaToUpload.isEmpty()) {
                                            if (visibility == "custom") {
                                                if (selectedBackground != null) {
                                                    PostsRepository.createPostWithBackgroundCustom(
                                                        content = caption,
                                                        backgroundStyle = selectedBackground,
                                                        viewerUserIds = selectedCustomAudience,
                                                        feelingActivity = selectedFeeling,
                                                        locationName = selectedLocation
                                                    ).getOrThrow()
                                                } else {
                                                    PostsRepository.createPostCustom(
                                                        content = caption,
                                                        viewerUserIds = selectedCustomAudience,
                                                        feelingActivity = selectedFeeling,
                                                        locationName = selectedLocation
                                                    ).getOrThrow()
                                                }
                                            } else if (selectedBackground != null) {
                                                PostsRepository.createPostWithBackground(
                                                    content = caption,
                                                    visibility = visibility,
                                                    backgroundStyle = selectedBackground,
                                                    feelingActivity = selectedFeeling,
                                                    locationName = selectedLocation
                                                ).getOrThrow()
                                            } else {
                                                PostsRepository.createPost(
                                                    content = caption,
                                                    visibility = visibility,
                                                    feelingActivity = selectedFeeling,
                                                    locationName = selectedLocation
                                                ).getOrThrow()
                                            }
                                        } else {
                                            val draftVisibility = if (visibility == "custom") "only_me" else visibility
                                            val postId = PostsRepository.createPostDraft(caption, draftVisibility).getOrThrow()
                                            try {
                                                mediaToUpload.forEachIndexed { index, uri ->
                                                    val file = withContext(Dispatchers.IO) {
                                                        readSelectedPostMedia(context, uri)
                                                    }
                                                    PostsRepository.uploadPostAttachment(
                                                        context = context,
                                                        postId = postId,
                                                        originalFileName = file.fileName,
                                                        mimeType = file.mimeType,
                                                        bytes = file.bytes,
                                                        sortOrder = index
                                                    ).getOrThrow()
                                                }
                                                if (visibility == "custom") {
                                                    val audienceSaved = PostsRepository.setPostCustomAudience(
                                                        postId,
                                                        selectedCustomAudience
                                                    ).getOrThrow()
                                                    check(audienceSaved) { "Your custom audience could not be saved." }
                                                }
                                                if (selectedFeeling != null || selectedLocation != null) {
                                                    val metaResult = PostsRepository.setPostMeta(
                                                        postId = postId,
                                                        feelingActivity = selectedFeeling,
                                                        locationName = selectedLocation
                                                    )
                                                    if (metaResult.isFailure) {
                                                        NexoDiagnostics.record(
                                                            "post_meta_save_failed",
                                                            "postId=$postId",
                                                            metaResult.exceptionOrNull()
                                                        )
                                                    }
                                                }
                                                val published = PostsRepository.publishPostDraft(postId).getOrThrow()
                                                check(published) { "Your post could not be published." }
                                            } catch (uploadError: Exception) {
                                                discardNexoPostDraftAfterFailure(postId, uploadError) {
                                                    PostsRepository.discardPostDraft(it).getOrThrow()
                                                }
                                                throw uploadError
                                            }
                                        }
                                        draft = ""
                                        backgroundStyle = null
                                        composerFeeling = null
                                        composerLocation = null
                                        selectedMediaUris = emptyList()
                                        customPostAudienceIds = emptySet()
                                        visibility = defaultPostVisibility
                                        refresh()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (e: Exception) {
                                        NexoDiagnostics.record(
                                            "post_publish_failed",
                                            buildNexoPostPublishFailureDetail(
                                                mediaToUpload.size,
                                                selectedBackground != null
                                            ),
                                            e
                                        )
                                        error = e.message ?: "Your post could not be published."
                                    } finally {
                                        posting = false
                                    }
                                }
                            }
                        )
                    }
                    if (visibility == "custom") {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "Custom audience · choose friends who can see this post",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (friends.isEmpty()) {
                                Text(
                                    "Add friends before creating a custom audience.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                audienceFriends.forEach { friend ->
                                    val selected = friend.userId in customPostAudienceIds
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            customPostAudienceIds = if (selected) {
                                                customPostAudienceIds - friend.userId
                                            } else if (customPostAudienceIds.size < 500) {
                                                customPostAudienceIds + friend.userId
                                            } else customPostAudienceIds
                                        }.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = selected,
                                            onCheckedChange = { checked ->
                                                customPostAudienceIds = when {
                                                    checked && customPostAudienceIds.size < 500 ->
                                                        customPostAudienceIds + friend.userId
                                                    !checked -> customPostAudienceIds - friend.userId
                                                    else -> customPostAudienceIds
                                                }
                                            },
                                            enabled = !posting
                                        )
                                        Text(
                                            listOfNotNull(friend.firstName, friend.lastName)
                                                .joinToString(" ").ifBlank { friend.username ?: "NEXO member" },
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                            Text(
                                "${customPostAudienceIds.size}/500 selected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            NexoStoriesStrip(
                stories = stories,
                currentUserId = currentUserId,
                loading = storiesLoading,
                onCreateStory = { showStoryCreator = true },
                onOpenStories = { viewingStories = it }
            )
        }
        if (storiesError != null) {
            item {
                NexoErrorState(
                    message = storiesError.orEmpty(),
                    onRetry = { scope.launch { loadHomeStories() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            HomeConnectionsStrip(
                friends = friends,
                loading = friendsLoading,
                error = friendsError,
                onRetry = { scope.launch { loadHomeFriends() } },
                onlineStatuses = onlineStatuses,
                photoUrls = friendPhotoUrls,
                onOpenMemberProfile = onOpenMemberProfile
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexoHeadingText(
                        "Home",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    NexoTextButton(onClick = { showResetFeedDialog = true }, enabled = !loading && !loadingMore) { Text("Reset") }
                    NexoTextButton(onClick = { refresh() }, enabled = !loading && !loadingMore) { Text("Refresh") }
                }
                val feedTabs = listOf(
                    "all" to "For you",
                    "friends" to "Friends",
                    "following" to "Following",
                    "latest" to "Latest",
                    "favorites" to "Favorites"
                )
                ScrollableTabRow(
                    selectedTabIndex = feedTabs.indexOfFirst { it.first == feedScope }.coerceAtLeast(0),
                    edgePadding = 0.dp
                ) {
                    feedTabs.forEach { (scopeKey, label) ->
                        Tab(
                            selected = feedScope == scopeKey,
                            onClick = { if (feedScope != scopeKey) feedScope = scopeKey },
                            text = { Text(label) }
                        )
                    }
                }
            }
        }

        val feedContentState = resolveNexoFeedContentState(
            isLoading = loading,
            hasPosts = posts.isNotEmpty(),
            errorMessage = error
        )
        if (feedContentState == NexoFeedContentState.INITIAL_LOADING) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                ) {
                    repeat(3) { index ->
                        NexoPostCardSkeleton(
                            description = "Loading feed post ${index + 1}"
                        )
                    }
                }
            }
        } else if (feedContentState == NexoFeedContentState.LOAD_ERROR) {
            item {
                NexoErrorState(
                    message = error.orEmpty(),
                    onRetry = { refresh() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (feedContentState == NexoFeedContentState.EMPTY) {
            item {
                NexoSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    val emptyTitle = when (feedScope) {
                        "favorites" -> "No Favorites posts yet"
                        "friends" -> "No posts from friends yet"
                        "following" -> "No posts from people you follow yet"
                        "latest" -> "Nothing new to show"
                        else -> "Your feed is ready"
                    }
                    val emptyDescription = when (feedScope) {
                        "favorites" -> "Add a member to Favorites from one of their post menus. Their visible posts will appear here."
                        "friends" -> "When your friends share posts with an audience you can view, they will appear here."
                        "following" -> "Posts from members you follow will appear here when their audience allows you to view them."
                        "latest" -> "New posts you are allowed to see will appear here."
                        else -> "Share an update or connect with friends to see more posts in your feed."
                    }
                    NexoEmptyState(
                        title = emptyTitle,
                        message = emptyDescription,
                        modifier = Modifier.fillMaxWidth(),
                        titleStyle = MaterialTheme.typography.bodyMedium,
                        expandToFill = false,
                        titleWeight = FontWeight.SemiBold
                    )
                }
            }
        } else {
            items(posts, key = { it.postId }) { post ->
                LivePostCard(
                    post = post,
                    isOwnPost = post.authorId == currentUserId,
                    isHighlighted = post.postId == highlightedPostId,
                    isSaved = post.postId in savedPostIds,
                    onSavedChanged = { savedNow ->
                        savedPostIds = if (savedNow) savedPostIds + post.postId else savedPostIds - post.postId
                    },
                    onOpenMemberProfile = onOpenMemberProfile,
                    isAuthorFavorite = post.authorId in favoriteMemberIds,
                    onToggleFavorite = {
                        scope.launch {
                            val result = PostsRepository.toggleFavoriteMember(post.authorId)
                            if (result.isSuccess) {
                                val isFavoriteNow = result.getOrDefault(false)
                                favoriteMemberIds = if (isFavoriteNow)
                                    favoriteMemberIds + post.authorId else favoriteMemberIds - post.authorId
                                if (feedScope == "favorites" && !isFavoriteNow) {
                                    posts = posts.filterNot { it.authorId == post.authorId }
                                }
                            } else error = result.exceptionOrNull()?.message ?: "Favorite setting could not be saved."
                        }
                    },
                    onPreference = { action ->
                        scope.launch {
                            val result = PostsRepository.setFeedPostFeedback(post.postId, action)
                            if (result.isSuccess) {
                                if (action == "hide") posts = posts.filterNot { it.postId == post.postId }
                                else refresh()
                            } else error = result.exceptionOrNull()?.message ?: "Feed preference could not be saved."
                        }
                    },
                    onSnoozeMember = {
                        scope.launch {
                            val result = PostsRepository.snoozeFeedMember(post.authorId)
                            if (result.isSuccess) {
                                posts = posts.filterNot { it.authorId == post.authorId }
                            } else error = result.exceptionOrNull()?.message ?: "Member could not be snoozed."
                        }
                    },
                    onReact = { reaction ->
                        scope.launch {
                            val postId = post.postId
                            if (postId in reactingPostIds) return@launch

                            val previous = posts.firstOrNull { it.postId == postId }
                                ?: return@launch
                            val previousState = NexoFeedReactionState(
                                reaction = previous.viewerReaction,
                                count = previous.reactionCount
                            )
                            val optimisticState = applyOptimisticFeedReaction(previousState, reaction)

                            fun rollbackReactionState() {
                                posts = posts.map { item ->
                                    if (item.postId != postId) {
                                        item
                                    } else {
                                        val currentState = NexoFeedReactionState(
                                            reaction = item.viewerReaction,
                                            count = item.reactionCount
                                        )
                                        val restoredState = rollbackOptimisticFeedReaction(
                                            current = currentState,
                                            optimistic = optimisticState,
                                            previous = previousState
                                        )
                                        if (restoredState == currentState) item
                                        else item.copy(
                                            viewerReaction = restoredState.reaction,
                                            reactionCount = restoredState.count
                                        )
                                    }
                                }
                            }

                            reactingPostIds = reactingPostIds + postId
                            posts = posts.map { item ->
                                if (item.postId == postId) item.copy(
                                    viewerReaction = optimisticState.reaction,
                                    reactionCount = optimisticState.count
                                ) else item
                            }

                            try {
                                val result = PostsRepository.toggleReaction(postId, reaction)
                                val updated = result.getOrNull()
                                if (result.isSuccess && updated != null) {
                                    posts = posts.map { item ->
                                        if (item.postId == postId) item.copy(
                                            viewerReaction = if (updated.reacted) reaction else null,
                                            reactionCount = updated.reactionCount
                                        ) else item
                                    }
                                } else {
                                    rollbackReactionState()
                                    error = result.exceptionOrNull()?.message
                                        ?: "Reaction could not be confirmed. Please try again."
                                }
                            } catch (cancelled: CancellationException) {
                                rollbackReactionState()
                                throw cancelled
                            } catch (exception: Exception) {
                                rollbackReactionState()
                                error = exception.message?.takeIf { it.isNotBlank() }
                                    ?: "Reaction failed. Please try again."
                            } finally {
                                reactingPostIds = reactingPostIds - postId
                            }
                        }
                    },
                    onComment = { body, parentCommentId, media ->
                        val postId = post.postId
                        if (postId in commentingPostIds) {
                            Result.failure(IllegalStateException("A comment is already being sent."))
                        } else {
                            val previousCount = posts.firstOrNull { it.postId == postId }?.commentCount ?: 0L
                            val optimisticCount = optimisticFeedCommentCount(previousCount)

                            fun rollbackCommentCount() {
                                posts = posts.map { item ->
                                    if (item.postId != postId) {
                                        item
                                    } else {
                                        val restoredCount = rollbackOptimisticFeedCommentCount(
                                            currentCount = item.commentCount,
                                            optimisticCount = optimisticCount,
                                            previousCount = previousCount
                                        )
                                        if (restoredCount == item.commentCount) item
                                        else item.copy(commentCount = restoredCount)
                                    }
                                }
                            }

                            commentingPostIds = commentingPostIds + postId
                            posts = posts.map { item ->
                                if (item.postId == postId) item.copy(commentCount = optimisticCount)
                                else item
                            }

                            try {
                                val result = if (media.isNotEmpty()) {
                                    PostsRepository.addCommentWithMedia(context, postId, body, parentCommentId, media)
                                } else if (parentCommentId == null) {
                                    PostsRepository.addComment(postId, body)
                                } else {
                                    PostsRepository.addCommentReply(postId, parentCommentId, body)
                                }
                                if (result.isFailure) {
                                    rollbackCommentCount()
                                    error = result.exceptionOrNull()?.message
                                        ?: "Comment could not be sent."
                                }
                                result
                            } catch (cancelled: CancellationException) {
                                rollbackCommentCount()
                                throw cancelled
                            } catch (exception: Exception) {
                                rollbackCommentCount()
                                error = exception.message?.takeIf { it.isNotBlank() }
                                    ?: "Comment could not be sent."
                                Result.failure(exception)
                            } finally {
                                commentingPostIds = commentingPostIds - postId
                            }
                        }
                    },
                    onEditComment = { commentId, body ->
                        PostsRepository.updateComment(commentId, body)
                    },
                    onDeleteComment = { commentId ->
                        val result = PostsRepository.deleteComment(commentId)
                        if (result.getOrDefault(false)) {
                            posts = posts.map { item ->
                                if (item.postId == post.postId) item.copy(commentCount = (item.commentCount - 1).coerceAtLeast(0))
                                else item
                            }
                        }
                        result
                    },
                    onEdit = { content, audience, audienceUserIds ->
                        val result = if (audience == "custom") {
                            PostsRepository.updatePostCustom(post.postId, content, audienceUserIds)
                        } else {
                            PostsRepository.updatePost(post.postId, content, audience)
                        }
                        if (result.isSuccess && result.getOrDefault(false)) {
                            posts = posts.map { item ->
                                if (item.postId == post.postId) item.copy(content = content.trim(), visibility = audience)
                                else item
                            }
                        }
                        result
                    },
                    onDelete = {
                        scope.launch {
                            val result = PostsRepository.deletePost(post.postId)
                            if (result.getOrDefault(false)) posts = posts.filterNot { it.postId == post.postId }
                            else if (result.isFailure) error = result.exceptionOrNull()?.message ?: "Post could not be deleted."
                        }
                    },
                    onRepostCreated = { scope.launch { loadFeedPage(refresh = true) } },
                    onStoryShared = {
                        scope.launch {
                            try {
                                stories = StoriesRepository.loadFeed()
                                storiesError = null
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (exception: Exception) {
                                storiesError = exception.message ?: "Stories could not be refreshed."
                            }
                        }
                    }
                )
            }
        }

        if (hasMorePosts && posts.isNotEmpty()) {
            item {
                NexoOutlinedActionButton(
                    text = if (loadingMore) "Loading more posts…" else "Load more posts",
                    onClick = { loadMorePosts() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading && !loadingMore,
                    loading = loadingMore
                )
            }
        }

        if (error != null) {
            item { NexoInlineError(error.orEmpty(), modifier = Modifier.fillMaxWidth().padding(NexoSpacing.xs)) }
        }
    }

    if (showResetFeedDialog) {
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { showResetFeedDialog = false },
            title = "Reset feed preferences?",
            message = "This clears Favorites, hidden-post choices, Show more/less feedback and active snoozes for your account. Your posts, friends and follows are unchanged.",
            confirmLabel = "Reset preferences",
            dismissLabel = "Cancel",
            destructive = true,
            onConfirm = {
                showResetFeedDialog = false
                scope.launch {
                    try {
                        val result = PostsRepository.resetFeedPreferences()
                        if (result.getOrDefault(false)) {
                            favoriteMemberIds = emptySet()
                            refresh()
                        } else {
                            error = result.exceptionOrNull()?.message
                                ?: "Feed preferences could not be reset."
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (exception: Exception) {
                        error = exception.message ?: "Feed preferences could not be reset."
                    }
                }
            }
        )
    }

    if (showStoryCreator) {
        NexoStoryCreateDialog(
            onDismiss = { showStoryCreator = false },
            friends = audienceFriends,
            defaultVisibility = defaultStoryVisibility,
            onSubmit = { mediaUri, caption, audience, photoEdits, videoEdits ->
                if (mediaUri == null) {
                    StoriesRepository.createTextStory(caption, audience)
                } else {
                    StoriesRepository.createMediaStory(context, mediaUri, caption, audience, photoEdits, videoEdits)
                }
                stories = StoriesRepository.loadFeed()
                storiesError = null
            },
            onSubmitCustom = { mediaUri, caption, audienceUserIds, photoEdits, videoEdits ->
                if (mediaUri == null) {
                    StoriesRepository.createTextStory(
                        caption,
                        "custom",
                        customAudienceUserIds = audienceUserIds
                    )
                } else {
                    StoriesRepository.createMediaStory(
                        context = context,
                        uri = mediaUri,
                        caption = caption,
                        visibility = "custom",
                        photoEdits = photoEdits,
                        videoEdits = videoEdits,
                        customAudienceUserIds = audienceUserIds
                    )
                }
                stories = StoriesRepository.loadFeed()
                storiesError = null
            }
        )
    }

    viewingStories?.let { group ->
        NexoStoryViewerDialog(
            stories = group,
            currentUserId = currentUserId,
            onDismiss = { viewingStories = null },
            onMarkViewed = { storyId -> StoriesRepository.markViewed(storyId) },
            onDelete = { storyId ->
                StoriesRepository.deleteStory(storyId)
                stories = StoriesRepository.loadFeed()
                storiesError = null
            },
            onOpenSharedPost = onOpenPost
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LivePostCard(
    post: NexoPost,
    isOwnPost: Boolean,
    isHighlighted: Boolean,
    isSaved: Boolean? = null,
    onSavedChanged: ((Boolean) -> Unit)? = null,
    onOpenMemberProfile: (String) -> Unit = {},
    isAuthorFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onPreference: (String) -> Unit = {},
    onSnoozeMember: () -> Unit = {},
    onReact: (String) -> Unit,
    onComment: suspend (String, String?, List<NexoCommentMediaUpload>) -> Result<Unit>,
    onEditComment: suspend (String, String) -> Result<Boolean>,
    onDeleteComment: suspend (String) -> Result<Boolean>,
    onEdit: suspend (String, String, Set<String>) -> Result<Boolean>,
    onDelete: () -> Unit,
    onRepostCreated: () -> Unit = {},
    onStoryShared: () -> Unit = {},
    canPinPost: Boolean = false,
    onPinToggle: (Boolean) -> Unit = {}
) {
    var reactionMenu by remember(post.postId) { mutableStateOf(false) }
    var isPostSaved by remember(post.postId) { mutableStateOf(isSaved == true) }
    var savingPost by remember(post.postId) { mutableStateOf(false) }
    LaunchedEffect(post.postId, isSaved) {
        if (isSaved != null) {
            isPostSaved = isSaved
        } else {
            val lookup = SavedItemsRepository.loadSavedItemIds("post", listOf(post.postId))
            if (lookup.isSuccess) {
                isPostSaved = post.postId in lookup.getOrDefault(emptySet())
            }
        }
    }
    var commentDialog by remember(post.postId) { mutableStateOf(false) }
    var commentDraft by remember(post.postId) { mutableStateOf("") }
    var replyingToComment by remember(post.postId) { mutableStateOf<NexoPostComment?>(null) }
    var comments by remember(post.postId) { mutableStateOf(emptyList<NexoPostComment>()) }
    var commentsLoading by remember(post.postId) { mutableStateOf(false) }
    var commentsLoadingMore by remember(post.postId) { mutableStateOf(false) }
    var commentHasMore by remember(post.postId) { mutableStateOf(false) }
    var commentNextCursorCreatedAt by remember(post.postId) { mutableStateOf<String?>(null) }
    var commentNextCursorId by remember(post.postId) { mutableStateOf<String?>(null) }
    var commentsError by remember(post.postId) { mutableStateOf<String?>(null) }
    var commentToReport by remember(post.postId) { mutableStateOf<NexoPostComment?>(null) }
    var submittingComment by remember(post.postId) { mutableStateOf(false) }
    var editingCommentId by remember(post.postId) { mutableStateOf<String?>(null) }
    var editingCommentDraft by remember(post.postId) { mutableStateOf("") }
    var savingCommentEdit by remember(post.postId) { mutableStateOf(false) }
    var commentToDelete by remember(post.postId) { mutableStateOf<NexoPostComment?>(null) }
    var deletingComment by remember(post.postId) { mutableStateOf(false) }
    var commentActionMenuId by remember(post.postId) { mutableStateOf<String?>(null) }
    var commentReactionMenuId by remember(post.postId) { mutableStateOf<String?>(null) }
    var reactingCommentIds by remember(post.postId) { mutableStateOf(emptySet<String>()) }
    var shareDialog by remember(post.postId) { mutableStateOf(false) }
    var shareDestinations by remember(post.postId) { mutableStateOf(emptyList<NexoConversationSummary>()) }
    var shareLoading by remember(post.postId) { mutableStateOf(false) }
    var shareError by remember(post.postId) { mutableStateOf<String?>(null) }
    var shareStatus by remember(post.postId) { mutableStateOf<String?>(null) }
    var sharingToConversation by remember(post.postId) { mutableStateOf<String?>(null) }
    var repostDialog by remember(post.postId) { mutableStateOf(false) }
    var repostComment by remember(post.postId) { mutableStateOf("") }
    var repostVisibility by remember(post.postId) { mutableStateOf("friends") }
    var repostVisibilityMenu by remember(post.postId) { mutableStateOf(false) }
    var storyShareDialog by remember(post.postId) { mutableStateOf(false) }
    var storyShareCaption by remember(post.postId) { mutableStateOf("") }
    var storyShareVisibility by remember(post.postId) { mutableStateOf("friends") }
    var storyShareVisibilityMenu by remember(post.postId) { mutableStateOf(false) }
    var storyShareCustomAudienceFriends by remember(post.postId) {
        mutableStateOf(emptyList<NexoCustomFriendAudienceMember>())
    }
    var storyShareCustomAudienceIds by remember(post.postId) { mutableStateOf<Set<String>>(emptySet()) }
    var storyShareAudienceLoading by remember(post.postId) { mutableStateOf(false) }
    var storySharing by remember(post.postId) { mutableStateOf(false) }
    var storyShareError by remember(post.postId) { mutableStateOf<String?>(null) }
    var reposting by remember(post.postId) { mutableStateOf(false) }
    var repostError by remember(post.postId) { mutableStateOf<String?>(null) }
    var deleteMenu by remember(post.postId) { mutableStateOf(false) }
    var showRecommendationExplanation by remember(post.postId) { mutableStateOf(false) }
    var editDialog by remember(post.postId) { mutableStateOf(false) }
    var editDraft by remember(post.postId) { mutableStateOf(post.content) }
    var editVisibility by remember(post.postId) { mutableStateOf(post.visibility) }
    var editVisibilityMenu by remember(post.postId) { mutableStateOf(false) }
    var editCustomAudienceFriends by remember(post.postId) {
        mutableStateOf(emptyList<NexoCustomFriendAudienceMember>())
    }
    var editCustomAudienceIds by remember(post.postId) { mutableStateOf<Set<String>>(emptySet()) }
    var originalEditCustomAudienceIds by remember(post.postId) { mutableStateOf<Set<String>>(emptySet()) }
    var editAudienceLoading by remember(post.postId) { mutableStateOf(false) }
    var savingEdit by remember(post.postId) { mutableStateOf(false) }
    var editError by remember(post.postId) { mutableStateOf<String?>(null) }
    var authorPhotoUrl by remember(post.postId, post.profilePhotoUrl) { mutableStateOf<String?>(null) }
    var postMedia by remember(post.postId) { mutableStateOf(emptyList<NexoPostAttachment>()) }
    var postMediaLoading by remember(post.postId) { mutableStateOf(true) }
    var mediaError by remember(post.postId) { mutableStateOf<String?>(null) }
    var selectedViewerMedia by remember(post.postId) { mutableStateOf<NexoPostAttachment?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var selectedCommentMedia by remember(post.postId) {
        mutableStateOf<List<SelectedCommentMediaFile>>(emptyList())
    }
    var loadingCommentMedia by remember(post.postId) { mutableStateOf(false) }
    val commentMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = NexoCommentMediaRules.MAX_ATTACHMENTS
        )
    ) { uris ->
        if (uris.isNotEmpty()) {
            val existingUris = selectedCommentMedia.map { it.uri.toString() }.toSet()
            val newUris = uris.distinctBy { it.toString() }
                .filterNot { it.toString() in existingUris }
            if (selectedCommentMedia.size + newUris.size > NexoCommentMediaRules.MAX_ATTACHMENTS) {
                commentsError = "A comment can contain up to four media files."
            } else if (newUris.isNotEmpty()) {
                scope.launch {
                    loadingCommentMedia = true
                    try {
                        val existingTotalBytes = selectedCommentMedia.sumOf { it.bytes.size.toLong() }
                        val prepared = withContext(Dispatchers.IO) {
                            val result = mutableListOf<SelectedCommentMediaFile>()
                            var totalBytes = existingTotalBytes
                            newUris.forEach { uri ->
                                val item = readSelectedCommentMedia(context, uri)
                                totalBytes += item.bytes.size
                                require(totalBytes <= NexoCommentMediaRules.MAX_TOTAL_SELECTION_SIZE_BYTES) {
                                    "Choose up to four files with a combined size of 25 MB or less."
                                }
                                result += item
                            }
                            result
                        }
                        val combined = selectedCommentMedia + prepared
                        require(
                            NexoCommentMediaRules.isValidSelection(
                                combined.map { it.bytes.size }
                            )
                        ) {
                            "Choose up to four files with a combined size of 25 MB or less."
                        }
                        selectedCommentMedia = combined
                        commentsError = null
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (exception: Exception) {
                        commentsError = exception.message
                            ?: "The selected comment media could not be loaded."
                    } finally {
                        loadingCommentMedia = false
                    }
                }
            }
        }
    }

    LaunchedEffect(post.authorId, post.profilePhotoUrl, isOwnPost) {
        authorPhotoUrl = null
        val path = post.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        authorPhotoUrl = try {
            if (isOwnPost) ProfileRepository.getPhotoSignedUrl(path)
            else ProfileRepository.getOtherMemberPhotoSignedUrl(post.authorId, path)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    LaunchedEffect(post.postId, post.sharedPostId) {
        postMediaLoading = true
        try {
            val mediaResult = PostsRepository.loadPostAttachments(post.sharedPostId ?: post.postId)
            if (mediaResult.isSuccess) {
                postMedia = mediaResult.getOrDefault(emptyList())
                mediaError = null
            } else {
                mediaError = mediaResult.exceptionOrNull()?.message ?: "Post media could not be loaded."
            }
        } finally {
            postMediaLoading = false
        }
    }

    fun openPostMedia(media: NexoPostAttachment) {
        if (media.signedUrl.isNullOrBlank()) {
            mediaError = "This media is temporarily unavailable."
            return
        }
        if (media.mediaType !in setOf("image", "video")) {
            mediaError = "This media type is not supported."
            return
        }
        selectedViewerMedia = media
    }

    fun updateCommentReaction(commentId: String, reaction: String) {
        if (commentId in reactingCommentIds) return
        reactingCommentIds = reactingCommentIds + commentId
        scope.launch {
            try {
                val result = PostsRepository.toggleCommentReaction(commentId, reaction)
                if (result.isSuccess) {
                    val reactionState = result.getOrThrow()
                    comments = comments.map { comment ->
                        if (comment.commentId == commentId) {
                            comment.copy(
                                reactionCount = reactionState.reactionCount,
                                viewerReaction = reactionState.viewerReaction
                            )
                        } else comment
                    }
                } else {
                    commentsError = result.exceptionOrNull()?.message
                        ?: "The comment reaction could not be saved."
                }
            } finally {
                reactingCommentIds = reactingCommentIds - commentId
            }
        }
    }

    suspend fun loadInitialComments() {
        if (commentsLoading) return

        commentsLoading = true
        commentsError = null
        commentNextCursorCreatedAt = null
        commentNextCursorId = null
        commentHasMore = false
        try {
            val result = PostsRepository.loadCommentPage(post.postId, limit = 20)
            if (result.isSuccess) {
                val page = result.getOrThrow()
                comments = page.comments
                commentHasMore = page.hasMore
                commentNextCursorCreatedAt = page.nextCursorCreatedAt
                commentNextCursorId = page.nextCursorCommentId
            } else {
                commentsError = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "Comments could not be loaded. Please try again."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            commentsError = exception.message?.takeIf { it.isNotBlank() }
                ?: "Comments could not be loaded. Please try again."
        } finally {
            commentsLoading = false
        }
    }

    fun loadMoreComments() {
        val createdAt = commentNextCursorCreatedAt ?: return
        val commentId = commentNextCursorId ?: return
        if (!commentHasMore || commentsLoadingMore || commentsLoading) return
        scope.launch {
            commentsLoadingMore = true
            commentsError = null
            try {
                val result = PostsRepository.loadCommentPage(
                    postId = post.postId,
                    afterCreatedAt = createdAt,
                    afterCommentId = commentId,
                    limit = 20
                )
                if (result.isSuccess) {
                    val page = result.getOrThrow()
                    comments = (comments + page.comments).distinctBy(NexoPostComment::commentId)
                    commentHasMore = page.hasMore
                    commentNextCursorCreatedAt = page.nextCursorCreatedAt
                    commentNextCursorId = page.nextCursorCommentId
                } else {
                    commentsError = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                        ?: "Older comments could not be loaded. Please try again."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                commentsError = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Older comments could not be loaded. Please try again."
            } finally {
                commentsLoadingMore = false
            }
        }
    }

    LaunchedEffect(commentDialog, post.postId) {
        if (commentDialog) loadInitialComments()
    }

    NexoSurfaceCard(
        shape = MaterialTheme.shapes.medium,
        border = if (isHighlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        containerColor = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f)
        else MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(NexoSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexoAvatar(
                    imageUrl = authorPhotoUrl,
                    displayName = post.authorName,
                    size = 42.dp
                )
                Spacer(Modifier.width(10.dp))
                Column(
                    Modifier.weight(1f).clickable(
                        onClickLabel = "Open ${post.authorName.ifBlank { "NEXO member" }} profile",
                        role = Role.Button
                    ) {
                        if (post.authorId.isNotBlank()) onOpenMemberProfile(post.authorId)
                    }
                ) {
                    Text(post.authorName.ifBlank { "NEXO member" }, fontWeight = FontWeight.SemiBold)
                    formatNexoPostMetaLine(post.feelingActivity, post.locationName)?.let { metaLine ->
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                    Text(
                        listOfNotNull(
                            post.username?.takeIf { it.isNotBlank() }?.let { "@$it" },
                            formatNexoPostTime(post.createdAt),
                            post.visibility.replace("_", " ")
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (post.isPinned) {
                        Text(
                            "📌 Pinned to profile",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Box {
                    NexoIconActionButton(
                        image = Icons.Default.MoreVert,
                        contentDescription = "Post options",
                        onClick = { deleteMenu = true }
                    )
                    DropdownMenu(expanded = deleteMenu, onDismissRequest = { deleteMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (isPostSaved) "Unsave post" else "Save post") },
                            enabled = !savingPost,
                            onClick = {
                                deleteMenu = false
                                if (!savingPost) {
                                    scope.launch {
                                        savingPost = true
                                        val result = SavedItemsRepository.toggleSaved(
                                            itemType = "post",
                                            itemId = post.postId
                                        )
                                        if (result.isSuccess) {
                                            val savedNow = result.getOrDefault(false)
                                            isPostSaved = savedNow
                                            onSavedChanged?.invoke(savedNow)
                                            shareStatus = if (savedNow) {
                                                "Saved to your Saved items."
                                            } else {
                                                "Removed from Saved items."
                                            }
                                        } else {
                                            shareStatus = result.exceptionOrNull()?.message
                                                ?: "Could not update saved state."
                                        }
                                        savingPost = false
                                    }
                                }
                            }
                        )
                        if (isOwnPost) {
                            NexoProfilePinMenuItem(
                                canPinPost = canPinPost,
                                isPinned = post.isPinned,
                                onToggle = { shouldPin ->
                                    deleteMenu = false
                                    onPinToggle(shouldPin)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit post") },
                                onClick = {
                                    editDraft = post.content
                                    editVisibility = post.visibility
                                    editError = null
                                    editCustomAudienceIds = emptySet()
                                    originalEditCustomAudienceIds = emptySet()
                                    editDialog = true
                                    deleteMenu = false
                                    scope.launch {
                                        editAudienceLoading = true
                                        try {
                                            editCustomAudienceFriends = FriendsRepository.loadAllCustomFriendAudienceMembers()
                                            if (post.visibility == "custom") {
                                                val loaded = PostsRepository.loadPostCustomAudience(post.postId).getOrThrow()
                                                editCustomAudienceIds = loaded
                                                originalEditCustomAudienceIds = loaded
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (exception: Exception) {
                                            editError = exception.message ?: "Custom audience could not be loaded."
                                        } finally {
                                            editAudienceLoading = false
                                        }
                                    }
                                }
                            )
                            if (post.sharedPostId == null) {
                                DropdownMenuItem(
                                    text = { Text("Repost to your feed") },
                                    onClick = {
                                        repostComment = ""
                                        repostVisibility = "friends"
                                        repostError = null
                                        repostDialog = true
                                        deleteMenu = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Share to your story") },
                                onClick = {
                                    storyShareCaption = ""
                                    storyShareVisibility = "friends"
                                    storyShareCustomAudienceIds = emptySet()
                                    storyShareCustomAudienceFriends = emptyList()
                                    storyShareAudienceLoading = false
                                    storyShareError = null
                                    storyShareDialog = true
                                    deleteMenu = false
                                }
                            )
                            DropdownMenuItem(text = { Text("Delete post") }, onClick = { deleteMenu = false; onDelete() })
                        } else {
                            DropdownMenuItem(
                                text = { Text(if (isAuthorFavorite) "Remove from Favorites" else "Add to Favorites") },
                                onClick = { deleteMenu = false; onToggleFavorite() }
                            )
                            if (post.sharedPostId == null) {
                                DropdownMenuItem(
                                    text = { Text("Repost to your feed") },
                                    onClick = {
                                        repostComment = ""
                                        repostVisibility = "friends"
                                        repostError = null
                                        repostDialog = true
                                        deleteMenu = false
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Share to your story") },
                                onClick = {
                                    storyShareCaption = ""
                                    storyShareVisibility = "friends"
                                    storyShareError = null
                                    storyShareDialog = true
                                    deleteMenu = false
                                }
                            )
                            DropdownMenuItem(text = { Text("Show more like this") }, onClick = { deleteMenu = false; onPreference("show_more") })
                            DropdownMenuItem(text = { Text("Show less like this") }, onClick = { deleteMenu = false; onPreference("show_less") })
                            DropdownMenuItem(text = { Text("Hide post") }, onClick = { deleteMenu = false; onPreference("hide") })
                            DropdownMenuItem(text = { Text("Snooze this member for 30 days") }, onClick = { deleteMenu = false; onSnoozeMember() })
                        }
                    }
                }
            }
            if (post.isSuggested) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Suggested for you",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    NexoTextButton(
                        onClick = { showRecommendationExplanation = true },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Why this post?", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(
                    post.recommendationReason?.takeIf { it.isNotBlank() }
                        ?: "NEXO selected this post for your feed.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (post.sharedPostId != null) {
                Text(
                    "↻ Shared a post",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(NexoSpacing.sm))
            if (post.content.isNotBlank()) {
                if (post.backgroundStyle != null && post.sharedPostId == null) {
                    NexoPostBackgroundSurface(
                        styleId = post.backgroundStyle,
                        content = post.content,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    val primaryAccent = MaterialTheme.colorScheme.primary
                    val richPostText = remember(post.content, primaryAccent) {
                        buildRichSocialAnnotatedString(post.content, primaryAccent)
                    }
                    val postLinkPreview = remember(post.content) {
                        extractFirstHttpUrl(post.content)
                    }
                    Text(richPostText, style = MaterialTheme.typography.bodyMedium)
                    if (postLinkPreview != null) {
                        Spacer(Modifier.height(8.dp))
                        NexoPostLinkPreviewCard(
                            preview = postLinkPreview,
                            onOpenUrl = { targetUrl ->
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(targetUrl)
                                        )
                                    )
                                }
                            }
                        )
                    }
                }
                if (postMedia.isNotEmpty()) Spacer(Modifier.height(10.dp))
            }
            if (post.sharedPostId != null) {
                NexoSurfaceCard(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    elevation = NexoElevation.flat,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(NexoSpacing.sm), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            post.sharedAuthorName?.ifBlank { "NEXO member" } ?: "NEXO member",
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            post.sharedContent.orEmpty().ifBlank { "Photo or video post" },
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 8
                        )
                        Text(
                            "Original post",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            if (postMediaLoading) {
                NexoLinearProgressIndicator(description = "Loading post media")
                Spacer(Modifier.height(NexoSpacing.xs))
            }
            if (postMedia.isNotEmpty() && postMedia.all { it.mediaType == "image" && !it.signedUrl.isNullOrBlank() }) {
                NexoPostPhotoCollage(
                    photos = postMedia,
                    onOpenPhoto = ::openPostMedia,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(NexoSpacing.xs))
            } else {
                postMedia.forEach { media ->
                    if (media.mediaType == "image" && !media.signedUrl.isNullOrBlank()) {
                        SubcomposeAsyncImage(
                            model = media.thumbnailSignedUrl ?: media.signedUrl,
                            contentDescription = "Photo: ${media.fileName}",
                            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 360.dp)
                                .clip(RoundedCornerShape(NexoRadii.small))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(
                                    onClickLabel = "Open photo ${media.fileName.takeIf { it.isNotBlank() } ?: "attachment"}",
                                    role = Role.Button
                                ) { openPostMedia(media) },
                            contentScale = ContentScale.Crop,
                            loading = {
                                NexoMediaLoadingPlaceholder(
                                    modifier = Modifier.fillMaxWidth().height(220.dp),
                                    description = "Loading post photo"
                                )
                            },
                            error = {
                                Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                                    Text("Image unavailable", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        )
                    } else if (media.mediaType == "video") {
                        if (!media.signedUrl.isNullOrBlank()) {
                            NexoVideoPoster(
                                source = media.signedUrl.orEmpty(),
                                modifier = Modifier.fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 360.dp),
                                contentScale = ContentScale.Crop,
                                description = "Video: ${media.fileName}",
                                onClick = { openPostMedia(media) }
                            )
                        } else {
                            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "Video preview unavailable",
                                    modifier = Modifier.padding(NexoSpacing.md),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                }
            }
            if (mediaError != null) {
                NexoInlineError(mediaError.orEmpty(), modifier = Modifier.fillMaxWidth())
            }
            NexoDivider(Modifier.padding(top = 13.dp, bottom = 5.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    val activeReaction = remember(post.viewerReaction) {
                        NexoReactionKind.fromKey(post.viewerReaction)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClickLabel = if (activeReaction != null) "Remove ${activeReaction.label}" else "Like post",
                                onLongClickLabel = "Choose a reaction",
                                role = Role.Button,
                                onClick = { onReact(activeReaction?.key ?: "like") },
                                onLongClick = { reactionMenu = true }
                            )
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeReaction?.emoji ?: "👍",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = activeReaction?.label ?: "Like",
                            color = activeReaction?.activeColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (activeReaction != null) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                        if (post.reactionCount > 0) {
                            Spacer(Modifier.width(NexoSpacing.xxs))
                            Text(
                                text = post.reactionCount.toString(),
                                color = activeReaction?.activeColor ?: MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    NexoFloatingReactionDock(
                        visible = reactionMenu,
                        selectedReaction = post.viewerReaction,
                        onSelect = onReact,
                        onDismiss = { reactionMenu = false }
                    )
                }
                NexoTextButton(
                    onClick = { commentDialog = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text("💬", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(5.dp))
                    Text("Comment", maxLines = 1)
                    if (post.commentCount > 0) {
                        Spacer(Modifier.width(NexoSpacing.xxs))
                        Text(post.commentCount.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                NexoTextButton(
                    onClick = {
                        shareDialog = true
                        shareError = null
                        shareStatus = null
                        shareLoading = true
                        scope.launch {
                            try {
                                val friendsResult = FriendsRepository.loadMyFriends(limit = 100)
                                if (!friendsResult.success) {
                                    shareError = friendsResult.error ?: "Conversations could not be loaded."
                                } else {
                                    val conversationsResult = MessagingRepository.loadMyConversations(
                                        friends = friendsResult.friends,
                                        limit = 100
                                    )
                                    if (conversationsResult.success) {
                                        shareDestinations = conversationsResult.data.orEmpty()
                                            .filter { it.conversationType in setOf("direct", "group") }
                                    } else {
                                        shareError = conversationsResult.error ?: "Conversations could not be loaded."
                                    }
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                shareError = "Conversations could not be loaded. Please try again."
                            } finally {
                                shareLoading = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
                ) {
                    Text("↗", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(5.dp))
                    Text("Share", maxLines = 1)
                }
            }
            if (shareStatus != null) {
                Text(shareStatus.orEmpty(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    selectedViewerMedia?.let { selected ->
        NexoMediaViewer(media = selected, onDismiss = { selectedViewerMedia = null })
    }

    if (storyShareDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!storySharing) storyShareDialog = false },
            title = { Text("Share to your story") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    NexoOutlinedTextField(
                        value = storyShareCaption,
                        onValueChange = { storyShareCaption = it.take(1000) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Add a message (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !storySharing && !storyShareAudienceLoading &&
                        (storyShareVisibility != "custom" || storyShareCustomAudienceIds.isNotEmpty()),
                        supportingText = { Text("${storyShareCaption.length}/1000") }
                    )
                    Box {
                        NexoOutlinedActionButton(
                            text = "Story audience: " + when (storyShareVisibility) {
                                "public" -> "Public"
                                "followers" -> "Followers"
                                "only_me" -> "Only me"
                                "custom" -> "Custom"
                                else -> "Friends"
                            },
                            onClick = { storyShareVisibilityMenu = true },
                            enabled = !storySharing
                        )
                        DropdownMenu(
                            expanded = storyShareVisibilityMenu,
                            onDismissRequest = { storyShareVisibilityMenu = false }
                        ) {
                            listOf(
                                "public" to "Public",
                                "friends" to "Friends",
                                "followers" to "Followers",
                                "only_me" to "Only me",
                                "custom" to "Custom"
                            ).forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.second) },
                                    onClick = {
                                        storyShareVisibility = option.first
                                        storyShareVisibilityMenu = false
                                        if (option.first == "custom" &&
                                            storyShareCustomAudienceFriends.isEmpty() &&
                                            !storyShareAudienceLoading
                                        ) {
                                            scope.launch {
                                                storyShareAudienceLoading = true
                                                try {
                                                    storyShareCustomAudienceFriends =
                                                        FriendsRepository.loadAllCustomFriendAudienceMembers()
                                                } catch (cancelled: CancellationException) {
                                                    throw cancelled
                                                } catch (exception: Exception) {
                                                    storyShareError = exception.message
                                                        ?: "Friends could not be loaded for the custom Story audience."
                                                } finally {
                                                    storyShareAudienceLoading = false
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (storyShareVisibility == "custom") {
                        Text(
                            "Custom audience · only selected friends can see this Story, and each viewer must also have permission to view the original post.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        when {
                            storyShareAudienceLoading -> NexoLoadingState(
                                message = "Loading friends…",
                                modifier = Modifier.fillMaxWidth()
                            )
                            storyShareCustomAudienceFriends.isEmpty() -> Text(
                                "You need active friends before creating a custom Story audience.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            else -> Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                storyShareCustomAudienceFriends.forEach { friend ->
                                    val selected = friend.userId in storyShareCustomAudienceIds
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            storyShareCustomAudienceIds = if (selected) {
                                                storyShareCustomAudienceIds - friend.userId
                                            } else if (storyShareCustomAudienceIds.size < 500) {
                                                storyShareCustomAudienceIds + friend.userId
                                            } else storyShareCustomAudienceIds
                                        }.padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = selected,
                                            enabled = !storySharing && (
                                                selected || storyShareCustomAudienceIds.size < 500
                                            ),
                                            onCheckedChange = { checked ->
                                                storyShareCustomAudienceIds = if (checked) {
                                                    storyShareCustomAudienceIds + friend.userId
                                                } else {
                                                    storyShareCustomAudienceIds - friend.userId
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                listOfNotNull(friend.firstName?.trim(), friend.lastName?.trim())
                                                    .filter { it.isNotBlank() }.joinToString(" ")
                                                    .ifBlank { friend.username ?: "NEXO member" },
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            friend.username?.let { username ->
                                                Text("@$username", style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            "${storyShareCustomAudienceIds.size}/500 selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "This story links to the original post. People can open it only while they still have permission to view that post; its original audience, blocks and privacy settings always apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    storyShareError?.let {
                        NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !storySharing,
                    onClick = {
                        scope.launch {
                            storySharing = true
                            storyShareError = null
                            try {
                                val originalPostId = post.sharedPostId ?: post.postId
                                StoriesRepository.createPostShareStory(
                                    postId = originalPostId,
                                    caption = storyShareCaption,
                                    visibility = storyShareVisibility,
                                    customAudienceUserIds = storyShareCustomAudienceIds
                                )
                                storyShareDialog = false
                                shareStatus = "Added to your story."
                                onStoryShared()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (exception: Exception) {
                                storyShareError = exception.message?.takeIf { it.isNotBlank() }
                                    ?: "The post couldn't be added to your story."
                            } finally {
                                storySharing = false
                            }
                        }
                    }
                ) {
                    if (storySharing) NexoInlineProgressIndicator(description = "Sharing story", size = 16.dp)
                    else Text("Share story")
                }
            },
            dismissButton = {
                NexoTextButton(
                    onClick = { storyShareDialog = false },
                    enabled = !storySharing
                ) { Text("Cancel") }
            }
        )
    }

    if (repostDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!reposting) repostDialog = false },
            title = { Text("Share to your feed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NexoOutlinedTextField(
                        value = repostComment,
                        onValueChange = { repostComment = it.take(5000) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Add a message (optional)") },
                        minLines = 2,
                        maxLines = 5,
                        enabled = !reposting,
                        supportingText = { Text("${repostComment.length}/5000") }
                    )
                    Box {
                        NexoOutlinedActionButton(
                            text = "Audience: " + when (repostVisibility) {
                                "public" -> "Public"
                                "followers" -> "Followers"
                                "only_me" -> "Only me"
                                "custom" -> "Custom"
                                else -> "Friends"
                            },
                            onClick = { repostVisibilityMenu = true },
                            enabled = !reposting
                        )
                        DropdownMenu(
                            expanded = repostVisibilityMenu,
                            onDismissRequest = { repostVisibilityMenu = false }
                        ) {
                            listOf(
                                "public" to "Public",
                                "friends" to "Friends",
                                "followers" to "Followers",
                                "only_me" to "Only me",
                                "custom" to "Custom"
                            ).forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.second) },
                                    onClick = {
                                        repostVisibility = option.first
                                        repostVisibilityMenu = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "The original post and its media keep their original audience. Your audience cannot make a private post public.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    repostError?.let { message ->
                        NexoInlineError(message, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !reposting,
                    onClick = {
                        scope.launch {
                            reposting = true
                            repostError = null
                            val result = PostsRepository.createRepost(
                                post.postId,
                                repostComment,
                                repostVisibility
                            )
                            if (result.isSuccess) {
                                repostDialog = false
                                shareStatus = "Repost published."
                                onRepostCreated()
                            } else {
                                repostError = result.exceptionOrNull()?.message ?: "Post could not be shared."
                            }
                            reposting = false
                        }
                    }
                ) {
                    if (reposting) NexoInlineProgressIndicator(description = "Reposting to feed", size = 16.dp)
                    else Text("Share")
                }
            },
            dismissButton = {
                NexoTextButton(onClick = { repostDialog = false }, enabled = !reposting) { Text("Cancel") }
            }
        )
    }

    if (shareDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (sharingToConversation == null) shareDialog = false },
            title = { Text("Share post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (post.sharedPostId == null) {
                            AssistChip(
                                onClick = {
                                    shareDialog = false
                                    repostComment = ""
                                    repostVisibility = "friends"
                                    repostError = null
                                    repostDialog = true
                                },
                                label = { Text("Repost", maxLines = 1) }
                            )
                        }
                        AssistChip(
                            onClick = {
                                shareDialog = false
                                storyShareCaption = ""
                                storyShareVisibility = "friends"
                                storyShareCustomAudienceIds = emptySet()
                                storyShareCustomAudienceFriends = emptyList()
                                storyShareAudienceLoading = false
                                storyShareError = null
                                storyShareDialog = true
                            },
                            label = { Text("Story", maxLines = 1) }
                        )
                        AssistChip(
                            enabled = !savingPost,
                            onClick = {
                                scope.launch {
                                    savingPost = true
                                    val result = SavedItemsRepository.toggleSaved("post", post.postId)
                                    if (result.isSuccess) {
                                        val savedNow = result.getOrDefault(false)
                                        isPostSaved = savedNow
                                        onSavedChanged?.invoke(savedNow)
                                        shareStatus = if (savedNow) "Saved to your Saved items." else "Removed from Saved items."
                                        shareDialog = false
                                    } else {
                                        shareError = result.exceptionOrNull()?.message ?: "Could not update saved state."
                                    }
                                    savingPost = false
                                }
                            },
                            label = { Text(if (isPostSaved) "Saved" else "Save", maxLines = 1) }
                        )
                        AssistChip(
                            onClick = {
                                val postUrl = buildNexoPostShareUrl(post.postId)
                                val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("NEXO post link", postUrl))
                                shareStatus = "Post link copied."
                                shareDialog = false
                            },
                            label = { Text("Copy link", maxLines = 1) }
                        )
                    }
                    NexoDivider()
                    Text(
                        "Send in Messenger · original audience and privacy settings still apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (shareLoading) {
                        NexoLoadingState(message = "Loading conversations…", modifier = Modifier.fillMaxWidth())
                    }
                    shareError?.let { message ->
                        NexoInlineError(message, modifier = Modifier.fillMaxWidth())
                    }
                    if (!shareLoading && shareError == null && shareDestinations.isEmpty()) {
                        Text("No available conversations were found.")
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)
                    ) {
                        items(shareDestinations, key = { it.conversationId }) { destination ->
                            NexoTextButton(
                                enabled = sharingToConversation == null,
                                onClick = {
                                    scope.launch {
                                        sharingToConversation = destination.conversationId
                                        shareError = null
                                        val result = MessagingRepository.sendPostShare(
                                            destination.conversationId,
                                            post.postId
                                        )
                                        if (result.success) {
                                            shareDialog = false
                                            shareStatus = "Shared with ${destination.otherUserName}."
                                        } else {
                                            shareError = result.error ?: "Post could not be shared."
                                        }
                                        sharingToConversation = null
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(destination.otherUserName, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (destination.conversationType == "group") "Group conversation" else "Direct conversation",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (sharingToConversation == destination.conversationId) {
                                    NexoInlineProgressIndicator(description = "Sharing post to conversation", size = 18.dp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { shareDialog = false }, enabled = sharingToConversation == null) {
                    Text("Close")
                }
            }
        )
    }

    if (editDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!savingEdit) editDialog = false },
            title = { Text("Edit post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NexoOutlinedTextField(
                        value = editDraft,
                        onValueChange = { editDraft = it.take(5000) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Post text") },
                        minLines = 3,
                        maxLines = 7,
                        enabled = !savingEdit,
                        supportingText = { Text("${editDraft.length}/5000") }
                    )
                    Box {
                        NexoOutlinedActionButton(
                            text = "Audience: " + when (editVisibility) {
                                "public" -> "Public"
                                "followers" -> "Followers"
                                "only_me" -> "Only me"
                                else -> "Friends"
                            },
                            onClick = { editVisibilityMenu = true },
                            enabled = !savingEdit
                        )
                        DropdownMenu(
                            expanded = editVisibilityMenu,
                            onDismissRequest = { editVisibilityMenu = false }
                        ) {
                            listOf(
                                "public" to "Public",
                                "friends" to "Friends",
                                "followers" to "Followers",
                                "only_me" to "Only me"
                            ).forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.second) },
                                    onClick = {
                                        editVisibility = option.first
                                        editVisibilityMenu = false
                                    }
                                )
                            }
                        }
                    }
                    if (editVisibility == "custom") {
                        Text(
                            "Custom audience · only selected friends can view this post",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        when {
                            editAudienceLoading -> NexoLoadingState(
                                message = "Loading friends and saved audience…",
                                modifier = Modifier.fillMaxWidth()
                            )
                            editCustomAudienceFriends.isEmpty() -> Text(
                                "You need active friends before creating a custom audience.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            else -> Column(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                editCustomAudienceFriends.forEach { friend ->
                                    val selected = friend.userId in editCustomAudienceIds
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            editCustomAudienceIds = if (selected) {
                                                editCustomAudienceIds - friend.userId
                                            } else if (editCustomAudienceIds.size < 500) {
                                                editCustomAudienceIds + friend.userId
                                            } else editCustomAudienceIds
                                        }.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = selected,
                                            enabled = !savingEdit && (selected || editCustomAudienceIds.size < 500),
                                            onCheckedChange = { checked ->
                                                editCustomAudienceIds = if (checked) {
                                                    editCustomAudienceIds + friend.userId
                                                } else {
                                                    editCustomAudienceIds - friend.userId
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                listOfNotNull(friend.firstName?.trim(), friend.lastName?.trim())
                                                    .filter { it.isNotBlank() }.joinToString(" ")
                                                    .ifBlank { friend.username ?: "NEXO member" },
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            friend.username?.let { username ->
                                                Text("@$username", style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            "${editCustomAudienceIds.size}/500 selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Existing photos and videos will stay attached to this post.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    editError?.let { message ->
                        NexoInlineError(message, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !savingEdit && !editAudienceLoading &&
                        (editVisibility != "custom" || editCustomAudienceIds.isNotEmpty()) &&
                        (editDraft.trim() != post.content || editVisibility != post.visibility ||
                            (editVisibility == "custom" && editCustomAudienceIds != originalEditCustomAudienceIds)),
                    onClick = {
                        scope.launch {
                            savingEdit = true
                            editError = null
                            val result = onEdit(editDraft, editVisibility, editCustomAudienceIds)
                            if (result.isSuccess && result.getOrDefault(false)) {
                                editDialog = false
                            } else {
                                editError = result.exceptionOrNull()?.message
                                    ?: "Post could not be updated. Please try again."
                            }
                            savingEdit = false
                        }
                    }
                ) {
                    if (savingEdit) NexoInlineProgressIndicator(description = "Saving post edit", size = 16.dp)
                    else Text("Save changes")
                }
            },
            dismissButton = {
                NexoTextButton(onClick = { editDialog = false }, enabled = !savingEdit) { Text("Cancel") }
            }
        )
    }

    if (commentDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!submittingComment) {
                    commentDialog = false
                    replyingToComment = null
                    selectedCommentMedia = emptyList()
                }
            },
            title = { Text("Comments (${post.commentCount})") },
            text = {
                var commentSortOrder by remember(post.postId) { mutableStateOf(NexoCommentSortOrder.MOST_RELEVANT) }
                val sortedComments = remember(comments, commentSortOrder) {
                    sortPostComments(comments, commentSortOrder)
                }
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (comments.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexoCommentSortOrder.entries.forEach { order ->
                                FilterChip(
                                    selected = commentSortOrder == order,
                                    onClick = { commentSortOrder = order },
                                    label = { Text(order.label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                    when {
                        commentsLoading && comments.isEmpty() -> NexoLoadingState(
                            message = "Loading comments…",
                            modifier = Modifier.fillMaxWidth()
                        )
                        commentsError != null && comments.isEmpty() -> NexoErrorState(
                            message = commentsError.orEmpty(),
                            onRetry = { scope.launch { loadInitialComments() } },
                            modifier = Modifier.fillMaxWidth()
                        )
                        comments.isEmpty() -> Text("No comments yet. Start the conversation.")
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (commentsError != null) {
                                item(key = "comment-page-error") {
                                    NexoInlineError(
                                        commentsError.orEmpty(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            items(sortedComments, key = { it.commentId }) { comment ->
                                Column(
                                    Modifier.fillMaxWidth().padding(
                                        start = if (comment.parentCommentId != null) 24.dp else 0.dp
                                    )
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            comment.authorName.ifBlank { "NEXO member" } +
                                                (if (comment.isOwnComment) " · You" else ""),
                                            modifier = Modifier.weight(1f),
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Box {
                                            NexoIconActionButton(
                                                image = Icons.Default.MoreVert,
                                                contentDescription = "Comment options",
                                                onClick = { commentActionMenuId = comment.commentId }
                                            )
                                            DropdownMenu(
                                                expanded = commentActionMenuId == comment.commentId,
                                                onDismissRequest = { commentActionMenuId = null }
                                            ) {
                                                if (comment.isOwnComment) {
                                                    DropdownMenuItem(
                                                        text = { Text("Edit comment") },
                                                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                                        onClick = {
                                                            editingCommentId = comment.commentId
                                                            editingCommentDraft = comment.body
                                                            commentActionMenuId = null
                                                        }
                                                    )
                                                }
                                                if (comment.isOwnComment || isOwnPost) {
                                                    DropdownMenuItem(
                                                        text = { Text("Delete comment") },
                                                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                                                        onClick = {
                                                            commentToDelete = comment
                                                            commentActionMenuId = null
                                                        }
                                                    )
                                                }
                                                if (!comment.isOwnComment) {
                                                    DropdownMenuItem(
                                                        text = { Text("Report comment") },
                                                        onClick = {
                                                            commentToReport = comment
                                                            commentActionMenuId = null
                                                            commentDialog = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (editingCommentId == comment.commentId) {
                                        NexoOutlinedTextField(
                                            value = editingCommentDraft,
                                            onValueChange = { editingCommentDraft = it.take(2000) },
                                            modifier = Modifier.fillMaxWidth(),
                                            minLines = 2,
                                            maxLines = 4,
                                            enabled = !savingCommentEdit
                                        )
                                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                            NexoTextButton(
                                                onClick = { editingCommentId = null },
                                                enabled = !savingCommentEdit
                                            ) { Text("Cancel") }
                                            NexoTextButton(
                                                onClick = {
                                                    scope.launch {
                                                        savingCommentEdit = true
                                                        commentsError = null
                                                        val result = onEditComment(comment.commentId, editingCommentDraft)
                                                        if (result.getOrDefault(false)) {
                                                            comments = comments.map {
                                                                if (it.commentId == comment.commentId) it.copy(body = editingCommentDraft.trim()) else it
                                                            }
                                                            editingCommentId = null
                                                        } else {
                                                            commentsError = result.exceptionOrNull()?.message
                                                                ?: "Comment could not be updated."
                                                        }
                                                        savingCommentEdit = false
                                                    }
                                                },
                                                enabled = !savingCommentEdit && editingCommentDraft.isNotBlank() &&
                                                    editingCommentDraft.trim() != comment.body
                                            ) {
                                                if (savingCommentEdit) NexoInlineProgressIndicator(description = "Saving comment edit", size = 15.dp)
                                                else Text("Save")
                                            }
                                        }
                                    } else {
                                        val commentAccent = MaterialTheme.colorScheme.primary
                                        val richCommentBody = remember(comment.body, commentAccent) {
                                            buildRichSocialAnnotatedString(comment.body, commentAccent)
                                        }
                                        Text(richCommentBody, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    comment.attachments.forEach { attachment ->
                                        val mediaUrl = attachment.signedUrl
                                        if (attachment.mediaType == "image" && !mediaUrl.isNullOrBlank()) {
                                            SubcomposeAsyncImage(
                                                model = mediaUrl,
                                                contentDescription = "Comment attachment: ${attachment.fileName}",
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(max = 220.dp)
                                                    .clip(RoundedCornerShape(NexoRadii.medium)),
                                                contentScale = ContentScale.Fit
                                            )
                                        } else if (attachment.mediaType == "video" && !mediaUrl.isNullOrBlank()) {
                                            NexoInlineVideoPreview(
                                                source = mediaUrl,
                                                modifier = Modifier.fillMaxWidth().height(220.dp),
                                                contentScale = ContentScale.Fit,
                                                description = "Comment video: ${attachment.fileName}"
                                            )
                                        } else {
                                            Text(
                                                "Attachment temporarily unavailable",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    Text(
                                        comment.createdAt.replace("T", " ").take(16),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                                    ) {
                                        Box {
                                            val selectedReaction = NexoCommentReactions.find(comment.viewerReaction)
                                            NexoTextButton(
                                                onClick = { commentReactionMenuId = comment.commentId },
                                                enabled = comment.commentId !in reactingCommentIds
                                            ) {
                                                Text(
                                                    selectedReaction?.let { "${it.emoji} ${it.label}" } ?: "React",
                                                    color = if (selectedReaction != null) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                            NexoReactionPicker(
                                                visible = commentReactionMenuId == comment.commentId,
                                                selectedReaction = comment.viewerReaction,
                                                onDismiss = { commentReactionMenuId = null },
                                                onSelect = { reaction ->
                                                    commentReactionMenuId = null
                                                    updateCommentReaction(comment.commentId, reaction)
                                                }
                                            )
                                        }
                                        if (comment.reactionCount > 0) {
                                            Text(
                                                comment.reactionCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        if (comment.parentCommentId == null) {
                                            NexoTextButton(
                                                onClick = { replyingToComment = comment },
                                                enabled = !submittingComment
                                            ) {
                                                Text("Reply", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "comment-cursor-more") {
                                if (commentHasMore) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        NexoOutlinedActionButton(
                                            text = if (commentsLoadingMore) "Loading comments…" else "Load older comments",
                                            onClick = { loadMoreComments() },
                                            enabled = !commentsLoadingMore,
                                            loading = commentsLoadingMore
                                        )
                                    }
                                }
                            }
                        }
                    }
                    replyingToComment?.let { parent ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Replying to ${parent.authorName.ifBlank { "NEXO member" }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            NexoTextButton(
                                onClick = { replyingToComment = null },
                                enabled = !submittingComment
                            ) { Text("Cancel") }
                        }
                    }
                    selectedCommentMedia.forEachIndexed { index, media ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                        ) {
                            if (media.mimeType.startsWith("image/")) {
                                SubcomposeAsyncImage(
                                    model = media.uri,
                                    contentDescription = "Selected comment image preview ${index + 1}",
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(NexoRadii.small)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    Icons.Default.PlayCircleOutline,
                                    contentDescription = "Selected video ${index + 1}",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Text(
                                media.fileName,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                style = MaterialTheme.typography.bodySmall
                            )
                            NexoIconActionButton(
                                image = Icons.Default.Close,
                                contentDescription = "Remove selected comment media ${index + 1}",
                                onClick = {
                                    selectedCommentMedia = selectedCommentMedia.filterIndexed { itemIndex, _ ->
                                        itemIndex != index
                                    }
                                },
                                enabled = !submittingComment && !loadingCommentMedia
                            )
                        }
                    }
                    NexoOutlinedActionButton(
                        text = "Attach media (${selectedCommentMedia.size}/${NexoCommentMediaRules.MAX_ATTACHMENTS})",
                        onClick = {
                            commentMediaPicker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                )
                            )
                        },
                        enabled = !submittingComment &&
                            !loadingCommentMedia &&
                            selectedCommentMedia.size < NexoCommentMediaRules.MAX_ATTACHMENTS,
                        leadingIcon = {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                        }
                    )
                    Text(
                        "Up to four photos, GIFs or videos · 25 MB combined",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loadingCommentMedia) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NexoInlineProgressIndicator(description = "Preparing comment attachment", size = 16.dp)
                            Spacer(Modifier.width(NexoSpacing.xs))
                            Text("Preparing attachment…", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    NexoOutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it.take(2000) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(if (replyingToComment == null) "Write a comment…" else "Write a reply…") },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !submittingComment && !loadingCommentMedia
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            "${commentDraft.length}/2000",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (commentDraft.length >= 1900) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = commentDraft.isNotBlank() && !submittingComment && !loadingCommentMedia,
                    onClick = {
                        val body = commentDraft
                        scope.launch {
                            submittingComment = true
                            commentsError = null
                            val replyTarget = replyingToComment
                            val uploads = selectedCommentMedia.map { media ->
                                NexoCommentMediaUpload(
                                    fileName = media.fileName,
                                    mimeType = media.mimeType,
                                    bytes = media.bytes
                                )
                            }
                            val result = onComment(body, replyTarget?.commentId, uploads)
                            if (result.isSuccess) {
                                commentDraft = ""
                                selectedCommentMedia = emptyList()
                                replyingToComment = null
                                commentNextCursorCreatedAt = null
                                commentNextCursorId = null
                                val refreshed = PostsRepository.loadCommentPage(post.postId, limit = 20)
                                if (refreshed.isSuccess) {
                                    val page = refreshed.getOrThrow()
                                    comments = page.comments
                                    commentHasMore = page.hasMore
                                    commentNextCursorCreatedAt = page.nextCursorCreatedAt
                                    commentNextCursorId = page.nextCursorCommentId
                                } else {
                                    commentsError = refreshed.exceptionOrNull()?.message
                                        ?: "Comment was added, but the list could not refresh."
                                }
                            } else {
                                commentsError = result.exceptionOrNull()?.message ?: "Comment could not be added."
                            }
                            submittingComment = false
                        }
                    }
                ) {
                    if (submittingComment) NexoInlineProgressIndicator(description = "Submitting comment", size = 16.dp)
                    else Text(if (replyingToComment == null) "Comment" else "Reply")
                }
            },
            dismissButton = {
                NexoTextButton(
                    onClick = {
                        commentDialog = false
                        replyingToComment = null
                        selectedCommentMedia = emptyList()
                    },
                    enabled = !submittingComment
                ) { Text("Close") }
            }
        )
    }

    commentToReport?.let { selectedComment ->
        NexoCommentReportDialog(
            comment = selectedComment,
            onDismiss = { commentToReport = null }
        )
    }

    commentToDelete?.let { selected ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!deletingComment) commentToDelete = null },
            title = "Delete comment?",
            message = "This comment will be removed from the post.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            destructive = true,
            loading = deletingComment,
            onConfirm = {
                if (!deletingComment) {
                    scope.launch {
                        deletingComment = true
                        commentsError = null
                        try {
                            val result = onDeleteComment(selected.commentId)
                            if (result.getOrDefault(false)) {
                                comments = comments.filterNot {
                                    it.commentId == selected.commentId || it.parentCommentId == selected.commentId
                                }
                                if (editingCommentId == selected.commentId) editingCommentId = null
                                commentToDelete = null
                            } else {
                                commentsError = result.exceptionOrNull()?.message
                                    ?: "Comment could not be deleted."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (exception: Exception) {
                            commentsError = exception.message?.takeIf { it.isNotBlank() }
                                ?: "Comment could not be deleted. Please try again."
                        } finally {
                            deletingComment = false
                        }
                    }
                }
            }
        )
    }

    
    if (showRecommendationExplanation) {
        NexoAlertDialog(
            onDismissRequest = { showRecommendationExplanation = false },
            title = { Text("Why you're seeing this post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        post.recommendationReason?.takeIf { it.isNotBlank() }
                            ?: "NEXO selected this post for your feed, but no more specific reason is available."
                    )
                    Text(
                        "You can shape future recommendations using the post menu: Show more like this, Show less like this, Hide post, or Snooze this member.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showRecommendationExplanation = false }) {
                    Text("Got it")
                }
            }
        )
    }

}


@Composable
private fun HomeConnectionsStrip(
    friends: List<NexoFriendListMember>,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onlineStatuses: Map<String, Boolean>,
    photoUrls: Map<String, String>,
    onOpenMemberProfile: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText(
                    "Friends",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Quick connections from your community",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                if (friends.isNotEmpty()) friends.size.toString() + " loaded" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when {
            loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoInlineProgressIndicator(description = "Loading friends", size = 18.dp)
                    Spacer(Modifier.width(9.dp))
                    Text("Loading friends…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            friends.isEmpty() && error != null -> {
                NexoErrorState(
                    message = error,
                    onRetry = onRetry,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            friends.isEmpty() -> {
                Text(
                    "Your accepted friends will appear here.",
                    modifier = Modifier.padding(vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(friends.take(12), key = { it.userId }) { friend ->
                        val displayName = listOfNotNull(
                            friend.firstName?.takeIf { it.isNotBlank() },
                            friend.lastName?.takeIf { it.isNotBlank() }
                        ).joinToString(" ").ifBlank { friend.username ?: "NEXO member" }
                        val initials = listOfNotNull(
                            friend.firstName?.firstOrNull(),
                            friend.lastName?.firstOrNull()
                        ).joinToString("").ifBlank {
                            friend.username?.firstOrNull()?.uppercase() ?: "N"
                        }
                        val isOnline = onlineStatuses[friend.userId] == true

                        Column(
                            modifier = Modifier.width(68.dp).clickable(
                                onClickLabel = "Open $displayName profile",
                                role = Role.Button
                            ) {
                                onOpenMemberProfile(friend.userId)
                            },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(58.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                val photoUrl = photoUrls[friend.userId]
                                if (!photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = "$displayName profile photo",
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        initials,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                if (isOnline) {
                                    Box(
                                        modifier = Modifier.align(Alignment.BottomEnd)
                                            .size(16.dp).clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier.size(10.dp).clip(CircleShape)
                                                .background(Color(0xFF16A34A))
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                displayName,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                if (isOnline) "Online" else "Friend",
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnline) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
