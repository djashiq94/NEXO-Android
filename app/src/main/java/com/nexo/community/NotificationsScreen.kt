package com.nexo.community

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAddAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.Call
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class NotificationCategoryFilter(
    val label: String,
    val value: String?
)

private val notificationFilters = listOf(
    NotificationCategoryFilter("All", null),
    NotificationCategoryFilter("Social", "social"),
    NotificationCategoryFilter("Messages", "messages"),
    NotificationCategoryFilter("Groups", "groups"),
    NotificationCategoryFilter("Calls", "calls"),
    NotificationCategoryFilter("System", "system")
)

@Composable
fun NotificationsScreen(
    onOpenNotification: (NexoNotificationItem) -> Unit,
    currentUserId: String? = null,
    onOpenDiscover: () -> Unit = {},
    enableRealtime: Boolean = true,
    loadNotificationsPage: suspend (String?, Int, Int, Boolean) -> NexoNotificationResult<List<NexoNotificationItem>> = {
            category, limit, offset, unreadOnly ->
        NotificationsRepository.load(category, limit, offset, unreadOnly)
    },
    loadUnreadCountPage: suspend () -> NexoNotificationResult<Long> = {
        NotificationsRepository.unreadCount()
    },
    markAllReadPage: suspend () -> NexoNotificationResult<Int> = {
        NotificationsRepository.markAllRead()
    },
    markReadPage: suspend (String) -> NexoNotificationResult<Boolean> = {
        NotificationsRepository.markRead(it)
    },
    markUnreadPage: suspend (String) -> NexoNotificationResult<Boolean> = {
        NotificationsRepository.markUnread(it)
    },
    deleteNotificationPage: suspend (String) -> NexoNotificationResult<Boolean> = {
        NotificationsRepository.delete(it)
    },
    loadActorPhotoPage: suspend (String, String) -> String? = { actorId, path ->
        NexoProfilePhotoCache.resolve(actorId, path)
    }
) {
    val scope = rememberCoroutineScope()
    val resolvedUserId = currentUserId
    val userId = resolvedUserId
    val listState = rememberLazyListState()

    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    var notifications by remember { mutableStateOf<List<NexoNotificationItem>>(emptyList()) }
    var actorPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var unreadCount by remember { mutableStateOf(0L) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var isReloadingNotifications by remember { mutableStateOf(false) }
    var pendingRealtimeReload by remember { mutableStateOf(false) }
    var friendRequestBusyId by remember { mutableStateOf<String?>(null) }
    var friendRequestOutcomes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loadMoreError by remember { mutableStateOf<String?>(null) }
    var actionErrorMessage by remember { mutableStateOf<String?>(null) }
    var realtimeMessage by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(true) }
    var pageOffset by remember { mutableStateOf(0) }
    var lastLoadedNotificationFilterKey by rememberSaveable { mutableStateOf<String?>(null) }
    var savedNotificationAnchorId by rememberSaveable { mutableStateOf<String?>(null) }
    var savedNotificationFirstVisibleIndex by rememberSaveable { mutableIntStateOf(0) }
    var savedNotificationScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    val notificationFilterKey = "${userId.orEmpty()}|${selectedCategory.orEmpty()}|${unreadOnly}"
    var isRestoringNotificationPosition by remember {
        mutableStateOf(
            lastLoadedNotificationFilterKey == notificationFilterKey &&
                (savedNotificationAnchorId != null || savedNotificationFirstVisibleIndex > 0)
        )
    }
    val pageSize = 30

    suspend fun refreshUnreadCount() {
        val result = loadUnreadCountPage()
        if (result.success) unreadCount = result.data ?: 0L
    }

    suspend fun loadFirstPage() {
        isLoading = true
        errorMessage = null
        loadMoreError = null
        pageOffset = 0
        try {
            withTimeout(15_000L) {
                val result = loadNotificationsPage(
                    selectedCategory,
                    pageSize,
                    0,
                    unreadOnly
                )
                if (result.success) {
                    notifications = result.data.orEmpty()
                    pageOffset = notifications.size
                    hasMore = notifications.size == pageSize
                    try {
                        withTimeout(5_000L) { refreshUnreadCount() }
                    } catch (_: Exception) {
                        // The feed is already usable; unread-count refresh must not
                        // keep the entire notification screen in a loading state.
                    }
                } else {
                    errorMessage = result.error ?: "Notifications could not be loaded."
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            errorMessage = "Notifications are taking too long to load. Please tap refresh and try again."
        } catch (_: Exception) {
            errorMessage = "Notifications could not be loaded. Please try again."
        } finally {
            isLoading = false
        }
    }

    LaunchedEffect(listState, notificationFilterKey) {
        snapshotFlow {
            val index = listState.firstVisibleItemIndex
            Triple(
                index,
                listState.firstVisibleItemScrollOffset,
                notifications.getOrNull(index)?.id
            )
        }.collect { (index, offset, anchorId) ->
            if (!isRestoringNotificationPosition && (!isLoading || notifications.isNotEmpty())) {
                savedNotificationAnchorId = anchorId
                savedNotificationFirstVisibleIndex = index
                savedNotificationScrollOffset = offset
            }
        }
    }

    // The feed RPC returns actor photo paths only where the viewer can see
    // the actor's profile details. Sign only those privacy-approved paths.
    LaunchedEffect(notifications.map { it.actorId to it.actorPhotoPath }) {
        val signed = actorPhotoUrls.toMutableMap()
        notifications.forEach { item ->
            val actorId = item.actorId?.takeIf { it.isNotBlank() } ?: return@forEach
            val path = item.actorPhotoPath?.takeIf { it.isNotBlank() } ?: return@forEach
            val key = "$actorId|$path"
            if (!signed.containsKey(key)) {
                try {
                    loadActorPhotoPage(actorId, path)
                        ?.takeIf { it.isNotBlank() }
                        ?.let { signed[key] = it }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Keep the initials/icon fallback when a private photo is unavailable.
                }
            }
        }
        actorPhotoUrls = signed
    }

    fun markAllRead() {
        scope.launch {
            actionErrorMessage = null
            try {
                val result = markAllReadPage()
                if (result.success) {
                    val now = Instant.now().toString()
                    notifications = notifications.map { item ->
                        if (item.readAt == null) item.copy(readAt = now) else item
                    }
                    unreadCount = 0L
                } else {
                    actionErrorMessage = result.error ?: "Notifications could not be marked as read."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                actionErrorMessage = "Notifications could not be marked as read. Please try again."
            }
        }
    }

    fun toggleReadState(item: NexoNotificationItem) {
        scope.launch {
            actionErrorMessage = null
            try {
                val result = if (item.readAt == null) markReadPage(item.id)
                    else markUnreadPage(item.id)
                if (result.success) {
                    val newReadAt = if (item.readAt == null) Instant.now().toString() else null
                    notifications = notifications.map { current ->
                        if (current.id == item.id) current.copy(readAt = newReadAt) else current
                    }.filter { !unreadOnly || it.readAt == null }
                    refreshUnreadCount()
                } else {
                    actionErrorMessage = result.error ?: "Notification read status could not be changed."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                actionErrorMessage = "Notification read status could not be changed. Please try again."
            }
        }
    }

    suspend fun appendNotificationPage(): Boolean {
        if (isLoading || isLoadingMore || !hasMore) return false
        isLoadingMore = true
        loadMoreError = null
        try {
            val result = loadNotificationsPage(
                selectedCategory,
                pageSize,
                pageOffset,
                unreadOnly
            )
            if (result.success) {
                val page = result.data.orEmpty()
                notifications = (notifications + page).distinctBy(NexoNotificationItem::id)
                pageOffset += page.size
                hasMore = page.size == pageSize
                return page.isNotEmpty()
            }
            loadMoreError = result.error?.takeIf { it.isNotBlank() }
                ?: "More notifications could not be loaded. Please try again."
            return false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadMoreError = "More notifications could not be loaded. Please try again."
            return false
        } finally {
            isLoadingMore = false
        }
    }

    fun loadMore() {
        if (isLoading || isLoadingMore || !hasMore) return
        scope.launch { appendNotificationPage() }
    }

    suspend fun restoreNotificationPosition(
        anchorId: String?,
        fallbackIndex: Int,
        scrollOffset: Int
    ) {
        var restorePages = 0
        fun anchorIsAvailable(): Boolean =
            if (anchorId != null) notifications.any { it.id == anchorId }
            else notifications.size > fallbackIndex

        while (
            !anchorIsAvailable() &&
            hasMore &&
            errorMessage == null &&
            loadMoreError == null &&
            restorePages < NEXO_NOTIFICATION_SCROLL_RESTORE_MAX_PAGES
        ) {
            val previousSize = notifications.size
            val loaded = appendNotificationPage()
            restorePages += 1
            if (!loaded || notifications.size <= previousSize) break
        }

        val targetIndex = resolveNexoNotificationScrollIndex(
            notificationIds = notifications.map(NexoNotificationItem::id),
            anchorId = anchorId,
            fallbackIndex = fallbackIndex
        )
        if (targetIndex != null) listState.scrollToItem(targetIndex, scrollOffset)
    }

    suspend fun reloadNotifications(preservePosition: Boolean) {
        if (isReloadingNotifications) {
            pendingRealtimeReload = true
            return
        }
        isReloadingNotifications = true
        var firstPass = true
        try {
            do {
                pendingRealtimeReload = false
                val currentFilterKey = "${userId.orEmpty()}|${selectedCategory.orEmpty()}|${unreadOnly}"
                val effectivePreserve = if (firstPass) {
                    preservePosition
                } else {
                    lastLoadedNotificationFilterKey == currentFilterKey
                }
                firstPass = false
                val anchorId = if (effectivePreserve) savedNotificationAnchorId else null
                val fallbackIndex = if (effectivePreserve) savedNotificationFirstVisibleIndex else 0
                val scrollOffset = if (effectivePreserve) savedNotificationScrollOffset else 0
                isRestoringNotificationPosition = effectivePreserve &&
                    (anchorId != null || fallbackIndex > 0)

                if (!effectivePreserve) {
                    savedNotificationAnchorId = null
                    savedNotificationFirstVisibleIndex = 0
                    savedNotificationScrollOffset = 0
                    // A newly-created LazyListState is already positioned at item 0.
                    // Avoid a cancellable suspend call before the first feed request;
                    // cancellation here used to leave the initial loading skeleton
                    // visible indefinitely without ever entering loadFirstPage().
                    notifications = emptyList()
                }
                lastLoadedNotificationFilterKey = currentFilterKey

                loadFirstPage()
                if (
                    effectivePreserve &&
                    errorMessage == null &&
                    (anchorId != null || fallbackIndex > 0)
                ) {
                    restoreNotificationPosition(anchorId, fallbackIndex, scrollOffset)
                }
            } while (pendingRealtimeReload)
        } finally {
            isRestoringNotificationPosition = false
            isReloadingNotifications = false
        }
    }

    LaunchedEffect(notificationFilterKey) {
        // NotificationsRepository resolves the authenticated session directly.
        val preservePosition = lastLoadedNotificationFilterKey == notificationFilterKey
        reloadNotifications(preservePosition = preservePosition)
    }

    val currentNotificationFilterKey by rememberUpdatedState(notificationFilterKey)

    // Realtime inserts/updates keep the inbox and unread counter current.
    // A 45-second reconciliation also recovers from missed WebSocket events.
    LaunchedEffect(userId, enableRealtime) {
        if (!enableRealtime || userId.isNullOrBlank()) return@LaunchedEffect
        val realtimeTraceId = NexoDiagnostics.beginAction("Notifications", "Subscribe inbox realtime")
        NexoDiagnostics.expect(realtimeTraceId, "notification_realtime_subscribed", 15000L)
        val channel = NexoSupabase.client.channel("nexo:notifications:$userId")
        val changes = channel.postgresChangeFlow<PostgresAction>(
            schema = "public"
        ) {
            table = "member_notifications"
            filter("recipient_id", FilterOperator.EQ, userId)
        }
        val collector = launch {
            changes.collect {
                NexoDiagnostics.record("notification_realtime_change_received", "table=member_notifications")
                reloadNotifications(preservePosition = lastLoadedNotificationFilterKey == currentNotificationFilterKey)
            }
        }
        try {
            channel.subscribe(blockUntilSubscribed = true)
            NexoDiagnostics.received(realtimeTraceId, "notification_realtime_subscribed", "subscription=active")
            NexoDiagnostics.actionResult(realtimeTraceId, "subscribed")
            realtimeMessage = null
            while (true) {
                delay(45_000)
                reloadNotifications(preservePosition = lastLoadedNotificationFilterKey == currentNotificationFilterKey)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NexoDiagnostics.actionResult(realtimeTraceId, "subscription_failed", "fallback_poll_ms=45000")
            NexoDiagnostics.record("notification_realtime_subscription_failed", "Inbox updates will use periodic refresh.", e)
            realtimeMessage = "Live updates are reconnecting. The inbox will refresh periodically."
            while (true) {
                delay(45_000)
                reloadNotifications(preservePosition = lastLoadedNotificationFilterKey == notificationFilterKey)
            }
        } finally {
            collector.cancel()
            withContext(NonCancellable) {
                try {
                    NexoSupabase.client.realtime.removeChannel(channel)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The channel is best-effort cleanup; it must not hide screen cancellation.
                }
            }
        }
    }

    val isDarkSurface = MaterialTheme.colorScheme.background.red < 0.35f
    val circleButtonBg = if (isDarkSurface) Color(0xFF2B2D31) else Color(0xFFE4E6EB)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nexoResponsiveWidth(maxWidth = 1080.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText(
                    "Notifications",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp
                    )
                )
                if (unreadCount > 0L) {
                    Text(
                        if (unreadCount == 1L) "1 unread update" else "$unreadCount unread updates",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF0866FF)
                    )
                }
            }
            if (unreadCount > 0L) {
                NexoTextActionButton(
                    text = "Mark all read",
                    onClick = { markAllRead() }
                )
            }
            var showNotificationSoundPicker by rememberSaveable { mutableStateOf(false) }
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable { showNotificationSoundPicker = true },
                shape = CircleShape,
                color = circleButtonBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = "Choose notification sound",
                        tint = NexoColors.BrandBlue,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            NexoStandaloneSoundPickerDialog(
                visible = showNotificationSoundPicker,
                initialCategory = NexoSoundCategory.NOTIFICATION,
                onDismiss = { showNotificationSoundPicker = false }
            )
            Surface(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenDiscover),
                shape = CircleShape,
                color = circleButtonBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Discover NEXO",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            NexoIconActionButton(
                image = Icons.Default.Refresh,
                contentDescription = "Refresh notifications",
                onClick = { scope.launch { reloadNotifications(preservePosition = lastLoadedNotificationFilterKey == notificationFilterKey) } }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
        ) {
            notificationFilters.forEach { filter ->
                FilterChip(
                    selected = selectedCategory == filter.value,
                    onClick = { selectedCategory = filter.value },
                    label = { Text(filter.label) }
                )
            }
            FilterChip(
                selected = unreadOnly,
                onClick = { unreadOnly = !unreadOnly },
                label = {
                    Text(
                        if (unreadCount > 0L) "Unread ($unreadCount)" else "Unread"
                    )
                }
            )
        }

        if (realtimeMessage != null) {
            Text(
                realtimeMessage!!,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = NexoSpacing.xxs),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
        }

        actionErrorMessage?.let { message ->
            NexoSurfaceCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.xs)
            ) {
                NexoInlineError(
                    message,
                    modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md)
                )
            }
        }

        if (errorMessage != null && notifications.isEmpty() && !isLoading) {
            NexoErrorState(
                message = errorMessage.orEmpty(),
                onRetry = { scope.launch { reloadNotifications(preservePosition = lastLoadedNotificationFilterKey == notificationFilterKey) } },
                modifier = Modifier.fillMaxWidth().padding(NexoSpacing.xl)
            )
        } else if (isLoading && notifications.isEmpty()) {
            Column(modifier = Modifier.fillMaxSize().padding(vertical = NexoSpacing.xs)) {
                repeat(6) { index ->
                    NexoListRowSkeleton(description = "Loading notification row ${index + 1}")
                }
            }
        } else if (notifications.isEmpty()) {
            NexoEmptyState(
                title = "You're all caught up",
                message = "New friend activity, messages and post updates will appear here.",
                icon = Icons.Default.NotificationsNone,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val groupedSections = remember(notifications) {
                groupNotificationsByTimeBucket(notifications)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
            ) {
                groupedSections.forEach { (bucket, bucketItems) ->
                    item(key = "section_${bucket.name}") {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
                        )
                    }
                    items(bucketItems, key = { it.id }) { item ->
                        NotificationCard(
                            item = item,
                            avatarUrl = item.actorId?.let { actorId -> item.actorPhotoPath?.let { path -> actorPhotoUrls["$actorId|$path"] } },
                            friendRequestBusy = friendRequestBusyId == item.id,
                            friendRequestOutcome = friendRequestOutcomes[item.id],
                            onRespondFriendRequest = if (isActionableFriendRequestNotification(item)) {
                                { accept ->
                                    val requestId = item.targetId.orEmpty()
                                    if (requestId.isNotBlank() && friendRequestBusyId == null) {
                                        scope.launch {
                                            friendRequestBusyId = item.id
                                            actionErrorMessage = null
                                            try {
                                                val response = if (accept) {
                                                    ProfileRepository.acceptFriendRequest(requestId)
                                                } else {
                                                    ProfileRepository.rejectFriendRequest(requestId)
                                                }
                                                if (response.success) {
                                                    friendRequestOutcomes = friendRequestOutcomes + (
                                                        item.id to if (accept) "Request confirmed" else "Request deleted"
                                                    )
                                                    if (item.readAt == null) {
                                                        val markResult = markReadPage(item.id)
                                                        if (markResult.success) {
                                                            notifications = notifications.map {
                                                                if (it.id == item.id) it.copy(readAt = Instant.now().toString()) else it
                                                            }
                                                            refreshUnreadCount()
                                                        }
                                                    }
                                                } else {
                                                    actionErrorMessage = "Could not update friend request."
                                                }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (_: Exception) {
                                                actionErrorMessage = "Could not update friend request. Please try again."
                                            } finally {
                                                friendRequestBusyId = null
                                            }
                                        }
                                    }
                                }
                            } else null,
                            onClick = {
                                if (item.readAt == null) {
                                    scope.launch {
                                        actionErrorMessage = null
                                        try {
                                            val result = markReadPage(item.id)
                                            if (result.success) {
                                                notifications = notifications.map {
                                                    if (it.id == item.id) it.copy(readAt = Instant.now().toString()) else it
                                                }
                                                refreshUnreadCount()
                                            } else {
                                                actionErrorMessage = result.error
                                                    ?: "Notification could not be marked as read."
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (_: Exception) {
                                            actionErrorMessage = "Notification could not be marked as read. Please try again."
                                        }
                                    }
                                }
                                onOpenNotification(item)
                            },
                            onToggleRead = { toggleReadState(item) },
                            onDelete = {
                                scope.launch {
                                    actionErrorMessage = null
                                    try {
                                        val result = deleteNotificationPage(item.id)
                                        if (result.success) {
                                            notifications = notifications.filterNot { it.id == item.id }
                                            refreshUnreadCount()
                                        } else {
                                            actionErrorMessage = result.error ?: "This notification could not be deleted."
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        actionErrorMessage = "This notification could not be deleted. Please try again."
                                    }
                                }
                            }
                        )
                    }
                }
                if (loadMoreError != null) {
                    item(key = "notification_page_error") {
                        NexoErrorState(
                            message = loadMoreError.orEmpty(),
                            onRetry = { loadMore() },
                            modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md)
                        )
                    }
                }
                if (hasMore) {
                    item(key = "load_more_notifications") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = NexoSpacing.xs),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isLoadingMore) {
                                NexoInlineProgressIndicator(description = "Loading older notifications", size = 22.dp)
                            } else {
                                NexoTextActionButton(
                                    text = "Load older notifications",
                                    onClick = { loadMore() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: NexoNotificationItem,
    avatarUrl: String?,
    friendRequestBusy: Boolean = false,
    friendRequestOutcome: String? = null,
    onRespondFriendRequest: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit
) {
    val unread = item.readAt == null
    val isDark = MaterialTheme.colorScheme.background.red < 0.35f
    var rowMenuExpanded by remember(item.id) { mutableStateOf(false) }

    val badgeStyle = remember(item.notificationType, item.category) {
        resolveNotificationBadgeStyle(item.notificationType, item.category)
    }
    val icon = when (item.category) {
        "messages" -> Icons.Default.ChatBubbleOutline
        "groups" -> Icons.Default.Groups
        "calls" -> Icons.Default.Call
        "social" -> if (item.notificationType.contains("follow")) Icons.Default.PersonAddAlt else Icons.Default.FavoriteBorder
        else -> Icons.Default.NotificationsNone
    }
    val actor = item.actorName?.takeIf { it.isNotBlank() }
    val compactTime = remember(item.lastEventAt) {
        formatCompactNotificationTime(item.lastEventAt)
    }
    val rowBackground = when {
        unread && isDark -> Color(0xFF17273E)
        unread -> Color(0xFFE7F3FF)
        else -> MaterialTheme.colorScheme.background
    }
    val neutralButtonContainer = if (isDark) Color(0xFF3A3B3C) else Color(0xFFE4E6EB)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                stateDescription = if (unread) "Unread notification" else "Read notification"
            }
            .clickable(
                onClickLabel = "Open notification: ${item.title}",
                role = Role.Button,
                onClick = onClick
            ),
        color = rowBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(60.dp)) {
                    NexoAvatar(
                        imageUrl = avatarUrl,
                        displayName = actor ?: "NEXO",
                        size = 56.dp,
                        fallbackIcon = icon,
                        contentDescription = "Notification sender"
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(25.dp)
                            .clip(CircleShape)
                            .background(rowBackground)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(badgeStyle.backgroundColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = badgeStyle.icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (actor != null) {
                        Text(
                            text = buildNotificationSummaryAnnotatedText(item),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.5.sp,
                                lineHeight = 19.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = item.title,
                            fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.5.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.body.isNotBlank()) {
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (compactTime.isNotBlank()) {
                            Text(
                                text = compactTime,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unread) Color(0xFF0866FF) else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (unread) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                        if (item.priority >= 2) {
                            Text(
                                text = "· Important",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF0866FF),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { rowMenuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Notification options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = rowMenuExpanded,
                        onDismissRequest = { rowMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (unread) "Mark as read" else "Mark as unread") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (unread) Icons.Default.TaskAlt else Icons.Default.NotificationsNone,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                rowMenuExpanded = false
                                onToggleRead()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove this notification") },
                            leadingIcon = {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null)
                            },
                            onClick = {
                                rowMenuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (friendRequestOutcome != null) {
                Text(
                    text = friendRequestOutcome,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF0866FF),
                    modifier = Modifier.padding(start = 72.dp)
                )
            } else if (onRespondFriendRequest != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 72.dp, end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onRespondFriendRequest(true) },
                        enabled = !friendRequestBusy,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0866FF),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        if (friendRequestBusy) {
                            NexoInlineProgressIndicator(description = "Updating friend request", size = 16.dp)
                        } else {
                            Text("Confirm", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Button(
                        onClick = { onRespondFriendRequest(false) },
                        enabled = !friendRequestBusy,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = neutralButtonContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.weight(1f).height(38.dp)
                    ) {
                        Text("Delete", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
