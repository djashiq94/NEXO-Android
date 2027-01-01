package com.nexo.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.ThumbUpOffAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun NexoPagesScreen(
    currentUserId: String? = PostsRepository.currentUserId(),
    openCreateInitially: Boolean = false,
    onInitialCreateConsumed: () -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedFilter by rememberSaveable(currentUserId) { mutableStateOf(NexoPagesFilter.DISCOVER) }
    var searchQuery by rememberSaveable(currentUserId) { mutableStateOf("") }
    var refreshNonce by remember(currentUserId) { mutableIntStateOf(0) }
    var pages by remember(currentUserId) { mutableStateOf<List<NexoPageItem>>(emptyList()) }
    var loading by remember(currentUserId) { mutableStateOf(true) }
    var errorMessage by remember(currentUserId) { mutableStateOf<String?>(null) }
    var detailFollowError by remember(currentUserId) { mutableStateOf<String?>(null) }
    var statusBanner by remember(currentUserId) { mutableStateOf<String?>(null) }
    var working by remember(currentUserId) { mutableStateOf(false) }
    var inFlightFollowPageIds by remember(currentUserId) { mutableStateOf<Set<String>>(emptySet()) }

    var showCreateDialog by rememberSaveable(currentUserId) { mutableStateOf(false) }
    var createSubmitError by remember(currentUserId) { mutableStateOf<String?>(null) }
    var selectedPageId by rememberSaveable(currentUserId) { mutableStateOf<String?>(null) }
    var selectedPageSnapshot by remember(currentUserId) { mutableStateOf<NexoPageItem?>(null) }

    val activePage = remember(selectedPageId, selectedPageSnapshot, pages) {
        val targetId = selectedPageId ?: return@remember null
        pages.firstOrNull { it.pageId == targetId }
            ?: selectedPageSnapshot?.takeIf { it.pageId == targetId }
    }

    LaunchedEffect(openCreateInitially) {
        if (openCreateInitially) {
            createSubmitError = null
            showCreateDialog = true
            onInitialCreateConsumed()
        }
    }

    LaunchedEffect(currentUserId, selectedFilter, searchQuery, refreshNonce) {
        if (searchQuery.isNotBlank()) {
            delay(220)
        }
        loading = true
        errorMessage = null
        try {
            PagesRepository.loadPages(
                filter = selectedFilter,
                search = searchQuery
            ).onSuccess { loaded ->
                pages = loaded
                selectedPageId?.let { targetId ->
                    loaded.firstOrNull { it.pageId == targetId }?.let { fresh ->
                        selectedPageSnapshot = fresh
                    }
                }
            }.onFailure { err ->
                errorMessage = err.message ?: "Pages could not be loaded."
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

    fun togglePageFollow(pageId: String, fromDetail: Boolean = false) {
        if (pageId in inFlightFollowPageIds) return
        val filterAtStart = selectedFilter
        inFlightFollowPageIds = inFlightFollowPageIds + pageId
        scope.launch {
            if (fromDetail) {
                detailFollowError = null
            } else {
                errorMessage = null
            }
            try {
                PagesRepository.toggleFollow(pageId)
                    .onSuccess { result ->
                        pages = applyNexoPageFollowUpdate(pages, pageId, result)
                        selectedPageSnapshot = selectedPageSnapshot?.let { current ->
                            if (current.pageId == pageId) {
                                current.copy(
                                    isFollowing = result.isFollowing,
                                    followerCount = result.followerCount
                                )
                            } else {
                                current
                            }
                        }
                        if (selectedFilter == filterAtStart && selectedFilter == NexoPagesFilter.FOLLOWING && !result.isFollowing) {
                            pages = pages.filterNot { it.pageId == pageId }
                        }
                    }
                    .onFailure { err ->
                        val msg = err.message ?: "Could not update follow status."
                        if (fromDetail) {
                            detailFollowError = msg
                        } else {
                            errorMessage = msg
                        }
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                inFlightFollowPageIds = inFlightFollowPageIds - pageId
            }
        }
    }

    activePage?.let { page ->
        NexoPageDetailScreen(
            page = page,
            followInFlight = page.pageId in inFlightFollowPageIds,
            externalError = detailFollowError,
            onClearExternalError = { detailFollowError = null },
            onBack = {
                selectedPageId = null
                selectedPageSnapshot = null
                detailFollowError = null
            },
            onToggleFollow = { togglePageFollow(page.pageId, fromDetail = true) },
            onPostCountChanged = { delta ->
                val targetId = page.pageId
                selectedPageSnapshot = selectedPageSnapshot?.let { cur ->
                    if (cur.pageId == targetId) {
                        cur.copy(postCount = (cur.postCount + delta).coerceAtLeast(0L))
                    } else {
                        cur
                    }
                }
                pages = pages.map { existing ->
                    if (existing.pageId == targetId) {
                        existing.copy(postCount = (existing.postCount + delta).coerceAtLeast(0L))
                    } else {
                        existing
                    }
                }
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Pages",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = {
                    createSubmitError = null
                    showCreateDialog = true
                },
                enabled = !working
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Create")
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(NexoPagesFilter.entries) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }
            NexoOutlinedTextField(
                value = searchQuery,
                onValueChange = { if (it.length <= 120) searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Search Pages & creators") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
            )
        }

        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (loading) {
            NexoLinearProgressIndicator(description = "Loading pages")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusBanner?.let { banner ->
                item(key = "pages-status-banner") {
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
                item(key = "pages-error-banner") {
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!loading && pages.isEmpty() && errorMessage == null) {
                item(key = "pages-empty") {
                    NexoEmptyState(
                        title = if (searchQuery.isNotBlank()) {
                            "No matching Pages"
                        } else {
                            "No Pages here yet"
                        },
                        message = if (selectedFilter == NexoPagesFilter.MINE) {
                            "Create a Page for your brand, community, or creator profile."
                        } else {
                            "Discover Pages or create your own to publish updates to followers."
                        },
                        icon = Icons.Default.Flag
                    )
                }
            } else {
                items(pages, key = { it.pageId }) { page ->
                    val followInFlight = page.pageId in inFlightFollowPageIds
                    val followerWord = if (page.followerCount == 1L) "follower" else "followers"
                    val postWord = if (page.postCount == 1L) "post" else "posts"

                    NexoSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                selectedPageId = page.pageId
                                selectedPageSnapshot = page
                                detailFollowError = null
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                NexoAvatar(
                                    imageUrl = null,
                                    displayName = page.name,
                                    size = 48.dp,
                                    fallbackIcon = Icons.Default.Flag
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = page.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${page.handle} · ${page.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${page.followerCount} $followerWord · ${page.postCount} $postWord",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (page.isFollowing) {
                                    OutlinedButton(
                                        enabled = !followInFlight,
                                        onClick = { togglePageFollow(page.pageId) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("Following")
                                    }
                                } else {
                                    Button(
                                        enabled = !followInFlight,
                                        onClick = { togglePageFollow(page.pageId) },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text("Follow")
                                    }
                                }
                            }

                            if (page.bio.isNotBlank()) {
                                Text(
                                    text = page.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NexoCreatePageDialog(
            working = working,
            submitError = createSubmitError,
            onClearError = { createSubmitError = null },
            onDismiss = {
                if (!working) {
                    showCreateDialog = false
                    createSubmitError = null
                }
            },
            onCreate = { name, handle, category, bio, website, location ->
                scope.launch {
                    working = true
                    createSubmitError = null
                    statusBanner = null
                    try {
                        PagesRepository.createPage(
                            name = name,
                            handle = handle,
                            category = category,
                            bio = bio,
                            websiteUrl = website,
                            locationText = location
                        ).onSuccess {
                            showCreateDialog = false
                            createSubmitError = null
                            statusBanner = "Page \"$name\" created!"
                            val filterChanged = selectedFilter != NexoPagesFilter.MINE
                            val searchChanged = searchQuery.isNotEmpty()
                            searchQuery = ""
                            selectedFilter = NexoPagesFilter.MINE
                            if (!filterChanged && !searchChanged) {
                                requestRefresh()
                            }
                        }.onFailure { err ->
                            createSubmitError = err.message ?: "Page could not be created."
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
}

@Composable
private fun NexoPageDetailScreen(
    page: NexoPageItem,
    followInFlight: Boolean,
    externalError: String?,
    onClearExternalError: () -> Unit,
    onBack: () -> Unit,
    onToggleFollow: () -> Unit,
    onPostCountChanged: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var posts by remember(page.pageId) { mutableStateOf<List<NexoPagePost>>(emptyList()) }
    var loading by remember(page.pageId) { mutableStateOf(true) }
    var working by remember(page.pageId) { mutableStateOf(false) }
    var inFlightLikePostIds by remember(page.pageId) { mutableStateOf<Set<String>>(emptySet()) }
    var errorMessage by remember(page.pageId) { mutableStateOf<String?>(null) }
    var draftContent by rememberSaveable(page.pageId) { mutableStateOf("") }
    var deleteTarget by remember(page.pageId) { mutableStateOf<NexoPagePost?>(null) }
    var deleteError by remember(page.pageId) { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    suspend fun loadPosts() {
        loading = true
        errorMessage = null
        try {
            PagesRepository.loadPagePosts(page.pageId)
                .onSuccess { posts = it }
                .onFailure { err -> errorMessage = err.message ?: "Page posts could not be loaded." }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    LaunchedEffect(page.pageId) {
        loadPosts()
    }

    val followerWord = if (page.followerCount == 1L) "follower" else "followers"
    val postWord = if (page.postCount == 1L) "post" else "posts"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to pages")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = page.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${page.handle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (page.isFollowing) {
                OutlinedButton(enabled = !followInFlight, onClick = onToggleFollow) {
                    Text("Following")
                }
            } else {
                Button(enabled = !followInFlight, onClick = onToggleFollow) {
                    Text("Follow")
                }
            }
        }

        if (loading) {
            NexoLinearProgressIndicator(description = "Loading page posts")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "page-header-card") {
                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NexoAvatar(
                                imageUrl = null,
                                displayName = page.name,
                                size = 56.dp,
                                fallbackIcon = Icons.Default.Flag
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = page.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (page.bio.isNotBlank()) {
                            Text(text = page.bio, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (page.locationText.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = page.locationText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (page.websiteUrl.isNotBlank()) {
                            val websiteUrl = page.websiteUrl.trim()
                            val isSafeHttp = websiteUrl.startsWith("https://", ignoreCase = true) ||
                                websiteUrl.startsWith("http://", ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = isSafeHttp) {
                                        try {
                                            uriHandler.openUri(websiteUrl)
                                        } catch (_: Exception) {
                                            errorMessage = "Could not open website link."
                                        }
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Language,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = websiteUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = "${page.followerCount} $followerWord · ${page.postCount} $postWord",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (page.isOwner) {
                item(key = "page-owner-composer") {
                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Publish as ${page.name}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            NexoOutlinedTextField(
                                value = draftContent,
                                onValueChange = { if (it.length <= 5000) draftContent = it },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                maxLines = 5,
                                label = { Text("Share an update with followers…") }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Button(
                                    enabled = !working && draftContent.isNotBlank(),
                                    onClick = {
                                        val validation = validateNexoPagePostContent(draftContent)
                                        if (validation != null) {
                                            errorMessage = validation
                                            return@Button
                                        }
                                        scope.launch {
                                            working = true
                                            errorMessage = null
                                            onClearExternalError()
                                            try {
                                                PagesRepository.createPagePost(page.pageId, draftContent)
                                                    .onSuccess {
                                                        draftContent = ""
                                                        onPostCountChanged(1L)
                                                        loadPosts()
                                                    }
                                                    .onFailure { err ->
                                                        errorMessage = err.message ?: "Page post could not be published."
                                                    }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } finally {
                                                working = false
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Publish")
                                }
                            }
                        }
                    }
                }
            }

            (externalError ?: errorMessage)?.let { err ->
                item(key = "page-detail-error") {
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!loading && posts.isEmpty() && errorMessage == null) {
                item(key = "page-posts-empty") {
                    NexoEmptyState(
                        title = "No posts on this Page yet",
                        message = if (page.isOwner) {
                            "Publish your first announcement or story above."
                        } else {
                            "Follow this Page to see updates as soon as they're published."
                        },
                        icon = Icons.Default.Flag
                    )
                }
            } else {
                items(posts, key = { it.postId }) { post ->
                    val likeInFlight = post.postId in inFlightLikePostIds
                    val formattedTime = remember(post.createdAt) {
                        formatNexoLocalTimestamp(post.createdAt)
                    }

                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                NexoAvatar(
                                    imageUrl = null,
                                    displayName = post.pageName.ifBlank { page.name },
                                    size = 36.dp,
                                    fallbackIcon = Icons.Default.Flag
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = post.pageName.ifBlank { page.name },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    formattedTime?.let { stamp ->
                                        Text(
                                            text = stamp,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (post.isOwner) {
                                    IconButton(
                                        enabled = !working,
                                        onClick = {
                                            deleteError = null
                                            deleteTarget = post
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete page post",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            Text(text = post.content, style = MaterialTheme.typography.bodyMedium)

                            NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(
                                    enabled = !likeInFlight,
                                    onClick = {
                                        if (post.postId in inFlightLikePostIds) return@TextButton
                                        inFlightLikePostIds = inFlightLikePostIds + post.postId
                                        scope.launch {
                                            try {
                                                PagesRepository.togglePostLike(post.postId)
                                                    .onSuccess { res ->
                                                        posts = applyNexoPagePostLikeUpdate(posts, post.postId, res)
                                                    }
                                                    .onFailure { err ->
                                                        errorMessage = err.message ?: "Could not update like."
                                                    }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } finally {
                                                inFlightLikePostIds = inFlightLikePostIds - post.postId
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (post.viewerLiked) Icons.Default.ThumbUp else Icons.Default.ThumbUpOffAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (post.viewerLiked) "Liked" else "Like")
                                }

                                Text(
                                    text = if (post.likeCount == 1L) "1 like" else "${post.likeCount} likes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = {
                if (!working) {
                    deleteTarget = null
                    deleteError = null
                }
            },
            title = "Delete Page post?",
            message = "This removes the post from ${page.name}.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            destructive = true,
            loading = working,
            errorMessage = deleteError,
            onConfirm = {
                scope.launch {
                    working = true
                    deleteError = null
                    try {
                        PagesRepository.deletePagePost(target.postId)
                            .onSuccess {
                                deleteTarget = null
                                deleteError = null
                                posts = posts.filterNot { it.postId == target.postId }
                                onPostCountChanged(-1L)
                            }
                            .onFailure { err ->
                                deleteError = err.message ?: "Page post could not be deleted."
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
}

@Composable
private fun NexoCreatePageDialog(
    working: Boolean,
    submitError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        handle: String,
        category: String,
        bio: String,
        website: String,
        location: String
    ) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var handle by rememberSaveable { mutableStateOf("") }
    var handleEditedManually by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf(NexoPageCategories.first()) }
    var bio by rememberSaveable { mutableStateOf("") }
    var website by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: submitError

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Page") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                displayedError?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                NexoOutlinedTextField(
                    value = name,
                    onValueChange = { next ->
                        if (next.length <= 80) {
                            localError = null
                            onClearError()
                            name = next
                            if (!handleEditedManually) {
                                handle = suggestNexoPageHandleFromName(next)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Page name") }
                )
                NexoOutlinedTextField(
                    value = handle,
                    onValueChange = { next ->
                        localError = null
                        onClearError()
                        handleEditedManually = true
                        handle = sanitizeNexoPageHandleInput(next)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Handle (@name)") }
                )
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(NexoPageCategories) { option ->
                        FilterChip(
                            selected = category == option,
                            onClick = { category = option },
                            label = { Text(option) }
                        )
                    }
                }
                NexoOutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 1000) bio = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("Bio (optional)") }
                )
                NexoOutlinedTextField(
                    value = website,
                    onValueChange = {
                        if (it.length <= 240) {
                            localError = null
                            onClearError()
                            website = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Website https://… (optional)") }
                )
                NexoOutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 120) location = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Location (optional)") }
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !working,
                onClick = {
                    val cleanHandle = normalizeNexoPageHandle(handle)
                    val validation = validateNexoPageDraft(
                        name = name,
                        handle = cleanHandle,
                        category = category,
                        bio = bio,
                        websiteUrl = website,
                        locationText = location
                    )
                    if (validation != null) {
                        localError = validation
                        return@Button
                    }
                    localError = null
                    onCreate(name, cleanHandle, category, bio, website, location)
                }
            ) {
                Text(if (working) "Creating…" else "Create Page")
            }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
