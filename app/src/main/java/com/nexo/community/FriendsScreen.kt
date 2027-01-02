package com.nexo.community

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val FRIENDS_PAGE_SIZE = 30

@Composable
fun FriendsScreen(
    onOpenMemberProfile: (String) -> Unit = {},
    onOpenConversation: (String, NexoFriendListMember) -> Unit = { _, _ -> },
    loadFriendsPage: suspend (Int, Int) -> NexoFriendsResult = { limit, offset ->
        FriendsRepository.loadMyFriends(limit = limit, offset = offset)
    }
) {
    val hasSession = remember { MessagingRepository.currentUserId() != null }
    var friends by remember { mutableStateOf<List<NexoFriendListMember>>(emptyList()) }
    var incomingRequests by remember { mutableStateOf<List<NexoIncomingFriendRequest>>(emptyList()) }
    var suggestions by remember { mutableStateOf<List<NexoDiscoverMember>>(emptyList()) }
    var dismissedSuggestionIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sentSuggestionIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var activeView by rememberSaveable { mutableStateOf(NexoFriendsSubView.HUB) }
    var sortOrder by rememberSaveable { mutableStateOf(NexoFriendsSortOrder.DEFAULT) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showAllRequests by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(true) }

    var busyUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var busyRequestIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var messagingUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var friendToUnfriend by remember { mutableStateOf<NexoFriendListMember?>(null) }
    val onlineMap = remember { mutableStateMapOf<String, Boolean>() }

    val scope = rememberCoroutineScope()

    BackHandler(enabled = activeView != NexoFriendsSubView.HUB) {
        activeView = NexoFriendsSubView.HUB
    }

    fun loadHubExtras() {
        if (!hasSession) return
        scope.launch {
            runCatching { ProfileRepository.loadIncomingFriendRequests() }
                .onSuccess { incomingRequests = it }
        }
        scope.launch {
            val result = runCatching { DiscoverRepository.searchMembers("", limit = 30, offset = 0) }.getOrNull()
            if (result != null && result.success) {
                suggestions = result.members.filterNot { it.isFriend || it.incomingRequestPending }
            }
        }
    }

    fun loadFriends(refresh: Boolean) {
        if (isLoadingMore || (isLoading && !refresh)) return

        if (refresh) {
            isLoading = true
            errorMessage = null
            successMessage = null
            hasMore = true
        } else {
            isLoadingMore = true
        }

        scope.launch {
            try {
                val offset = if (refresh) 0 else friends.size
                val result = loadFriendsPage(FRIENDS_PAGE_SIZE, offset)

                if (result.success) {
                    friends = if (refresh) {
                        result.friends
                    } else {
                        val existing = friends.map { it.userId }.toSet()
                        friends + result.friends.filterNot { it.userId in existing }
                    }
                    hasMore = result.friends.size == FRIENDS_PAGE_SIZE
                    errorMessage = null
                } else {
                    errorMessage = result.error ?: "Unable to load friends."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to load friends."
            } finally {
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    fun updateFriendFollowing(userId: String, following: Boolean) {
        friends = friends.map { friend ->
            if (friend.userId == userId) friend.copy(isFollowing = following) else friend
        }
    }

    fun startRelationshipAction(userId: String) {
        busyUserIds = busyUserIds + userId
        errorMessage = null
        successMessage = null
    }

    fun finishRelationshipAction(userId: String) {
        busyUserIds = busyUserIds - userId
    }

    fun followMember(friend: NexoFriendListMember) {
        if (friend.userId in busyUserIds) return
        startRelationshipAction(friend.userId)
        scope.launch {
            try {
                val result = ProfileRepository.followUser(friend.userId)
                if (result.success) {
                    updateFriendFollowing(friend.userId, true)
                    successMessage = "You are now following this friend."
                } else {
                    errorMessage = result.status
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to follow this member."
            } finally {
                finishRelationshipAction(friend.userId)
            }
        }
    }

    fun unfollowMember(friend: NexoFriendListMember) {
        if (friend.userId in busyUserIds) return
        startRelationshipAction(friend.userId)
        scope.launch {
            try {
                val result = ProfileRepository.unfollowUser(friend.userId)
                if (result.success) {
                    updateFriendFollowing(friend.userId, false)
                    successMessage = "You have unfollowed this friend."
                } else {
                    errorMessage = result.status
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to unfollow this member."
            } finally {
                finishRelationshipAction(friend.userId)
            }
        }
    }

    fun openMessageConversation(friend: NexoFriendListMember) {
        if (friend.userId in messagingUserIds || friend.userId in busyUserIds) return
        messagingUserIds = messagingUserIds + friend.userId
        errorMessage = null
        successMessage = null
        scope.launch {
            try {
                val result = MessagingRepository.startDirectConversation(recipientId = friend.userId)
                val conversationId = result.data
                if (result.success && !conversationId.isNullOrBlank()) {
                    onOpenConversation(conversationId, friend)
                } else {
                    errorMessage = result.error ?: "Unable to open this conversation."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to open this conversation."
            } finally {
                messagingUserIds = messagingUserIds - friend.userId
            }
        }
    }

    fun confirmUnfriend(friend: NexoFriendListMember) {
        if (friend.userId in busyUserIds) return
        startRelationshipAction(friend.userId)
        scope.launch {
            try {
                val result = ProfileRepository.unfriendUser(friend.userId)
                if (result.success) {
                    friends = friends.filterNot { it.userId == friend.userId }
                    friendToUnfriend = null
                    successMessage = "Friend removed successfully."
                } else {
                    errorMessage = result.status
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to unfriend this member."
            } finally {
                finishRelationshipAction(friend.userId)
            }
        }
    }

    fun respondToRequest(request: NexoIncomingFriendRequest, accept: Boolean) {
        if (request.requestId in busyRequestIds) return
        busyRequestIds = busyRequestIds + request.requestId
        errorMessage = null
        successMessage = null
        scope.launch {
            try {
                val res = if (accept) {
                    ProfileRepository.acceptFriendRequest(request.requestId)
                } else {
                    ProfileRepository.rejectFriendRequest(request.requestId)
                }
                if (res.success) {
                    incomingRequests = incomingRequests.filterNot { it.requestId == request.requestId }
                    if (accept) {
                        successMessage = "Friend request accepted."
                        loadFriends(refresh = true)
                    } else {
                        successMessage = "Friend request removed."
                    }
                } else {
                    errorMessage = res.status
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Unable to respond to friend request."
            } finally {
                busyRequestIds = busyRequestIds - request.requestId
            }
        }
    }

    fun sendFriendSuggestionRequest(member: NexoDiscoverMember) {
        if (member.userId in busyUserIds) return
        startRelationshipAction(member.userId)
        scope.launch {
            try {
                val res = ProfileRepository.sendFriendRequest(member.userId)
                if (res.success) {
                    sentSuggestionIds = sentSuggestionIds + member.userId
                    successMessage = "Friend request sent."
                } else {
                    errorMessage = res.status
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = e.message ?: "Could not send friend request."
            } finally {
                finishRelationshipAction(member.userId)
            }
        }
    }

    LaunchedEffect(Unit) {
        loadFriends(refresh = true)
        loadHubExtras()
    }

    // Observe real online status for up to 24 loaded friends (only when signed in)
    LaunchedEffect(friends.map { it.userId }, hasSession) {
        if (!hasSession) return@LaunchedEffect
        friends.take(24).forEach { friend ->
            launch {
                try {
                    PresenceRepository.observeOnlineStatus(friend.userId).collect { isOnline ->
                        onlineMap[friend.userId] = isOnline
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    onlineMap[friend.userId] = false
                }
            }
        }
    }

    val onlineUserIds = onlineMap.filterValues { it }.keys
    val friendIdSet = remember(friends) { friends.map { it.userId }.toSet() }
    val filteredFriends = remember(friends, searchQuery) { filterNexoFriends(friends, searchQuery) }
    val sortedFriends = remember(filteredFriends, sortOrder, onlineUserIds) {
        sortNexoFriends(filteredFriends, sortOrder, onlineUserIds)
    }
    val onlineFriends = remember(sortedFriends, onlineUserIds) {
        sortedFriends.filter { it.userId in onlineUserIds }
    }
    val visibleSuggestions = remember(suggestions, friendIdSet, dismissedSuggestionIds, searchQuery) {
        val base = suggestions.filterNot { it.userId in friendIdSet || it.userId in dismissedSuggestionIds }
        val q = searchQuery.trim()
        if (q.isBlank()) base
        else base.filter {
            fullDisplayName(it.firstName, it.lastName, it.username).contains(q, ignoreCase = true) ||
                it.username.orEmpty().contains(q, ignoreCase = true) ||
                it.city.orEmpty().contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nexoResponsiveWidth(maxWidth = 1080.dp)
    ) {
        // Top header bar (Hub: "Friends", Sub-views: "< Your friends" / "< Suggestions" / "< Online friends")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeView != NexoFriendsSubView.HUB) {
                IconButton(onClick = { activeView = NexoFriendsSubView.HUB }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Friends"
                    )
                }
            } else {
                Spacer(Modifier.padding(start = 6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText(
                    text = when (activeView) {
                        NexoFriendsSubView.HUB -> "Friends"
                        NexoFriendsSubView.YOUR_FRIENDS -> "Your friends"
                        NexoFriendsSubView.SUGGESTIONS -> "Suggestions"
                        NexoFriendsSubView.ONLINE -> "Online friends"
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                if (searchQuery.isNotBlank()) {
                    Text(
                        text = "${filteredFriends.size} matches in ${friends.size} loaded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            NexoIconActionButton(
                image = Icons.Default.Refresh,
                contentDescription = "Refresh friends",
                onClick = {
                    loadFriends(refresh = true)
                    loadHubExtras()
                },
                enabled = !isLoading && !isLoadingMore
            )
        }

        if (activeView == NexoFriendsSubView.HUB) {
            NexoFriendsPillNavBar(
                activeView = activeView,
                onlineCount = onlineUserIds.size,
                onSelectView = { activeView = it }
            )
        }

        NexoFriendsSearchPill(
            query = searchQuery,
            onQueryChange = { searchQuery = it }
        )

        if (errorMessage != null) {
            NexoSurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                elevation = NexoElevation.flat
            ) {
                Column(Modifier.padding(NexoSpacing.sm)) {
                    NexoInlineError(
                        errorMessage.orEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    NexoTextActionButton(
                        text = "Dismiss",
                        onClick = { errorMessage = null }
                    )
                }
            }
        }

        if (successMessage != null) {
            NexoSurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                elevation = NexoElevation.flat
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = NexoSpacing.sm, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        successMessage ?: "",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                    NexoTextActionButton(text = "OK", onClick = { successMessage = null })
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
        ) {
            // 1. Friend Requests section (Hub only when not searching)
            if (activeView == NexoFriendsSubView.HUB && searchQuery.isBlank() && incomingRequests.isNotEmpty()) {
                item(key = "requests_header") {
                    NexoFriendsSectionHeader(
                        title = "Friend requests",
                        redBadgeCount = incomingRequests.size,
                        actionLabel = if (incomingRequests.size > 4 && !showAllRequests) "See all" else null,
                        onActionClick = { showAllRequests = true }
                    )
                }
                val displayedRequests = if (showAllRequests) incomingRequests else incomingRequests.take(4)
                items(displayedRequests, key = { "req_${it.requestId}" }) { request ->
                    NexoFriendRequestRowCard(
                        request = request,
                        isBusy = request.requestId in busyRequestIds,
                        onOpenProfile = { onOpenMemberProfile(request.senderUserId) },
                        onConfirm = { respondToRequest(request, accept = true) },
                        onDelete = { respondToRequest(request, accept = false) }
                    )
                }
                item(key = "requests_divider") {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }
            }

            // 2. Suggestions view (Screenshot 8) OR Hub "People you may know" preview (Screenshot 6)
            if (activeView == NexoFriendsSubView.SUGGESTIONS ||
                (activeView == NexoFriendsSubView.HUB && searchQuery.isBlank() && visibleSuggestions.isNotEmpty())
            ) {
                item(key = "suggestions_header") {
                    NexoFriendsSectionHeader(
                        title = "People you may know",
                        actionLabel = if (activeView == NexoFriendsSubView.HUB && visibleSuggestions.size > 4) "See all" else null,
                        onActionClick = { activeView = NexoFriendsSubView.SUGGESTIONS }
                    )
                }
                val displayedSuggestions = if (activeView == NexoFriendsSubView.SUGGESTIONS) {
                    visibleSuggestions
                } else {
                    visibleSuggestions.take(4)
                }
                if (displayedSuggestions.isEmpty()) {
                    item(key = "suggestions_empty") {
                        NexoEmptyState(
                            title = "No suggestions right now",
                            message = "New people you may know on NEXO will appear here.",
                            icon = Icons.Default.People,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            expandToFill = false
                        )
                    }
                } else {
                    items(displayedSuggestions, key = { "sug_${it.userId}" }) { member ->
                        NexoFriendSuggestionRowCard(
                            member = member,
                            isRequestSent = member.outgoingRequestPending || member.userId in sentSuggestionIds,
                            isBusy = member.userId in busyUserIds,
                            onOpenProfile = { onOpenMemberProfile(member.userId) },
                            onAddFriend = { sendFriendSuggestionRequest(member) },
                            onRemove = { dismissedSuggestionIds = dismissedSuggestionIds + member.userId }
                        )
                    }
                }
                if (activeView == NexoFriendsSubView.HUB) {
                    item(key = "suggestions_divider") {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            // 3. Friends List section (Hub, Your Friends, Online, or active search)
            if (activeView != NexoFriendsSubView.SUGGESTIONS) {
                val targetFriends = if (activeView == NexoFriendsSubView.ONLINE) onlineFriends else sortedFriends

                item(key = "friends_count_sort_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (activeView) {
                                    NexoFriendsSubView.ONLINE -> "${onlineFriends.size} online"
                                    else -> "${friends.size} friends"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (activeView != NexoFriendsSubView.ONLINE && onlineUserIds.isNotEmpty()) {
                                Text(
                                    text = "${onlineUserIds.size} online",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Box {
                            Text(
                                text = if (sortOrder == NexoFriendsSortOrder.DEFAULT) "Sort" else "Sort · ${sortOrder.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1877F2),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { sortMenuExpanded = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                NexoFriendsSortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                order.label,
                                                fontWeight = if (order == sortOrder) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            sortOrder = order
                                            sortMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                when {
                    isLoading && friends.isEmpty() -> {
                        item(key = "friends_loading") {
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                                repeat(5) { index ->
                                    NexoListRowSkeleton(description = "Loading friend row ${index + 1}")
                                }
                            }
                        }
                    }
                    friends.isEmpty() && errorMessage == null -> {
                        item(key = "friends_empty") {
                            NexoEmptyState(
                                title = "No friends yet",
                                message = "Accepted friend connections will appear here.",
                                icon = Icons.Default.People,
                                modifier = Modifier.fillMaxWidth().padding(28.dp),
                                iconSize = 56.dp,
                                expandToFill = false
                            )
                        }
                    }
                    targetFriends.isEmpty() && searchQuery.isNotBlank() -> {
                        item(key = "friends-search-empty") {
                            NexoEmptyState(
                                title = "No loaded friends match",
                                message = if (hasMore) {
                                    "Load more friends to search the next page, or try another name."
                                } else {
                                    "Try another name, username, city or hometown."
                                },
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                expandToFill = false
                            )
                        }
                    }
                    targetFriends.isEmpty() && activeView == NexoFriendsSubView.ONLINE -> {
                        item(key = "friends_none_online") {
                            NexoEmptyState(
                                title = "No friends online right now",
                                message = "Friends who are active on NEXO will show up here with a green dot.",
                                icon = Icons.Default.People,
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                expandToFill = false
                            )
                        }
                    }
                    else -> {
                        items(items = targetFriends, key = { it.userId }) { friend ->
                            NexoYourFriendRow(
                                friend = friend,
                                isOnline = onlineMap[friend.userId] == true,
                                isBusy = friend.userId in busyUserIds,
                                isMessaging = friend.userId in messagingUserIds,
                                onOpenProfile = { onOpenMemberProfile(friend.userId) },
                                onMessage = { openMessageConversation(friend) },
                                onFollow = { followMember(friend) },
                                onUnfollow = { unfollowMember(friend) },
                                onUnfriend = { friendToUnfriend = friend }
                            )
                        }
                    }
                }

                if (hasMore && activeView != NexoFriendsSubView.ONLINE) {
                    item(key = "friends_load_more") {
                        NexoPrimaryButton(
                            text = "Load more friends",
                            onClick = { loadFriends(refresh = false) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            loading = isLoadingMore
                        )
                    }
                } else if (friends.isNotEmpty() && searchQuery.isBlank() && activeView != NexoFriendsSubView.ONLINE) {
                    item(key = "friends_end") {
                        Text(
                            text = "You've reached the end of your friends list.",
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    friendToUnfriend?.let { friend ->
        val name = fullDisplayName(friend.firstName, friend.lastName, friend.username)
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (friend.userId !in busyUserIds) friendToUnfriend = null },
            title = "Unfriend member?",
            message = "Are you sure you want to remove $name from your friends? Your following relationship will remain unchanged.",
            confirmLabel = "Unfriend",
            dismissLabel = "Cancel",
            destructive = true,
            loading = friend.userId in busyUserIds,
            onConfirm = { confirmUnfriend(friend) }
        )
    }
}
