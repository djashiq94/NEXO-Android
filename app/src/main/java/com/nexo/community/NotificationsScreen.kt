package com.nexo.community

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
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAddAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.filled.Call
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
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
    onOpenNotification: (NexoNotificationItem) -> Unit
) {
    val scope = rememberCoroutineScope()
    val userId = MessagingRepository.currentUserId()
    val listState = rememberLazyListState()

    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var unreadOnly by remember { mutableStateOf(false) }
    var notifications by remember { mutableStateOf<List<NexoNotificationItem>>(emptyList()) }
    var actorPhotoUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var unreadCount by remember { mutableStateOf(0L) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var realtimeMessage by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(true) }
    var pageOffset by remember { mutableStateOf(0) }
    val pageSize = 30

    suspend fun refreshUnreadCount() {
        val result = NotificationsRepository.unreadCount()
        if (result.success) unreadCount = result.data ?: 0L
    }

    suspend fun loadFirstPage() {
        isLoading = true
        errorMessage = null
        pageOffset = 0
        val result = NotificationsRepository.load(
            category = selectedCategory,
            limit = pageSize,
            offset = 0,
            unreadOnly = unreadOnly
        )
        if (result.success) {
            notifications = result.data.orEmpty()
            pageOffset = notifications.size
            hasMore = notifications.size == pageSize
            refreshUnreadCount()
        } else {
            errorMessage = result.error ?: "Notifications could not be loaded."
        }
        isLoading = false
    }

    LaunchedEffect(userId, selectedCategory, unreadOnly) {
        notifications = emptyList()
        loadFirstPage()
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
                    signed[key] = ProfileRepository.getOtherMemberPhotoSignedUrl(actorId, path)
                } catch (_: Exception) {
                    // Keep the initials/icon fallback when a private photo is unavailable.
                }
            }
        }
        actorPhotoUrls = signed
    }

    // Realtime inserts/updates keep the inbox and unread counter current.
    // A 45-second reconciliation also recovers from missed WebSocket events.
    LaunchedEffect(userId, selectedCategory) {
        if (userId.isNullOrBlank()) return@LaunchedEffect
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
                loadFirstPage()
            }
        }
        try {
            channel.subscribe(blockUntilSubscribed = true)
            NexoDiagnostics.received(realtimeTraceId, "notification_realtime_subscribed", "subscription=active")
            NexoDiagnostics.actionResult(realtimeTraceId, "subscribed")
            realtimeMessage = null
            while (true) {
                delay(45_000)
                loadFirstPage()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NexoDiagnostics.actionResult(realtimeTraceId, "subscription_failed", "fallback_poll_ms=45000")
            NexoDiagnostics.record("notification_realtime_subscription_failed", "Inbox updates will use periodic refresh.", e)
            realtimeMessage = "Live updates are reconnecting. The inbox will refresh periodically."
            while (true) {
                delay(45_000)
                loadFirstPage()
            }
        } finally {
            collector.cancel()
            try {
                NexoSupabase.client.realtime.removeChannel(channel)
            } catch (_: Exception) {
            }
        }
    }

    fun markAllRead() {
        scope.launch {
            val result = NotificationsRepository.markAllRead()
            if (result.success) {
                val now = Instant.now().toString()
                notifications = notifications.map { item ->
                    if (item.readAt == null) item.copy(readAt = now) else item
                }
                unreadCount = 0L
            } else {
                errorMessage = result.error ?: "Notifications could not be marked as read."
            }
        }
    }

    fun toggleReadState(item: NexoNotificationItem) {
        scope.launch {
            val result = if (item.readAt == null) NotificationsRepository.markRead(item.id)
                else NotificationsRepository.markUnread(item.id)
            if (result.success) {
                val newReadAt = if (item.readAt == null) Instant.now().toString() else null
                notifications = notifications.map { current ->
                    if (current.id == item.id) current.copy(readAt = newReadAt) else current
                }.filter { !unreadOnly || it.readAt == null }
                refreshUnreadCount()
            } else {
                errorMessage = result.error ?: "Notification read status could not be changed."
            }
        }
    }

    fun loadMore() {
        if (isLoadingMore || !hasMore) return
        scope.launch {
            isLoadingMore = true
            val result = NotificationsRepository.load(
                category = selectedCategory,
                limit = pageSize,
                offset = pageOffset,
                unreadOnly = unreadOnly
            )
            if (result.success) {
                val page = result.data.orEmpty()
                notifications = notifications + page
                pageOffset += page.size
                hasMore = page.size == pageSize
            } else {
                errorMessage = result.error ?: "More notifications could not be loaded."
            }
            isLoadingMore = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Notifications",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (unreadCount == 1L) "1 unread update" else "$unreadCount unread updates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (unreadCount > 0L) {
                TextButton(onClick = { markAllRead() }) {
                    Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(5.dp))
                    Text("Mark all read")
                }
            }
            IconButton(onClick = { scope.launch { loadFirstPage() } }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh notifications")
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                label = { Text("Unread") }
            )
        }

        if (realtimeMessage != null) {
            Text(
                realtimeMessage!!,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
        }

        if (errorMessage != null && notifications.isEmpty() && !isLoading) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { scope.launch { loadFirstPage() } }) {
                    Text("Try again")
                }
            }
        } else if (isLoading && notifications.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (notifications.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.NotificationsNone,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("You're all caught up", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                Text(
                    "New friend activity, messages and post updates will appear here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 14.dp, end = 14.dp, top = 10.dp, bottom = 24.dp
                )
            ) {
                items(notifications, key = { it.id }) { item ->
                    NotificationCard(
                        item = item,
                        avatarUrl = item.actorId?.let { actorId -> item.actorPhotoPath?.let { path -> actorPhotoUrls["$actorId|$path"] } },
                        onClick = {
                            if (item.readAt == null) {
                                scope.launch {
                                    val result = NotificationsRepository.markRead(item.id)
                                    if (result.success) {
                                        notifications = notifications.map {
                                            if (it.id == item.id) it.copy(readAt = Instant.now().toString()) else it
                                        }
                                        refreshUnreadCount()
                                    }
                                }
                            }
                            onOpenNotification(item)
                        },
                        onToggleRead = { toggleReadState(item) },
                        onDelete = {
                            scope.launch {
                                val result = NotificationsRepository.delete(item.id)
                                if (result.success) {
                                    notifications = notifications.filterNot { it.id == item.id }
                                    refreshUnreadCount()
                                } else {
                                    errorMessage = result.error ?: "This notification could not be deleted."
                                }
                            }
                        }
                    )
                }
                if (hasMore) {
                    item(key = "load_more_notifications") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (isLoadingMore) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            } else {
                                TextButton(onClick = { loadMore() }) { Text("Load older notifications") }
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
    onClick: () -> Unit,
    onToggleRead: () -> Unit,
    onDelete: () -> Unit
) {
    val unread = item.readAt == null
    val icon = when (item.category) {
        "messages" -> Icons.Default.ChatBubbleOutline
        "groups" -> Icons.Default.Groups
        "calls" -> Icons.Default.Call
        "social" -> if (item.notificationType.contains("follow")) Icons.Default.PersonAddAlt else Icons.Default.FavoriteBorder
        else -> Icons.Default.NotificationsNone
    }
    val actor = item.actorName?.takeIf { it.isNotBlank() }
    val description = when {
        item.eventCount > 1 && actor != null -> "$actor and ${item.eventCount - 1} others ${item.body}"
        item.eventCount > 1 -> "${item.eventCount} new updates"
        actor != null && item.body.isNotBlank() -> "$actor ${item.body}"
        else -> item.body
    }
    val relativeTime = remember(item.lastEventAt) {
        try {
            val instant = try {
                Instant.parse(item.lastEventAt)
            } catch (_: Exception) {
                OffsetDateTime.parse(item.lastEventAt).toInstant()
            }
            val elapsed = (System.currentTimeMillis() - instant.toEpochMilli()).coerceAtLeast(0L)
            when {
                elapsed < 60_000 -> "Just now"
                elapsed < 3_600_000 -> "${elapsed / 60_000}m ago"
                elapsed < 86_400_000 -> "${elapsed / 3_600_000}h ago"
                elapsed < 604_800_000 -> "${elapsed / 86_400_000}d ago"
                else -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
                    .withZone(java.time.ZoneId.systemDefault()).format(instant)
            }
        } catch (_: Exception) {
            ""
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (unread) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (unread) 1.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 13.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "Notification sender profile photo",
                    modifier = Modifier.size(42.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Surface(
                    modifier = Modifier.size(42.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        modifier = Modifier.weight(1f, fill = false),
                        fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.priority >= 2) {
                        Spacer(Modifier.size(6.dp))
                        Badge { Text("Important") }
                    }
                }
                if (description.isNotBlank()) {
                    Text(
                        description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    relativeTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (unread) {
                Box(
                    modifier = Modifier.size(8.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            IconButton(onClick = onToggleRead) {
                Icon(
                    if (unread) Icons.Default.TaskAlt else Icons.Default.NotificationsNone,
                    contentDescription = if (unread) "Mark notification as read" else "Mark notification as unread",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.DeleteOutline,
                    contentDescription = "Delete notification",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
