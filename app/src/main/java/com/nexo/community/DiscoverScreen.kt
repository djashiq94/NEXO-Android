
package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(
    onOpenMemberProfile: (String) -> Unit = {},
    focusSearchInitially: Boolean = false,
    onSearchFocusHandled: () -> Unit = {},
    loadIncomingRequestsPage: suspend () -> List<NexoIncomingFriendRequest> = {
        ProfileRepository.loadIncomingFriendRequests()
    },
    searchMembersPage: suspend (String, Int, Int) -> NexoDiscoverResult = { search, limit, pageOffset ->
        DiscoverRepository.searchMembers(search, limit, pageOffset)
    },
    searchChannelsPage: suspend (String, Int, Int) -> List<NexoBroadcastChannel> = { search, limit, pageOffset ->
        ChannelRepository.discover(search, limit, pageOffset)
    },
    joinChannelAction: suspend (String) -> Boolean = { conversationId ->
        ChannelRepository.join(conversationId)
    },
    onOpenChannel: (String, String) -> Unit = { _, _ -> }
) {

    val scope = rememberCoroutineScope()
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var searchText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(focusSearchInitially) {
        if (focusSearchInitially) {
            searchFocusRequester.requestFocus()
            onSearchFocusHandled()
        }
    }
    var isLoading by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var isLoadingRequests by remember { mutableStateOf(false) }
    var incomingRequestsError by remember { mutableStateOf<String?>(null) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }
    var activeSearchQuery by remember { mutableStateOf("") }
    var offset by remember { mutableStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var searchCategory by rememberSaveable { mutableStateOf("people") }
    var isLoadingChannels by remember { mutableStateOf(false) }
    var isLoadingMoreChannels by remember { mutableStateOf(false) }
    var hasSearchedChannels by remember { mutableStateOf(false) }
    var activeChannelSearchQuery by remember { mutableStateOf("") }
    var channelOffset by remember { mutableStateOf(0) }
    var hasMoreChannels by remember { mutableStateOf(false) }
    var channelSearchError by remember { mutableStateOf<String?>(null) }
    var channels by remember { mutableStateOf<List<NexoBroadcastChannel>>(emptyList()) }

    var memberToUnfriend by remember {
        mutableStateOf<NexoDiscoverMember?>(null)
    }

    val members = remember {
        mutableStateListOf<NexoDiscoverMember>()
    }
    var memberPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val incomingRequests = remember {
        mutableStateListOf<NexoIncomingFriendRequest>()
    }
    var requestPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val busyUsers = remember {
        mutableStateListOf<String>()
    }

    val busyRequests = remember {
        mutableStateListOf<String>()
    }

    val busyChannels = remember {
        mutableStateListOf<String>()
    }

    suspend fun loadIncomingRequests() {
        if (isLoadingRequests) return
        isLoadingRequests = true
        incomingRequestsError = null

        try {
            val requests = loadIncomingRequestsPage()
            incomingRequests.clear()
            incomingRequests.addAll(requests)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            incomingRequestsError = e.message
                ?: "Unable to load incoming friend requests."
        } finally {
            isLoadingRequests = false
        }
    }

    fun searchMembers(loadMore: Boolean = false) {
        if (isLoading || isLoadingMore) return
        val requestedQuery = if (loadMore) activeSearchQuery else searchText.trim()
        if (requestedQuery.isBlank()) return

        scope.launch {
            if (loadMore) {
                isLoadingMore = true
            } else {
                isLoading = true
                activeSearchQuery = requestedQuery
                offset = 0
                hasMore = false
                members.clear()
                searchError = null
                errorMessage = null
            }
            searchError = null

            hasSearched = true

            try {
                // Pagination always stays bound to the query that produced the
                // current result set. Editing the field requires a fresh search.
                val result = searchMembersPage(
                    activeSearchQuery,
                    20,
                    if (loadMore) offset else 0
                )

                if (result.success) {
                    members.addAll(appendUniqueNexoDiscoverMembers(members, result.members))
                    // Advance by the server page size, not the displayed unique-row
                    // count, so overlapping pages cannot stall pagination.
                    offset += result.members.size
                    hasMore = result.members.size == 20
                    searchError = null
                } else {
                    searchError = result.error?.takeIf { it.isNotBlank() }
                        ?: "Unable to search members."
                    if (!loadMore) {
                        members.clear()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                searchError = e.message
                    ?: "Unable to search members."
            } finally {
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    fun searchChannels(loadMore: Boolean = false) {
        if (isLoadingChannels || isLoadingMoreChannels) return
        val requestedQuery = if (loadMore) activeChannelSearchQuery else searchText.trim()
        if (requestedQuery.isBlank()) return

        scope.launch {
            if (loadMore) {
                isLoadingMoreChannels = true
            } else {
                isLoadingChannels = true
                activeChannelSearchQuery = requestedQuery
                channelOffset = 0
                hasMoreChannels = false
                channels = emptyList()
                channelSearchError = null
                errorMessage = null
            }
            channelSearchError = null
            hasSearchedChannels = true

            try {
                // Keep later pages and retries tied to the exact query that
                // produced this channel result set.
                val page = searchChannelsPage(
                    activeChannelSearchQuery,
                    20,
                    if (loadMore) channelOffset else 0
                )
                channels = appendUniqueNexoBroadcastChannels(channels, page)
                channelOffset += page.size
                hasMoreChannels = page.size == 20 && channelOffset < 5000
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                channelSearchError = e.message
                    ?: "Unable to search public channels."
            } finally {
                isLoadingChannels = false
                isLoadingMoreChannels = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadIncomingRequests()
    }

    // The discovery RPC only exposes profile-photo paths allowed by the
    // member's privacy settings. Use signed URLs and keep initials as fallback.
    LaunchedEffect(members.map { it.userId to it.profilePhotoUrl }) {
        memberPhotoUrls = emptyMap()
        members.forEach { member ->
            val path = member.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            launch {
                try {
                    val signedUrl = ProfileRepository.getOtherMemberPhotoSignedUrl(member.userId, path)
                    memberPhotoUrls = memberPhotoUrls + (member.userId to signedUrl)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The card continues to show initials when no photo is available.
                }
            }
        }
    }

    LaunchedEffect(incomingRequests.map { it.senderUserId to it.profilePhotoUrl }) {
        requestPhotoUrls = emptyMap()
        incomingRequests.forEach { request ->
            val path = request.profilePhotoUrl?.takeIf { it.isNotBlank() } ?: return@forEach
            launch {
                try {
                    val signedUrl = ProfileRepository.getOtherMemberPhotoSignedUrl(request.senderUserId, path)
                    requestPhotoUrls = requestPhotoUrls + (request.senderUserId to signedUrl)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Retain initials when the member's photo is unavailable.
                }
            }
        }
    }

    // =====================================================
    // UNFRIEND CONFIRMATION DIALOG
    // =====================================================

    memberToUnfriend?.let { member ->

        val displayName = listOfNotNull(
            member.firstName?.takeIf { it.isNotBlank() },
            member.lastName?.takeIf { it.isNotBlank() }
        ).joinToString(" ").ifBlank {
            member.username?.let { "@$it" } ?: "this member"
        }

        NexoConfirmationDialog(
            visible = true,
            onDismiss = {
                if (member.userId !in busyUsers) memberToUnfriend = null
            },
            title = "Unfriend member?",
            message = "Are you sure you want to remove $displayName from your friends? This will not change your following status.",
            confirmLabel = "Unfriend",
            dismissLabel = "Cancel",
            destructive = true,
            loading = member.userId in busyUsers,
            onConfirm = {
                scope.launch {
                    if (member.userId in busyUsers) return@launch
                    busyUsers.add(member.userId)
                    try {
                        val result = ProfileRepository.unfriendUser(member.userId)
                        if (result.success) {
                            val index = members.indexOfFirst { it.userId == member.userId }
                            if (index >= 0) {
                                members[index] = members[index].copy(isFriend = false)
                            }
                            memberToUnfriend = null
                            errorMessage = null
                        } else {
                            errorMessage = result.status
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Unable to unfriend this member."
                    } finally {
                        busyUsers.remove(member.userId)
                    }
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(NexoSpacing.md)
            .nexoResponsiveWidth(maxWidth = 1120.dp)
    ) {

        NexoHeadingText(
            text = "Discover NEXO",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (searchCategory == "people") "Find people and connect with your community." else "Explore public broadcast channels and follow their updates.",
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(modifier = Modifier.height(NexoSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
        ) {
            FilterChip(
                selected = searchCategory == "people",
                onClick = { searchCategory = "people" },
                label = { Text("People") }
            )
            FilterChip(
                selected = searchCategory == "channels",
                onClick = { searchCategory = "channels" },
                label = { Text("Public Channels") }
            )
        }

        if (searchCategory == "people") {
            ContactQrActions(
                onOpenMemberProfile = onOpenMemberProfile
            )

            Spacer(modifier = Modifier.height(NexoSpacing.md))

            // =================================================
            // INCOMING FRIEND REQUESTS
        // =================================================

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            NexoHeadingText(
                text = "Incoming Friend Requests",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            NexoOutlinedActionButton(
                text = "Refresh",
                onClick = { scope.launch { loadIncomingRequests() } },
                enabled = !isLoadingRequests
            )
        }

        Spacer(modifier = Modifier.height(NexoSpacing.xs))

        if (isLoadingRequests && incomingRequests.isEmpty()) {
            NexoLoadingState(
                message = "Loading friend requests",
                modifier = Modifier.height(100.dp)
            )
        } else if (incomingRequestsError != null && incomingRequests.isEmpty()) {
            NexoErrorState(
                message = incomingRequestsError ?: "Unable to load incoming friend requests.",
                onRetry = { scope.launch { loadIncomingRequests() } },
                modifier = Modifier.heightIn(min = 100.dp)
            )
        } else if (incomingRequests.isEmpty()) {
            NexoEmptyState(
                title = "No pending friend requests",
                message = "New friend requests will appear here.",
                modifier = Modifier.height(100.dp)
            )
        } else {
            if (incomingRequestsError != null) {
                NexoErrorState(
                    message = incomingRequestsError ?: "Unable to refresh friend requests.",
                    onRetry = { scope.launch { loadIncomingRequests() } }
                )
            }
            Text(
                text = "${incomingRequests.size} pending request(s)",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(NexoSpacing.xs))

            LazyColumn(
                modifier = Modifier.height(
                    minOf(incomingRequests.size * 150, 450).dp
                ),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
            ) {
                items(
                    items = incomingRequests,
                    key = { it.requestId }
                ) { request ->

                    IncomingRequestCard(
                        request = request,
                        photoUrl = requestPhotoUrls[request.senderUserId],
                        isBusy = request.requestId in busyRequests,
                        onOpenProfile = {
                            onOpenMemberProfile(request.senderUserId)
                        },

                        onAccept = {
                            scope.launch {
                                if (request.requestId in busyRequests) {
                                    return@launch
                                }

                                busyRequests.add(request.requestId)

                                try {
                                    val result =
                                        ProfileRepository.acceptFriendRequest(
                                            request.requestId
                                        )

                                    if (result.success) {
                                        incomingRequests.removeAll {
                                            it.requestId == request.requestId
                                        }

                                        val memberIndex =
                                            members.indexOfFirst {
                                                it.userId == request.senderUserId
                                            }

                                        if (memberIndex >= 0) {
                                            members[memberIndex] =
                                                members[memberIndex].copy(
                                                    isFriend = true,
                                                    incomingRequestPending = false,
                                                    outgoingRequestPending = false
                                                )
                                        }
                                    } else {
                                        errorMessage = result.status
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (e: Exception) {
                                    errorMessage = e.message
                                        ?: "Unable to accept friend request."
                                } finally {
                                    busyRequests.remove(request.requestId)
                                }
                            }
                        },

                        onReject = {
                            scope.launch {
                                if (request.requestId in busyRequests) {
                                    return@launch
                                }

                                busyRequests.add(request.requestId)

                                try {
                                    val result =
                                        ProfileRepository.rejectFriendRequest(
                                            request.requestId
                                        )

                                    if (result.success) {
                                        incomingRequests.removeAll {
                                            it.requestId == request.requestId
                                        }

                                        val memberIndex =
                                            members.indexOfFirst {
                                                it.userId == request.senderUserId
                                            }

                                        if (memberIndex >= 0) {
                                            members[memberIndex] =
                                                members[memberIndex].copy(
                                                    incomingRequestPending = false
                                                )
                                        }
                                    } else {
                                        errorMessage = result.status
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (e: Exception) {
                                    errorMessage = e.message
                                        ?: "Unable to reject friend request."
                                } finally {
                                    busyRequests.remove(request.requestId)
                                }
                            }
                        }
                    )
                }
            }
        }

            Spacer(modifier = Modifier.height(NexoSpacing.lg))
        }

        // =================================================
        // DISCOVER SEARCH
        // =================================================

        NexoHeadingText(
            text = if (searchCategory == "people") "Find People" else "Discover Public Channels",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        NexoOutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(searchFocusRequester)
                .testTag("discover-member-search"),
            label = {
                Text(
                    if (searchCategory == "people") {
                        "Search by name or username"
                    } else {
                        "Search public channel names or descriptions"
                    }
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (searchText.isNotBlank()) {
                        if (searchCategory == "people" && !isLoading && !isLoadingMore) {
                            searchMembers(loadMore = false)
                        } else if (searchCategory == "channels" &&
                            !isLoadingChannels && !isLoadingMoreChannels
                        ) {
                            searchChannels(loadMore = false)
                        }
                    }
                    keyboardController?.hide()
                }
            ),
            shape = RoundedCornerShape(NexoRadii.medium)
        )

        if (searchText.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                NexoTextButton(
                    onClick = {
                        searchText = ""
                        hasSearched = false
                        hasSearchedChannels = false
                        searchError = null
                        channelSearchError = null
                        errorMessage = null
                    }
                ) {
                    Text("Clear search")
                }
            }
        }

        NexoPrimaryButton(
            text = if (searchCategory == "people") "Search People" else "Search Channels",
            onClick = {
                if (searchCategory == "people") searchMembers(false)
                else searchChannels(false)
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = searchText.isNotBlank() &&
                if (searchCategory == "people") !isLoading && !isLoadingMore
                else !isLoadingChannels && !isLoadingMoreChannels
        )

        Spacer(modifier = Modifier.height(NexoSpacing.sm))

        errorMessage?.let {
            NexoInlineError(it, modifier = Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(NexoSpacing.xs))
        }

        if (searchCategory == "people") {
            searchError?.let { message ->
                NexoErrorState(
                    message = message,
                    onRetry = { searchMembers(loadMore = members.isNotEmpty()) }
                )
            }

            if (isLoading) {
                NexoLoadingState(
                    message = "Searching people",
                    modifier = Modifier.height(100.dp)
                )
            }

            if (hasSearched && activeSearchQuery.isNotBlank() && searchText.trim() != activeSearchQuery) {
                Text(
                    text = "Results are for \"$activeSearchQuery\". Search again to apply your updated query.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = NexoSpacing.xs)
                )
            }

            if (
                hasSearched &&
                !isLoading &&
                members.isEmpty() &&
                searchError == null &&
                errorMessage == null
            ) {
                NexoEmptyState(
                    title = "No members found",
                    message = "Try another name or username.",
                    modifier = Modifier.height(110.dp)
                )
            }

            if (!hasSearched) {
                NexoEmptyState(
                    title = "Find people",
                    message = "Search names or usernames to discover NEXO members.",
                    modifier = Modifier.height(110.dp)
                )
            }
        } else {
            channelSearchError?.let { message ->
                NexoErrorState(
                    message = message,
                    onRetry = { searchChannels(loadMore = channels.isNotEmpty()) }
                )
            }

            if (isLoadingChannels) {
                NexoLoadingState(
                    message = "Searching public channels",
                    modifier = Modifier.height(100.dp)
                )
            }

            if (
                hasSearchedChannels &&
                activeChannelSearchQuery.isNotBlank() &&
                searchText.trim() != activeChannelSearchQuery
            ) {
                Text(
                    text = "Results are for \"$activeChannelSearchQuery\". Search again to apply your updated query.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = NexoSpacing.xs)
                )
            }

            if (
                hasSearchedChannels &&
                !isLoadingChannels &&
                channels.isEmpty() &&
                channelSearchError == null &&
                errorMessage == null
            ) {
                NexoEmptyState(
                    title = "No public channels found",
                    message = "Try another search or create a channel.",
                    modifier = Modifier.height(110.dp)
                )
            }

            if (!hasSearchedChannels) {
                NexoEmptyState(
                    title = "Discover public channels",
                    message = "Search channel names and descriptions, then follow channels for updates.",
                    modifier = Modifier.height(110.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .testTag(if (searchCategory == "people") "discover-member-results" else "discover-channel-results"),
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
        ) {
            if (searchCategory == "people") {
                items(
                    items = members,
                key = { it.userId }
            ) { member ->

                MemberCard(
                    member = member,
                    photoUrl = memberPhotoUrls[member.userId],
                    isBusy = member.userId in busyUsers,
                    onOpenProfile = {
                        onOpenMemberProfile(member.userId)
                    },

                    onSendRequest = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.sendFriendRequest(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                outgoingRequestPending = true
                                            )
                                    }
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to send request."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    },

                    onUnfriend = {
                        memberToUnfriend = member
                    },

                    onFollow = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.followUser(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                isFollowing = true
                                            )
                                    }
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to follow member."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    },

                    onUnfollow = {
                        scope.launch {
                            if (member.userId in busyUsers) {
                                return@launch
                            }

                            busyUsers.add(member.userId)

                            try {
                                val result =
                                    ProfileRepository.unfollowUser(
                                        member.userId
                                    )

                                if (result.success) {
                                    val index = members.indexOfFirst {
                                        it.userId == member.userId
                                    }

                                    if (index >= 0) {
                                        members[index] =
                                            members[index].copy(
                                                isFollowing = false
                                            )
                                    }
                                } else {
                                    errorMessage = result.status
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                errorMessage = e.message
                                    ?: "Unable to unfollow member."
                            } finally {
                                busyUsers.remove(member.userId)
                            }
                        }
                    }
                )
            }

                if (hasMore && members.isNotEmpty() && searchError == null && searchText.trim() == activeSearchQuery) {
                    item {
                        NexoOutlinedActionButton(
                            text = "Load more",
                            onClick = { searchMembers(true) },
                            modifier = Modifier.fillMaxWidth(),
                            loading = isLoadingMore
                        )
                    }
                }
            } else {
                items(
                    items = channels,
                    key = { it.conversationId }
                ) { channel ->
                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                        ) {
                            Text(
                                channel.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            channel.description?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                buildString {
                                    append(channel.subscriberCount)
                                    append(if (channel.subscriberCount == 1L) " follower" else " followers")
                                    if (channel.isPublisher) append(" · Publisher")
                                    else if (channel.isSubscribed) append(" · Following")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (channel.isSubscribed) {
                                NexoPrimaryButton(
                                    text = "Open channel",
                                    onClick = {
                                        onOpenChannel(channel.conversationId, channel.title)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                NexoPrimaryButton(
                                    text = "Follow channel",
                                    onClick = {
                                        scope.launch {
                                            if (channel.conversationId in busyChannels) return@launch
                                            busyChannels.add(channel.conversationId)
                                            try {
                                                val joined = joinChannelAction(channel.conversationId)
                                                if (joined) {
                                                    channels = channels.map { item ->
                                                        if (item.conversationId == channel.conversationId) {
                                                            item.copy(
                                                                isSubscribed = true,
                                                                subscriberCount = item.subscriberCount + 1
                                                            )
                                                        } else item
                                                    }
                                                    errorMessage = null
                                                } else {
                                                    errorMessage = "The channel could not be followed."
                                                }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (e: Exception) {
                                                errorMessage = e.message
                                                    ?: "The channel could not be followed."
                                            } finally {
                                                busyChannels.remove(channel.conversationId)
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = channel.conversationId !in busyChannels,
                                    loading = channel.conversationId in busyChannels
                                )
                            }
                        }
                    }
                }

                if (
                    hasMoreChannels &&
                    channels.isNotEmpty() &&
                    channelSearchError == null &&
                    searchText.trim() == activeChannelSearchQuery
                ) {
                    item {
                        NexoOutlinedActionButton(
                            text = "Load more channels",
                            onClick = { searchChannels(true) },
                            modifier = Modifier.fillMaxWidth(),
                            loading = isLoadingMoreChannels
                        )
                    }
                }
            }
        }
    }
}

// =====================================================
// INCOMING REQUEST CARD
// =====================================================

@Composable
private fun IncomingRequestCard(
    request: NexoIncomingFriendRequest,
    photoUrl: String?,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {

    val displayName = listOfNotNull(
        request.firstName?.takeIf { it.isNotBlank() },
        request.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        request.username?.let { "@$it" } ?: "NEXO Member"
    }

    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = "Open $displayName profile",
                        role = Role.Button,
                        onClick = onOpenProfile
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                NexoAvatar(
                    imageUrl = photoUrl,
                    displayName = displayName,
                    size = 58.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    request.username?.let {
                        Text(
                            text = "@$it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Member ID: ${request.senderMemberId}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    request.city?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {

                NexoPrimaryButton(
                    text = "Accept",
                    onClick = onAccept,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                )

                NexoOutlinedActionButton(
                    text = "Reject",
                    onClick = onReject,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                )

                if (isBusy) {
                    NexoInlineProgressIndicator(
                        description = "Updating friend request"
                    )
                }
            }
        }
    }
}

// =====================================================
// DISCOVER MEMBER CARD
// =====================================================

@Composable
private fun MemberCard(
    member: NexoDiscoverMember,
    photoUrl: String?,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onSendRequest: () -> Unit,
    onUnfriend: () -> Unit,
    onFollow: () -> Unit,
    onUnfollow: () -> Unit
) {

    val displayName = listOfNotNull(
        member.firstName?.takeIf { it.isNotBlank() },
        member.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank {
        member.username?.let { "@$it" } ?: "NEXO Member"
    }

    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {

        Column(
            modifier = Modifier.padding(NexoSpacing.md)
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        onClickLabel = "Open $displayName profile",
                        role = Role.Button,
                        onClick = onOpenProfile
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                NexoAvatar(
                    imageUrl = photoUrl,
                    displayName = displayName,
                    size = 58.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    member.username?.let {
                        Text(
                            text = "@$it",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Member ID: ${member.memberId}",
                        style = MaterialTheme.typography.bodySmall
                    )

                    member.city?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            member.bio?.takeIf { it.isNotBlank() }?.let {
                Spacer(modifier = Modifier.height(NexoSpacing.xs))
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(NexoSpacing.sm))

            if (member.isFriend) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    Text(
                        text = "Friends",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    NexoOutlinedActionButton(
                        text = "Unfriend",
                        onClick = onUnfriend,
                        enabled = !isBusy
                    )
                }
            } else if (member.incomingRequestPending) {
                Text(
                    text = "They sent you a friend request",
                    style = MaterialTheme.typography.bodySmall
                )
            } else if (member.outgoingRequestPending) {
                Text(
                    text = "Friend request pending",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                NexoPrimaryButton(
                    text = "Add Friend",
                    onClick = onSendRequest,
                    enabled = !isBusy
                )
            }

            Spacer(modifier = Modifier.height(NexoSpacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {

                if (member.isFollowing) {
                    NexoOutlinedActionButton(
                        text = "Following",
                        onClick = onUnfollow,
                        enabled = !isBusy
                    )
                } else {
                    NexoPrimaryButton(
                        text = "Follow",
                        onClick = onFollow,
                        enabled = !isBusy
                    )
                }

                if (isBusy) {
                    NexoInlineProgressIndicator(
                        description = "Updating member relationship"
                    )
                }
            }
        }
    }
}
