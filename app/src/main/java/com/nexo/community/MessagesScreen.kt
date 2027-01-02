package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MessagesScreen(
    openConversationId: String? = null,
    openCallHistoryRequested: Boolean = false,
    onCallHistoryRequestHandled: () -> Unit = {},
    onNotificationConversationHandled: () -> Unit = {},
    onOpenConversation: (NexoConversationSummary) -> Unit,
    onOpenConversationById: (String) -> Unit = {},
    loadCallHistoryPage: suspend (Int, Int) -> NexoCallHistoryPage = { limit, offset ->
        CallRepository.loadCallHistory(limit, offset)
    },
    loadFriendsPage: suspend (Int) -> NexoFriendsResult = { limit ->
        FriendsRepository.loadMyFriends(limit = limit)
    },
    loadUnreadCountsPage: suspend () -> NexoMessagingResult<List<NexoUnreadCountRow>> = {
        MessagingRepository.loadUnreadCounts()
    },
    loadConversationsPage: suspend (
        List<NexoFriendListMember>,
        List<NexoUnreadCountRow>,
        Int,
        Int,
        Boolean
    ) -> NexoMessagingResult<List<NexoConversationSummary>> = { friends, unreadCounts, limit, offset, archived ->
        MessagingRepository.loadMyConversations(
            friends = friends,
            unreadCounts = unreadCounts,
            limit = limit,
            offset = offset,
            includeArchived = archived
        )
    },
    loadRequestsPage: suspend () -> NexoMessagingResult<List<NexoMessageRequestRow>> = {
        MessagingRepository.loadMyMessageRequests()
    },
    submitUserReport: suspend (String, String?, String?, String?) -> NexoMessagingResult<String> = {
            reason, details, messageId, reportedUserId ->
        MessagingRepository.submitMessageReport(
            reason = reason,
            details = details,
            messageId = messageId,
            reportedUserId = reportedUserId
        )
    },
    respondToMessageRequestAction: suspend (String, Boolean) -> NexoMessagingResult<Boolean> = { requestId, accept ->
        MessagingRepository.respondToMessageRequest(requestId, accept)
    },
    blockMemberAction: suspend (String) -> Boolean = { memberId ->
        ProfileRepository.blockUser(memberId)
    }
) {
    val conversations = remember { mutableStateListOf<NexoConversationSummary>() }
    val requests = remember { mutableStateListOf<NexoMessageRequestRow>() }
    val friendMembers = remember { mutableStateListOf<NexoFriendListMember>() }
    val userNotes = remember { mutableStateListOf<NexoUserNoteRow>() }
    var priorityConversationIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var mutedConversationIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var nextOffset by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reportingRequest by remember { mutableStateOf<NexoMessageRequestRow?>(null) }
    var reportReason by remember { mutableStateOf("") }
    var reportDetails by remember { mutableStateOf("") }
    var isSubmittingRequestReport by remember { mutableStateOf(false) }
    var requestReportConfirmation by remember { mutableStateOf<String?>(null) }
    var requestReportError by remember { mutableStateOf<String?>(null) }
    var requestFilter by rememberSaveable { mutableStateOf("all") }
    var blockRequestTarget by remember { mutableStateOf<NexoMessageRequestRow?>(null) }
    var workingRequestId by remember { mutableStateOf<String?>(null) }
    var requestActionMessage by remember { mutableStateOf<String?>(null) }
    var requestActionIsError by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var messageSearchResults by remember { mutableStateOf<List<NexoInboxMessageSearchResult>>(emptyList()) }
    var isSearchingMessages by remember { mutableStateOf(false) }
    var messageSearchError by remember { mutableStateOf<String?>(null) }
    var peopleSearchResults by remember { mutableStateOf<List<NexoDiscoverMember>>(emptyList()) }
    var isSearchingPeople by remember { mutableStateOf(false) }
    var peopleSearchError by remember { mutableStateOf<String?>(null) }
    var inboxFilter by rememberSaveable { mutableStateOf("all") }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var creatingConversationFor by remember { mutableStateOf<String?>(null) }
    var showCallHistory by remember { mutableStateOf(false) }
    var callHistoryLoading by remember { mutableStateOf(false) }
    var callHistoryLoadingMore by remember { mutableStateOf(false) }
    var callHistoryHasMore by remember { mutableStateOf(false) }
    var callHistoryOffset by remember { mutableIntStateOf(0) }
    var callHistoryError by remember { mutableStateOf<String?>(null) }
    var callHistoryErrorIsReset by remember { mutableStateOf(true) }
    var showMissedCallsOnly by rememberSaveable { mutableStateOf(false) }
    val callHistoryItems = remember { mutableStateListOf<NexoCallHistoryItem>() }
    val currentUserId = remember { MessagingRepository.currentUserId() }
    val context = LocalContext.current
    val accountSlot = remember { NexoSupabase.activeAccountSlotId() }
    var myAvailability by remember(accountSlot) {
        mutableStateOf(NexoAvailabilityPrefs.getMyStatus(context, accountSlot))
    }
    val scope = rememberCoroutineScope()
    val pageSize = 30
    val callHistoryPageSize = 30

    suspend fun loadInboxPage(reset: Boolean) {
        if (reset) {
            isLoading = true
            nextOffset = 0
            hasMore = false
            conversations.clear()
            if (!showArchived) requests.clear()
            errorMessage = null
        } else {
            if (isLoadingMore || !hasMore) return
            isLoadingMore = true
        }

        val pageOffset = if (reset) 0 else nextOffset
        try {
            val friendsResult = loadFriendsPage(100)
            if (!friendsResult.success) {
                errorMessage = friendsResult.error ?: "Unable to load conversations. Please try again."
                return
            }
            friendMembers.clear()
            friendMembers.addAll(friendsResult.friends)
            val notesResult = MessagingRepository.loadActiveUserNotes(
                listOfNotNull(currentUserId) + friendsResult.friends.map { it.userId }
            )
            if (notesResult.success) {
                userNotes.clear()
                userNotes.addAll(notesResult.data.orEmpty())
            }
            val priorityResult = MessagingRepository.loadPriorityConversationIds()
            if (priorityResult.success) priorityConversationIds = priorityResult.data.orEmpty()
            val mutedResult = MessagingRepository.loadMutedConversations()
            if (mutedResult.success) mutedConversationIds = mutedResult.data.orEmpty().map { it.conversationId }.toSet()
            val unreadResult = loadUnreadCountsPage()
            val result = loadConversationsPage(
                friendsResult.friends,
                unreadResult.data.orEmpty(),
                pageSize,
                pageOffset,
                showArchived
            )

            if (result.success) {
                val page = result.data.orEmpty()
                if (reset && !showArchived) {
                    val requestsResult = loadRequestsPage()
                    if (requestsResult.success) {
                        requests.clear()
                        requests.addAll(requestsResult.data.orEmpty())
                    } else {
                        errorMessage = requestsResult.error ?: "Unable to load message requests."
                    }
                }
                // Apply the same request exclusion to every inbox page. Filtering
                // only the first page allowed pending request conversations to
                // appear in the regular inbox after the user scrolled further.
                val pendingConversationIds = if (!showArchived) {
                    requests.filter { it.status == "pending" }
                        .map { it.conversationId }
                        .toSet()
                } else {
                    emptySet()
                }

                val visiblePage = page.filterNot { it.conversationId in pendingConversationIds }
                if (reset) conversations.clear()
                val existingIds = conversations.map { it.conversationId }.toSet()
                conversations.addAll(visiblePage.filterNot { it.conversationId in existingIds })
                nextOffset = pageOffset + pageSize
                hasMore = page.size == pageSize
            } else {
                errorMessage = result.error ?: "Unable to load conversations."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            errorMessage = "Unable to load messages. Please try again."
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    suspend fun refreshInbox() {
        loadInboxPage(reset = true)
    }

    suspend fun refreshUserNotes() {
        val ids = listOfNotNull(currentUserId) + friendMembers.map { it.userId }
        val result = MessagingRepository.loadActiveUserNotes(ids)
        if (result.success) {
            userNotes.clear()
            userNotes.addAll(result.data.orEmpty())
        }
    }

    fun openPersonConversation(userId: String) {
        if (userId.isBlank() || creatingConversationFor != null) return
        val existing = conversations.firstOrNull {
            it.conversationType == "direct" && it.otherUserId == userId
        }
        if (existing != null) {
            onOpenConversation(existing)
            return
        }
        creatingConversationFor = userId
        scope.launch {
            try {
                val result = MessagingRepository.startDirectConversation(userId)
                if (result.success && !result.data.isNullOrBlank()) {
                    val conversationId = result.data!!
                    val friend = friendMembers.firstOrNull { it.userId == userId }
                    val discover = peopleSearchResults.firstOrNull { it.userId == userId }
                    val resolvedName = when {
                        friend != null -> listOfNotNull(friend.firstName, friend.lastName)
                            .joinToString(" ").ifBlank { friend.username ?: "NEXO member" }
                        discover != null -> listOfNotNull(discover.firstName, discover.lastName)
                            .joinToString(" ").ifBlank { discover.username ?: "NEXO member" }
                        else -> null
                    }
                    val resolvedPhoto = friend?.profilePhotoUrl ?: discover?.profilePhotoUrl
                    if (resolvedName != null) {
                        onOpenConversation(
                            NexoConversationSummary(
                                conversationId = conversationId,
                                conversationType = "direct",
                                otherUserId = userId,
                                otherUserName = resolvedName,
                                otherUserPhoto = resolvedPhoto
                            )
                        )
                    } else {
                        onOpenConversationById(conversationId)
                    }
                } else {
                    errorMessage = result.error ?: "Conversation could not be opened."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                errorMessage = "Conversation could not be opened. Please try again."
            } finally {
                creatingConversationFor = null
            }
        }
    }

    fun loadCallHistory(reset: Boolean) {
        if (reset && callHistoryLoading) return
        if (!reset && (callHistoryLoadingMore || !callHistoryHasMore)) return
        val requestedOffset = if (reset) 0 else callHistoryOffset
        if (reset) {
            callHistoryLoading = true
        } else {
            callHistoryLoadingMore = true
        }
        callHistoryError = null
        scope.launch {
            try {
                val result = loadCallHistoryPage(callHistoryPageSize, requestedOffset)
                if (result.success) {
                    if (reset) callHistoryItems.clear()
                    val existingIds = callHistoryItems.map { it.call.id }.toSet()
                    callHistoryItems.addAll(
                        result.items.filterNot { it.call.id in existingIds }
                    )
                    callHistoryOffset = requestedOffset + result.items.size
                    callHistoryHasMore = result.hasMore
                } else {
                    callHistoryErrorIsReset = reset
                    callHistoryError = result.error ?: "Call history could not be loaded."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                callHistoryErrorIsReset = reset
                callHistoryError = exception.message
                    ?: "Call history could not be loaded. Please try again."
            } finally {
                if (reset) callHistoryLoading = false
                else callHistoryLoadingMore = false
            }
        }
    }

    LaunchedEffect(showCallHistory) {
        if (showCallHistory) loadCallHistory(reset = true)
    }

    LaunchedEffect(openCallHistoryRequested) {
        if (openCallHistoryRequested) {
            showMissedCallsOnly = true
            showCallHistory = true
            onCallHistoryRequestHandled()
        }
    }

    LaunchedEffect(currentUserId) {
        val userId = currentUserId ?: return@LaunchedEffect
        var reconnectAttempt = 0
        val retryDelaysMs = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L)
        val everSubscribed = AtomicBoolean(false)

        while (true) {
            val inboxChannel = NexoSupabase.client.channel(
                "nexo:inbox-updates:$userId"
            )
            val wasPreviouslySubscribed = everSubscribed.get()
            val disconnectedSignal = CompletableDeferred<Unit>()
            val newMessages = inboxChannel.postgresChangeFlow<PostgresAction.Insert>(
                schema = "public"
            ) {
                table = "messages"
            }
            val membershipUpdates = inboxChannel.postgresChangeFlow<PostgresAction.Update>(
                schema = "public"
            ) {
                table = "conversation_members"
                filter("user_id", FilterOperator.EQ, userId)
            }
            val noteInserts = inboxChannel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                table = "user_notes"
            }
            val noteUpdates = inboxChannel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
                table = "user_notes"
            }
            val noteDeletes = inboxChannel.postgresChangeFlow<PostgresAction.Delete>(schema = "public") {
                table = "user_notes"
            }

            val noteInsertCollector = launch { noteInserts.collect { refreshUserNotes() } }
            val noteUpdateCollector = launch { noteUpdates.collect { refreshUserNotes() } }
            val noteDeleteCollector = launch { noteDeletes.collect { refreshUserNotes() } }

            val messageCollector = launch {
                newMessages.collect {
                    loadInboxPage(reset = true)
                }
            }
            val membershipCollector = launch {
                membershipUpdates.collect {
                    loadInboxPage(reset = true)
                }
            }
            val statusCollector = launch {
                inboxChannel.status.collect { channelStatus ->
                    val channelReady =
                        channelStatus == RealtimeChannel.Status.SUBSCRIBED
                    if (channelReady) everSubscribed.set(true)

                    if (
                        shouldRestartNexoRealtimeChannel(
                            hasEverSubscribed = everSubscribed.get(),
                            isCurrentlySubscribed = channelReady
                        )
                    ) {
                        disconnectedSignal.complete(Unit)
                    }
                }
            }

            var shouldRetry = false
            try {
                inboxChannel.subscribe(blockUntilSubscribed = true)
                everSubscribed.set(true)
                if (wasPreviouslySubscribed) {
                    // Restore the current inbox snapshot after the outage so
                    // messages/membership changes missed during the gap appear.
                    loadInboxPage(reset = true)
                }
                reconnectAttempt = 0
                errorMessage = null
                disconnectedSignal.await()
                errorMessage =
                    "Live inbox updates are reconnecting. The inbox will refresh when the connection is restored."
                shouldRetry = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                errorMessage =
                    "Live inbox updates are temporarily unavailable. The inbox will retry automatically."
                shouldRetry = true
            } finally {
                statusCollector.cancel()
                messageCollector.cancel()
                membershipCollector.cancel()
                noteInsertCollector.cancel()
                noteUpdateCollector.cancel()
                noteDeleteCollector.cancel()
                try {
                    NexoSupabase.client.realtime.removeChannel(inboxChannel)
                } catch (_: Exception) {
                    // Best-effort cleanup when leaving the inbox or retrying.
                }
            }

            if (!shouldRetry) return@LaunchedEffect

            reconnectAttempt += 1
            val retryIndex = (reconnectAttempt - 1).coerceIn(0, retryDelaysMs.lastIndex)
            delay(retryDelaysMs[retryIndex])
        }
    }

    LaunchedEffect(searchQuery) {
        val query = searchQuery.trim()
        if (query.length < 2) {
            messageSearchResults = emptyList()
            messageSearchError = null
            isSearchingMessages = false
        } else {
            delay(350)
            isSearchingMessages = true
            messageSearchError = null
            val result = MessagingRepository.searchMyMessages(query, limit = 30)
            if (result.success) {
                messageSearchResults = result.data.orEmpty()
            } else {
                messageSearchResults = emptyList()
                messageSearchError = result.error ?: "Message search could not be completed."
            }
            isSearchingMessages = false
        }
    }

    LaunchedEffect(searchQuery) {
        val query = searchQuery.trim()
        if (query.length < 2) {
            peopleSearchResults = emptyList()
            peopleSearchError = null
            isSearchingPeople = false
        } else {
            delay(350)
            isSearchingPeople = true
            peopleSearchError = null
            val result = DiscoverRepository.searchMembers(query, limit = 12)
            if (result.success) {
                peopleSearchResults = result.members.filter { it.userId != currentUserId }
            } else {
                peopleSearchResults = emptyList()
                peopleSearchError = result.error ?: "People search could not be completed."
            }
            isSearchingPeople = false
        }
    }

    LaunchedEffect(showArchived) {
        refreshInbox()
    }

    // Re-run after each page finishes, even when request-only pages add no
    // visible conversations. This is required to locate notification targets
    // beyond filtered Message Request rows.
    LaunchedEffect(openConversationId, isLoading, isLoadingMore, conversations.size, hasMore) {
        val targetId = openConversationId ?: return@LaunchedEffect
        if (showArchived || isLoading) return@LaunchedEffect
        val match = conversations.firstOrNull { it.conversationId == targetId }
        if (match != null) {
            onOpenConversation(match)
            onNotificationConversationHandled()
        } else if (hasMore && !isLoadingMore) {
            loadInboxPage(reset = false)
        } else if (!hasMore) {
            onNotificationConversationHandled()
        }
    }

    val selectedInboxFilter = NexoInboxFilter.fromKey(inboxFilter, showArchived)
    val unreadConversationCount = conversations.count { it.unreadCount > 0 }
    val filteredConversations = filterNexoInboxConversations(
        conversations = filterNexoConversations(conversations, searchQuery),
        filter = selectedInboxFilter,
        priorityConversationIds = priorityConversationIds
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nexoResponsiveWidth(maxWidth = 1080.dp)
    ) {
        var activeHubSection by rememberSaveable { mutableStateOf(NexoMessengerHubSection.CHATS) }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        showArchived -> "Archived chats"
                        activeHubSection == NexoMessengerHubSection.PEOPLE -> "People"
                        else -> "Chats"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            val next = when (myAvailability) {
                                NexoPresenceVisualStatus.ACTIVE -> NexoPresenceVisualStatus.BUSY
                                NexoPresenceVisualStatus.BUSY -> NexoPresenceVisualStatus.OFFLINE
                                NexoPresenceVisualStatus.OFFLINE -> NexoPresenceVisualStatus.ACTIVE
                            }
                            myAvailability = next
                            NexoAvailabilityPrefs.setMyStatus(context, accountSlot, next)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(myAvailability.dotColor)
                        )
                        Text(
                            text = myAvailability.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            var showSoundPicker by rememberSaveable { mutableStateOf(false) }
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                IconButton(
                    onClick = { showSoundPicker = true }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Notification and call sounds",
                        modifier = Modifier.size(20.dp),
                        tint = NexoColors.BrandBlue
                    )
                }
            }
            NexoStandaloneSoundPickerDialog(
                visible = showSoundPicker,
                initialCategory = NexoSoundCategory.MESSAGE,
                onDismiss = { showSoundPicker = false }
            )
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                IconButton(
                    onClick = { showCallHistory = true },
                    enabled = !callHistoryLoading
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Call history",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                IconButton(
                    onClick = { showNewChatDialog = true },
                    enabled = !isLoading
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "New message",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                IconButton(
                    onClick = { scope.launch { refreshInbox() } },
                    enabled = !isLoading && !isLoadingMore
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh inbox",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (activeHubSection == NexoMessengerHubSection.PEOPLE) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "people_header") {
                    Text(
                        text = "Active & Friends (${friendMembers.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (friendMembers.isEmpty()) {
                    item(key = "people_empty") {
                        NexoEmptyState(
                            title = "No friends yet",
                            message = "Add friends to see who's available to message on NEXO Messenger.",
                            icon = Icons.Default.People,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    items(friendMembers, key = { it.userId }) { friend ->
                        val friendName = listOfNotNull(friend.firstName, friend.lastName)
                            .joinToString(" ")
                            .ifBlank { friend.username ?: "NEXO member" }
                        val friendPresence = rememberObservedPresenceStatus(friend.userId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { openPersonConversation(friend.userId) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NexoMessengerMemberAvatar(
                                userId = friend.userId,
                                displayName = friendName,
                                rawPhotoPath = friend.profilePhotoUrl,
                                size = 48.dp,
                                isGroup = false,
                                presenceStatus = friendPresence,
                                ringBackgroundColor = MaterialTheme.colorScheme.background
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(friendName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    buildString {
                                        append(friendPresence.label)
                                        friend.username?.takeIf { it.isNotBlank() }?.let { append(" · @$it") }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (friendPresence == NexoPresenceVisualStatus.ACTIVE) {
                                        friendPresence.dotColor
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Chat,
                                    contentDescription = "Message $friendName",
                                    tint = Color(0xFF0084FF),
                                    modifier = Modifier.padding(8.dp).size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("messages-search"),
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            placeholder = { Text("Search", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    NexoTextButton(onClick = { searchQuery = "" }) { Text("Clear") }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )

        NexoMessengerFilterChipsRow(
            selectedFilter = selectedInboxFilter,
            unreadConversationCount = unreadConversationCount,
            onSelectFilter = { selected ->
                if (selected == NexoInboxFilter.ARCHIVED) {
                    showArchived = true
                    inboxFilter = "all"
                } else {
                    showArchived = false
                    inboxFilter = selected.key
                }
            }
        )

        NexoMessengerNotesStrip(
            friends = friendMembers,
            currentUserId = currentUserId,
            notes = userNotes,
            onSaveNote = { MessagingRepository.saveMyUserNote(it) },
            onClearNote = { MessagingRepository.clearMyUserNote() },
            onReload = { refreshUserNotes() },
            onOpenFriend = { friend -> openPersonConversation(friend.userId) }
        )

        if (searchQuery.trim().length >= 2) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
            ) {
                Text("People", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when {
                    isSearchingPeople -> NexoLoadingState(
                        message = "Searching people…",
                        modifier = Modifier.fillMaxWidth().height(64.dp)
                    )
                    peopleSearchError != null -> NexoInlineError(
                        peopleSearchError ?: "People search failed.",
                        modifier = Modifier.fillMaxWidth()
                    )
                    peopleSearchResults.isEmpty() -> Text(
                        "No matching people found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> peopleSearchResults.forEach { member ->
                        val displayName = listOfNotNull(member.firstName, member.lastName)
                            .joinToString(" ").ifBlank { member.username ?: "NEXO member" }
                        val memberPresence = rememberObservedPresenceStatus(member.userId)
                        NexoSurfaceCard(
                            modifier = Modifier.fillMaxWidth().clickable {
                                openPersonConversation(member.userId)
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(NexoSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                            ) {
                                NexoMessengerMemberAvatar(
                                    userId = member.userId,
                                    displayName = displayName,
                                    rawPhotoPath = member.profilePhotoUrl,
                                    size = 42.dp,
                                    isGroup = false,
                                    presenceStatus = memberPresence
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(displayName, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        member.username?.let { "@$it" } ?: "NEXO member",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (creatingConversationFor == member.userId) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        when {
                                            member.isFriend -> "Friend"
                                            member.outgoingRequestPending -> "Request sent"
                                            member.incomingRequestPending -> "Request received"
                                            else -> "Message"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(NexoSpacing.xs))
                Text("Messages", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when {
                    isSearchingMessages -> NexoLoadingState(
                        message = "Searching messages…",
                        modifier = Modifier.fillMaxWidth().height(64.dp)
                    )
                    messageSearchError != null -> NexoInlineError(
                        messageSearchError ?: "Message search failed.",
                        modifier = Modifier.fillMaxWidth()
                    )
                    messageSearchResults.isEmpty() -> Text(
                        "No matching messages found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> messageSearchResults.forEach { result ->
                        val conversation = conversations.firstOrNull { it.conversationId == result.conversationId }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoRadii.medium))
                                .clickable { onOpenConversationById(result.conversationId) },
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(modifier = Modifier.padding(NexoSpacing.sm)) {
                                Text(
                                    result.conversationTitle?.takeIf { it.isNotBlank() }
                                        ?: conversation?.otherUserName
                                        ?: "Conversation",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    NexoE2eeCrypto.formatInboxPreview(result.messageBody),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        NexoDivider()

        val incomingRequests = requests.filter { it.direction == "incoming" && it.status == "pending" }
        val outgoingRequests = requests.filter { it.direction == "outgoing" && it.status == "pending" }
        val historicalRequests = requests.filter { it.status != "pending" }
        val visibleIncomingRequests = if (requestFilter == "all" || requestFilter == "incoming") {
            incomingRequests
        } else emptyList()
        val visibleOutgoingRequests = if (requestFilter == "all" || requestFilter == "sent") {
            outgoingRequests
        } else emptyList()
        val visibleHistoryRequests = if (requestFilter == "history") historicalRequests else emptyList()

        if (!showArchived) {
            requestActionMessage?.let { message ->
                if (requestActionIsError) {
                    NexoInlineError(
                        message,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md)
                    )
                } else {
                    Text(
                        message,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (!showArchived && requests.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
            ) {
                requestReportConfirmation?.let { confirmation ->
                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            confirmation,
                            modifier = Modifier.padding(NexoSpacing.md),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                        FilterChip(
                            selected = requestFilter == "all",
                            onClick = { requestFilter = "all" },
                            label = { Text("Pending (${incomingRequests.size + outgoingRequests.size})") }
                        )
                        FilterChip(
                            selected = requestFilter == "incoming",
                            onClick = { requestFilter = "incoming" },
                            label = { Text("Incoming (${incomingRequests.size})") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                        FilterChip(
                            selected = requestFilter == "sent",
                            onClick = { requestFilter = "sent" },
                            label = { Text("Sent (${outgoingRequests.size})") }
                        )
                        FilterChip(
                            selected = requestFilter == "history",
                            onClick = { requestFilter = "history" },
                            label = { Text("History (${historicalRequests.size})") }
                        )
                    }
                }

                when (requestFilter) {
                    "history" -> {
                        if (visibleHistoryRequests.isEmpty()) {
                            Text(
                                "No message request history yet.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Text("Request history", fontWeight = FontWeight.Bold)
                            visibleHistoryRequests.forEach { request ->
                                val memberName = request.requesterName
                                    ?.takeIf { it.isNotBlank() } ?: "NEXO member"
                                val statusLabel = if (request.status == "accepted") "Accepted" else "Declined"
                                val description = when {
                                    request.direction == "incoming" && request.status == "accepted" ->
                                        "You accepted $memberName's message request."
                                    request.direction == "incoming" ->
                                        "You declined $memberName's message request."
                                    request.status == "accepted" ->
                                        "Your message request was accepted."
                                    else -> "Your message request was declined."
                                }
                                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(NexoSpacing.md)) {
                                        Text(
                                            if (request.direction == "incoming") memberName else "Sent request",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "$statusLabel · $description",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (visibleIncomingRequests.isEmpty() && visibleOutgoingRequests.isEmpty()) {
                            Text(
                                when (requestFilter) {
                                    "incoming" -> "No incoming message requests."
                                    "sent" -> "No sent message requests."
                                    else -> "No pending message requests."
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (visibleIncomingRequests.isNotEmpty()) {
                            Text(
                                "Message requests (${visibleIncomingRequests.size})",
                                fontWeight = FontWeight.Bold
                            )
                            visibleIncomingRequests.forEach { request ->
                                NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        Modifier.padding(NexoSpacing.md),
                                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                                    ) {
                                        Text(
                                            request.requesterName?.takeIf { it.isNotBlank() } ?: "NEXO member",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "Wants to start a conversation with you.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                                            NexoPrimaryButton(
                                                text = "Accept",
                                                enabled = workingRequestId == null && !isSubmittingRequestReport,
                                                loading = workingRequestId == request.requestId,
                                                onClick = {
                                                    if (workingRequestId != null) return@NexoPrimaryButton
                                                    workingRequestId = request.requestId
                                                    scope.launch {
                                                        try {
                                                            val response = respondToMessageRequestAction(request.requestId, true)
                                                            if (response.success) {
                                                                refreshInbox()
                                                                onOpenConversation(
                                                                    NexoConversationSummary(
                                                                        conversationId = request.conversationId,
                                                                        conversationType = "direct",
                                                                        otherUserId = request.requesterId,
                                                                        otherUserName = request.requesterName?.takeIf { it.isNotBlank() } ?: "NEXO member",
                                                                        otherUserPhoto = request.requesterPhotoUrl
                                                                    )
                                                                )
                                                            } else {
                                                                errorMessage = response.error ?: "Unable to accept request."
                                                            }
                                                        } finally {
                                                            workingRequestId = null
                                                        }
                                                    }
                                                }
                                            )
                                            NexoOutlinedActionButton(
                                                text = "Decline",
                                                enabled = workingRequestId == null && !isSubmittingRequestReport,
                                                onClick = {
                                                    if (workingRequestId != null) return@NexoOutlinedActionButton
                                                    workingRequestId = request.requestId
                                                    scope.launch {
                                                        try {
                                                            val response = respondToMessageRequestAction(request.requestId, false)
                                                            if (response.success) refreshInbox()
                                                            else errorMessage = response.error ?: "Unable to decline request."
                                                        } finally {
                                                            workingRequestId = null
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                        NexoTextButton(
                                            enabled = workingRequestId == null && !isSubmittingRequestReport,
                                            onClick = {
                                                requestActionMessage = null
                                                blockRequestTarget = request
                                            }
                                        ) {
                                            Text(
                                                "Block & decline",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        NexoTextButton(
                                            enabled = !isSubmittingRequestReport && workingRequestId == null,
                                            onClick = {
                                                reportingRequest = request
                                                reportReason = ""
                                                reportDetails = ""
                                                requestReportError = null
                                            }
                                        ) {
                                            Text(
                                                "Report",
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (visibleOutgoingRequests.isNotEmpty()) {
                            Text("Sent requests", fontWeight = FontWeight.SemiBold)
                            visibleOutgoingRequests.forEach {
                                Text(
                                    "Your message request is waiting for the recipient to accept.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (errorMessage != null && conversations.isEmpty() && !isLoading) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                NexoErrorState(
                    message = errorMessage.orEmpty(),
                    onRetry = { scope.launch { refreshInbox() } },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (isLoading && conversations.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = NexoSpacing.xs)
            ) {
                repeat(6) { index ->
                    NexoListRowSkeleton(description = "Loading conversation row ${index + 1}")
                }
            }
        } else if (filteredConversations.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                NexoEmptyState(
                    title = when {
                        searchQuery.isNotBlank() && hasMore -> "No loaded conversations match"
                        searchQuery.isNotBlank() -> "No matching conversations"
                        showArchived -> "No archived conversations"
                        else -> "No conversations yet"
                    },
                    message = when {
                        searchQuery.isNotBlank() && hasMore ->
                            "Load more to search the next page, or try another name or message."
                        searchQuery.isNotBlank() ->
                            "Try another name or search term."
                        showArchived ->
                            "Conversations you archive will appear here."
                        else ->
                            "Open a friend's profile, Groups or Channels to start connecting."
                    },
                    icon = Icons.Default.Chat,
                    modifier = Modifier.fillMaxWidth()
                )
                if (searchQuery.isNotBlank() && hasMore) {
                    NexoOutlinedActionButton(
                        text = if (isLoadingMore) "Loading…" else "Load more conversations",
                        onClick = { scope.launch { loadInboxPage(reset = false) } },
                        enabled = !isLoadingMore,
                        loading = isLoadingMore,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(filteredConversations, key = { it.conversationId }) { conversation ->
                    val isGroup = conversation.conversationType != "direct"
                    val isMuted = conversation.conversationId in mutedConversationIds
                    val isUnread = conversation.unreadCount > 0
                    var menuExpanded by remember(conversation.conversationId) { mutableStateOf(false) }
                    var isUpdating by remember(conversation.conversationId) { mutableStateOf(false) }

                    NexoSwipeableInboxRow(
                        isMuted = isMuted,
                        isArchived = showArchived,
                        onToggleMute = {
                            scope.launch {
                                isUpdating = true
                                val mutedUntil = if (isMuted) null else Instant.parse("9999-12-31T23:59:59Z").toString()
                                val result = MessagingRepository.setConversationMuted(conversation.conversationId, mutedUntil)
                                if (result.success && result.data == true) {
                                    mutedConversationIds = if (isMuted) {
                                        mutedConversationIds - conversation.conversationId
                                    } else {
                                        mutedConversationIds + conversation.conversationId
                                    }
                                } else {
                                    errorMessage = result.error ?: "Could not update notification mute."
                                }
                                isUpdating = false
                            }
                        },
                        onMarkUnread = if (!showArchived) {
                            {
                                scope.launch {
                                    isUpdating = true
                                    val result = MessagingRepository.markConversationUnread(conversation.conversationId)
                                    if (result.success && result.data == true) refreshInbox()
                                    else errorMessage = result.error ?: "Could not mark conversation unread."
                                    isUpdating = false
                                }
                            }
                        } else null,
                        onToggleArchive = {
                            scope.launch {
                                isUpdating = true
                                val result = MessagingRepository.setConversationArchived(
                                    conversation.conversationId,
                                    archived = !showArchived
                                )
                                if (result.success && result.data == true) refreshInbox()
                                else errorMessage = result.error ?: "Could not update archive status."
                                isUpdating = false
                            }
                        }
                    ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                stateDescription = if (isUnread) {
                                    "${conversation.unreadCount} unread messages"
                                } else {
                                    "No unread messages"
                                }
                            }
                            .clickable(
                                onClickLabel = "Open conversation with ${conversation.otherUserName}",
                                role = Role.Button,
                                onClick = { onOpenConversation(conversation) }
                            )
                            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val peerPresence = if (!isGroup) {
                            rememberObservedPresenceStatus(conversation.otherUserId, enabled = true)
                        } else null
                        NexoMessengerMemberAvatar(
                            userId = conversation.otherUserId,
                            displayName = conversation.otherUserName,
                            rawPhotoPath = conversation.otherUserPhoto,
                            size = 56.dp,
                            isGroup = isGroup,
                            presenceStatus = peerPresence,
                            ringBackgroundColor = MaterialTheme.colorScheme.background
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    conversation.otherUserName,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                conversation.lastMessageTime?.let { timestamp ->
                                    Text(
                                        formatNexoInboxTimestamp(timestamp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUnread) Color(0xFF0084FF) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isMuted) {
                                    Icon(
                                        Icons.Default.VolumeOff,
                                        contentDescription = "Notifications muted",
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    conversation.lastMessage
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { NexoE2eeCrypto.formatInboxPreview(it) }
                                        ?: "No messages yet",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (conversation.conversationId in priorityConversationIds) {
                                Text(
                                    "Priority",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF0084FF),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (isUnread) {
                            Spacer(Modifier.width(8.dp))
                            Surface(shape = CircleShape, color = Color(0xFF0084FF)) {
                                Text(
                                    conversation.unreadCount.coerceAtMost(99).toString(),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Box {
                            NexoIconActionButton(
                                image = Icons.Default.MoreVert,
                                contentDescription = "Conversation options",
                                onClick = { menuExpanded = true },
                                enabled = !isUpdating
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (!showArchived) {
                                    DropdownMenuItem(
                                        text = { Text("Mark as unread") },
                                        onClick = {
                                            menuExpanded = false
                                            scope.launch {
                                                isUpdating = true
                                                val result = MessagingRepository.markConversationUnread(conversation.conversationId)
                                                if (result.success && result.data == true) {
                                                    refreshInbox()
                                                } else {
                                                    errorMessage = result.error ?: "Could not mark conversation unread."
                                                }
                                                isUpdating = false
                                            }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(if (showArchived) "Unarchive" else "Archive") },
                                    onClick = {
                                        menuExpanded = false
                                        scope.launch {
                                            isUpdating = true
                                            val result = MessagingRepository.setConversationArchived(
                                                conversation.conversationId,
                                                archived = !showArchived
                                            )
                                            if (result.success && result.data == true) {
                                                refreshInbox()
                                            } else {
                                                errorMessage = result.error ?: "Could not update archive status."
                                            }
                                            isUpdating = false
                                        }
                                    }
                                )
                            }
                        }
                    }
                    }
                    NexoDivider(
                        modifier = Modifier.padding(start = 84.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
                if (hasMore) {
                    item(key = "load_more") {
                        Box(Modifier.fillMaxWidth().padding(NexoSpacing.md), contentAlignment = Alignment.Center) {
                            NexoOutlinedActionButton(
                                text = if (isLoadingMore) "Loading…" else "Load more conversations",
                                onClick = { scope.launch { loadInboxPage(reset = false) } },
                                enabled = !isLoadingMore,
                                loading = isLoadingMore
                            )
                        }
                    }
                }
            }
        }
        }

        // Messenger Hub bottom quick-switcher bar (Chats / People / Calls)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexoMessengerHubSection.entries.forEach { section ->
                    val selected = when (section) {
                        NexoMessengerHubSection.CALLS -> showCallHistory
                        else -> !showCallHistory && activeHubSection == section
                    }
                    val icon = when (section) {
                        NexoMessengerHubSection.CHATS -> Icons.Default.Chat
                        NexoMessengerHubSection.PEOPLE -> Icons.Default.People
                        NexoMessengerHubSection.CALLS -> Icons.Default.Call
                    }
                    val tint = if (selected) Color(0xFF0084FF) else MaterialTheme.colorScheme.onSurfaceVariant
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                if (section == NexoMessengerHubSection.CALLS) {
                                    showCallHistory = true
                                } else {
                                    showCallHistory = false
                                    activeHubSection = section
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        Text(
                            text = section.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint
                        )
                    }
                }
            }
        }
    }

    blockRequestTarget?.let { request ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (workingRequestId == null) blockRequestTarget = null },
            title = "Block member and decline request?",
            message = "This declines the pending request and blocks the sender. Blocking also removes any existing friend and follow connection between you.",
            confirmLabel = "Confirm block",
            dismissLabel = "Cancel",
            destructive = true,
            loading = workingRequestId == request.requestId,
            onConfirm = {
                if (workingRequestId == null) {
                    scope.launch {
                        workingRequestId = request.requestId
                        requestActionMessage = null
                        var requestWasDeclined = false
                        try {
                            val decline = respondToMessageRequestAction(request.requestId, false)
                            if (!decline.success) {
                                requestActionIsError = true
                                requestActionMessage = decline.error
                                    ?: "The request could not be declined. The member was not blocked."
                                blockRequestTarget = null
                            } else {
                                requestWasDeclined = true
                                val blocked = blockMemberAction(request.requesterId)
                                blockRequestTarget = null
                                if (blocked) {
                                    requestActionIsError = false
                                    requestActionMessage = "Member blocked and message request declined."
                                } else {
                                    requestActionIsError = true
                                    requestActionMessage = "The request was declined, but the member could not be blocked. Block them from their profile."
                                }
                                refreshInbox()
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            blockRequestTarget = null
                            requestActionIsError = true
                            requestActionMessage = if (requestWasDeclined) {
                                "The request was declined, but the member could not be blocked. Block them from their profile."
                            } else {
                                "The request could not be declined, so no block was attempted."
                            }
                            if (requestWasDeclined) refreshInbox()
                        } finally {
                            workingRequestId = null
                        }
                    }
                }
            }
        )
    }

    reportingRequest?.let { request ->
        val reasons = listOf(
            "harassment_bullying" to "Harassment or bullying",
            "hate_discrimination" to "Hate or discrimination",
            "threats_intimidation" to "Threats or intimidation",
            "spam_scam" to "Spam or scam",
            "impersonation" to "Impersonation",
            "privacy_violation" to "Privacy violation",
            "inappropriate_content" to "Inappropriate content",
            "other" to "Other"
        )
        NexoAlertDialog(
            onDismissRequest = {
                if (!isSubmittingRequestReport) reportingRequest = null
            },
            title = { Text("Report message request") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        "Choose the reason that best describes the issue with this member.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    requestReportError?.let { message ->
                        NexoInlineError(message, modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                    reasons.forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = reportReason == value,
                                    enabled = !isSubmittingRequestReport,
                                    role = Role.RadioButton,
                                    onClick = { reportReason = value }
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = reportReason == value,
                                onClick = null,
                                enabled = !isSubmittingRequestReport
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                    NexoOutlinedTextField(
                        value = reportDetails,
                        onValueChange = { if (it.length <= 2000) reportDetails = it },
                        label = { Text("Additional details (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        enabled = !isSubmittingRequestReport,
                        supportingText = { Text("${reportDetails.length}/2000") }
                    )
                }
            },
            confirmButton = {
                NexoTextButton(
                    onClick = {
                        if (reportReason.isNotBlank() && !isSubmittingRequestReport) {
                            scope.launch {
                                isSubmittingRequestReport = true
                                requestReportError = null
                                requestReportConfirmation = null
                                try {
                                    val result = submitUserReport(
                                        reportReason,
                                        reportDetails.trim().takeIf { it.isNotEmpty() },
                                        null,
                                        request.requesterId
                                    )
                                    if (result.success) {
                                        reportingRequest = null
                                        requestReportConfirmation =
                                            "Report submitted. Thank you for helping keep NEXO safe."
                                    } else {
                                        requestReportError = result.error
                                            ?: "Report could not be submitted. Please try again."
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    requestReportError = "Report could not be submitted. Please try again."
                                } finally {
                                    isSubmittingRequestReport = false
                                }
                            }
                        }
                    },
                    enabled = reportReason.isNotBlank() && !isSubmittingRequestReport
                ) {
                    if (isSubmittingRequestReport) {
                        NexoInlineProgressIndicator(
                            description = "Submitting conversation report",
                            size = 18.dp
                        )
                    } else {
                        Text("Submit report")
                    }
                }
            },
            dismissButton = {
                NexoTextButton(
                    onClick = { reportingRequest = null },
                    enabled = !isSubmittingRequestReport
                ) { Text("Cancel") }
            }
        )
    }

    if (showNewChatDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (creatingConversationFor == null) showNewChatDialog = false },
            title = { Text("New message") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    Text("Choose a friend to start a conversation.", style = MaterialTheme.typography.bodySmall)
                    if (friendMembers.isEmpty()) {
                        Text("No friends are available yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        friendMembers.forEach { friend ->
                            val name = listOfNotNull(friend.firstName, friend.lastName)
                                .joinToString(" ").ifBlank { friend.username ?: "NEXO member" }
                            NexoTextButton(
                                modifier = Modifier.fillMaxWidth(),
                                enabled = creatingConversationFor == null,
                                onClick = {
                                    creatingConversationFor = friend.userId
                                    scope.launch {
                                        try {
                                            val result = MessagingRepository.startDirectConversation(friend.userId)
                                            if (result.success && !result.data.isNullOrBlank()) {
                                                showNewChatDialog = false
                                                onOpenConversation(
                                                    NexoConversationSummary(
                                                        conversationId = result.data!!,
                                                        conversationType = "direct",
                                                        otherUserId = friend.userId,
                                                        otherUserName = name,
                                                        otherUserPhoto = friend.profilePhotoUrl
                                                    )
                                                )
                                            } else {
                                                errorMessage = result.error ?: "Conversation could not be started."
                                            }
                                        } finally {
                                            creatingConversationFor = null
                                        }
                                    }
                                }
                            ) {
                                Text(
                                    if (creatingConversationFor == friend.userId) "Opening…" else name,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Start
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = creatingConversationFor == null,
                    onClick = { showNewChatDialog = false }
                ) { Text("Close") }
            }
        )
    }

    if (showCallHistory) {
        val visibleCallHistory = callHistoryItems.filter { item ->
            !showMissedCallsOnly || (
                item.call.status == "missed" &&
                    item.participant.status == "missed" &&
                    item.call.initiatedBy != currentUserId
                )
        }
        NexoAlertDialog(
            onDismissRequest = { showCallHistory = false },
            title = { Text("Call history") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    val missedCallCount = callHistoryItems.count { item ->
                        item.call.status == "missed" &&
                            item.participant.status == "missed" &&
                            item.call.initiatedBy != currentUserId
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !showMissedCallsOnly,
                            onClick = { showMissedCallsOnly = false },
                            label = { Text("All") }
                        )
                        FilterChip(
                            selected = showMissedCallsOnly,
                            onClick = { showMissedCallsOnly = true },
                            label = { Text(if (missedCallCount > 0) "Missed ($missedCallCount)" else "Missed") }
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${visibleCallHistory.size} ${if (showMissedCallsOnly) "missed" else "recent"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.weight(1f))
                        NexoTextButton(
                            onClick = { loadCallHistory(reset = true) },
                            enabled = !callHistoryLoading
                        ) { Text("Refresh") }
                    }
                    when {
                        callHistoryLoading && callHistoryItems.isEmpty() -> NexoLoadingState(
                            message = "Loading call history…",
                            modifier = Modifier.height(120.dp)
                        )
                        callHistoryError != null && callHistoryItems.isEmpty() -> NexoErrorState(
                            message = callHistoryError ?: "Call history could not be loaded.",
                            onRetry = { loadCallHistory(reset = callHistoryErrorIsReset) },
                            modifier = Modifier.heightIn(min = 100.dp)
                        )
                        visibleCallHistory.isEmpty() && callHistoryError == null -> Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                        ) {
                            Text(
                                if (showMissedCallsOnly && callHistoryHasMore) "No missed calls in this page."
                                else if (showMissedCallsOnly) "No missed calls yet."
                                else "Your recent calls will appear here.",
                                modifier = Modifier.padding(vertical = NexoSpacing.lg),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (callHistoryHasMore) {
                                NexoTextButton(
                                    onClick = { loadCallHistory(reset = false) },
                                    enabled = !callHistoryLoadingMore
                                ) { Text("Load more calls") }
                            }
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                                if (callHistoryError != null && callHistoryErrorIsReset) {
                                    NexoErrorState(
                                        message = callHistoryError ?: "Call history could not be refreshed.",
                                        onRetry = { loadCallHistory(reset = true) }
                                    )
                                }
                                LazyColumn(modifier = Modifier.heightIn(max = 390.dp)) {
                                    items(visibleCallHistory, key = { it.call.id }) { item ->
                                        val isOutgoing = item.call.initiatedBy == currentUserId
                                        val isMissed = item.call.status == "missed" &&
                                            item.participant.status == "missed" && !isOutgoing
                                        val statusLabel = when {
                                            isMissed -> "Missed call"
                                            item.participant.status == "declined" -> "Declined"
                                            item.call.status == "cancelled" -> "Cancelled"
                                            isOutgoing -> "Outgoing call"
                                            else -> "Incoming call"
                                        }
                                        val conversationName = conversations.firstOrNull {
                                            it.conversationId == item.call.conversationId
                                        }?.otherUserName ?: "Conversation"
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(
                                                    onClickLabel = "Open conversation with $conversationName",
                                                    role = Role.Button
                                                ) {
                                                    onOpenConversationById(item.call.conversationId)
                                                    showCallHistory = false
                                                }
                                                .padding(vertical = NexoSpacing.sm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Call,
                                                contentDescription = null,
                                                tint = if (isMissed) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.width(NexoSpacing.sm))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    conversationName,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    buildString {
                                                        append(statusLabel)
                                                        append(" · ")
                                                        append(if (item.call.callType == "video") "Video" else "Audio")
                                                        if (isMissed) append(" · Tap to chat")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isMissed) MaterialTheme.colorScheme.error
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    formatCallHistoryTime(item.call.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            NexoTextButton(onClick = {
                                                onOpenConversationById(item.call.conversationId)
                                                showCallHistory = false
                                            }) { Text("Chat") }
                                        }
                                        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                    if (callHistoryError != null && !callHistoryErrorIsReset) {
                                        item(key = "call_history_error") {
                                            NexoErrorState(
                                                message = callHistoryError ?: "More calls could not be loaded.",
                                                onRetry = { loadCallHistory(reset = callHistoryErrorIsReset) }
                                            )
                                        }
                                    } else if (callHistoryHasMore) {
                                        item(key = "call_history_more") {
                                            NexoTextButton(
                                                onClick = { loadCallHistory(reset = false) },
                                                enabled = !callHistoryLoadingMore
                                            ) {
                                                if (callHistoryLoadingMore) {
                                                    NexoInlineProgressIndicator(
                                                        description = "Loading more call history",
                                                        size = 16.dp
                                                    )
                                                } else {
                                                    Text("Load more calls")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showCallHistory = false }) { Text("Close") }
            }
        )
    }
}

private fun formatCallHistoryTime(value: String): String =
    runCatching {
        java.time.format.DateTimeFormatter
            .ofPattern("d MMM, h:mm a", java.util.Locale.getDefault())
            .withZone(java.time.ZoneId.systemDefault())
            .format(java.time.Instant.parse(value))
    }.getOrElse { value.take(16).replace('T', ' ') }


private fun formatNexoInboxTimestamp(value: String): String {
    return try {
        val instant = Instant.parse(value)
        val local = instant.atZone(ZoneId.systemDefault())
        val now = java.time.ZonedDateTime.now()
        when {
            local.toLocalDate() == now.toLocalDate() ->
                local.format(DateTimeFormatter.ofPattern("h:mm a", java.util.Locale.getDefault()))
            local.year == now.year ->
                local.format(DateTimeFormatter.ofPattern("MMM d", java.util.Locale.getDefault()))
            else ->
                local.format(DateTimeFormatter.ofPattern("MMM d, yyyy", java.util.Locale.getDefault()))
        }
    } catch (_: Exception) {
        ""
    }
}
