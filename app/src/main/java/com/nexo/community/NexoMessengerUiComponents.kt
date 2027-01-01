package com.nexo.community

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.OffsetDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

enum class NexoBubblePosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

data class NexoBubbleGroupingInput(
    val id: String,
    val senderId: String?,
    val createdAt: String,
    val isDeleted: Boolean = false,
    val isSystem: Boolean = false
)

data class NexoBubbleCorners(
    val topStartDp: Int,
    val topEndDp: Int,
    val bottomEndDp: Int,
    val bottomStartDp: Int
)

private fun parseBubbleEpochSeconds(raw: String): Long? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return runCatching { Instant.parse(trimmed).epochSecond }.getOrElse {
        runCatching { OffsetDateTime.parse(trimmed).toEpochSecond() }.getOrNull()
    }
}

private fun canGroupConsecutiveMessages(
    first: NexoBubbleGroupingInput,
    second: NexoBubbleGroupingInput,
    maxGapSeconds: Long
): Boolean {
    if (first.isDeleted || second.isDeleted || first.isSystem || second.isSystem) return false
    if (first.senderId.isNullOrBlank() || first.senderId != second.senderId) return false
    val firstTs = parseBubbleEpochSeconds(first.createdAt) ?: return false
    val secondTs = parseBubbleEpochSeconds(second.createdAt) ?: return false
    return abs(secondTs - firstTs) <= maxGapSeconds
}

fun computeNexoMessageBubblePositions(
    messages: List<NexoBubbleGroupingInput>,
    maxGapSeconds: Long = 180L
): Map<String, NexoBubblePosition> {
    if (messages.isEmpty()) return emptyMap()
    val result = LinkedHashMap<String, NexoBubblePosition>(messages.size)
    messages.forEachIndexed { index, current ->
        val prev = messages.getOrNull(index - 1)
        val next = messages.getOrNull(index + 1)
        val connectedPrev = prev != null && canGroupConsecutiveMessages(prev, current, maxGapSeconds)
        val connectedNext = next != null && canGroupConsecutiveMessages(current, next, maxGapSeconds)
        result[current.id] = when {
            connectedPrev && connectedNext -> NexoBubblePosition.MIDDLE
            connectedPrev -> NexoBubblePosition.BOTTOM
            connectedNext -> NexoBubblePosition.TOP
            else -> NexoBubblePosition.SINGLE
        }
    }
    return result
}

fun nexoMessageBubbleCorners(
    isMine: Boolean,
    position: NexoBubblePosition
): NexoBubbleCorners {
    val outer = 18
    val inner = 4
    return when (position) {
        NexoBubblePosition.SINGLE -> NexoBubbleCorners(outer, outer, outer, outer)
        NexoBubblePosition.TOP -> if (isMine) {
            NexoBubbleCorners(outer, outer, inner, outer)
        } else {
            NexoBubbleCorners(outer, outer, outer, inner)
        }
        NexoBubblePosition.MIDDLE -> if (isMine) {
            NexoBubbleCorners(outer, inner, inner, outer)
        } else {
            NexoBubbleCorners(inner, outer, outer, inner)
        }
        NexoBubblePosition.BOTTOM -> if (isMine) {
            NexoBubbleCorners(outer, inner, outer, outer)
        } else {
            NexoBubbleCorners(inner, outer, outer, outer)
        }
    }
}

fun nexoMessageBubbleShape(
    isMine: Boolean,
    position: NexoBubblePosition
): RoundedCornerShape {
    val corners = nexoMessageBubbleCorners(isMine, position)
    return RoundedCornerShape(
        topStart = corners.topStartDp.dp,
        topEnd = corners.topEndDp.dp,
        bottomEnd = corners.bottomEndDp.dp,
        bottomStart = corners.bottomStartDp.dp
    )
}

fun findLatestSeenOutgoingMessageId(
    messages: List<NexoBubbleGroupingInput>,
    currentUserId: String?,
    readMessageIds: Set<String>
): String? {
    if (currentUserId.isNullOrBlank() || readMessageIds.isEmpty()) return null
    return messages.lastOrNull { msg ->
        msg.senderId == currentUserId &&
            !msg.isDeleted &&
            !msg.isSystem &&
            msg.id in readMessageIds
    }?.id
}

enum class NexoInboxFilter(val key: String, val label: String) {
    ALL("all", "All"),
    PRIORITY("priority", "Priority"),
    UNREAD("unread", "Unread"),
    GROUPS("groups", "Groups"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromKey(raw: String?, showArchived: Boolean): NexoInboxFilter {
            if (showArchived) return ARCHIVED
            return entries.firstOrNull { it.key == raw } ?: ALL
        }
    }
}

fun filterNexoInboxConversations(
    conversations: List<NexoConversationSummary>,
    filter: NexoInboxFilter,
    priorityConversationIds: Set<String>
): List<NexoConversationSummary> = when (filter) {
    NexoInboxFilter.ALL, NexoInboxFilter.ARCHIVED -> conversations
    NexoInboxFilter.PRIORITY -> conversations.filter { it.conversationId in priorityConversationIds }
    NexoInboxFilter.UNREAD -> conversations.filter { it.unreadCount > 0 }
    NexoInboxFilter.GROUPS -> conversations.filter { it.conversationType != "direct" }
}

/**
 * Messenger-style animated 3-dot bouncing typing indicator bubble.
 */
@Composable
fun NexoMessengerTypingBubble(
    label: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "messenger_typing_dots")
    val dotOffsets = listOf(0, 140, 280).map { delayMs ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -5f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 420,
                    delayMillis = delayMs,
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "typing_dot_$delayMs"
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                dotOffsets.forEach { offsetState ->
                    Box(
                        modifier = Modifier
                            .offset(y = offsetState.value.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f))
                    )
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Messenger-style spring horizontal swipe-to-reply wrapper with animated reply arrow reveal.
 */
@Composable
fun NexoSwipeToReplyContainer(
    enabled: Boolean,
    onReplyTriggered: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { 78.dp.toPx() }
    val triggerThresholdPx = with(density) { 58.dp.toPx() }
    val dragOffset = remember { Animatable(0f) }
    val latestOnReply by rememberUpdatedState(onReplyTriggered)

    LaunchedEffect(enabled) {
        if (!enabled && dragOffset.value != 0f) {
            dragOffset.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var currentDragPx = 0f
                var triggered = false
                detectHorizontalDragGestures(
                    onDragStart = {
                        currentDragPx = 0f
                        triggered = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val nextOffset = (currentDragPx + dragAmount).coerceIn(0f, maxOffsetPx)
                        if (nextOffset > 0f || currentDragPx > 0f) {
                            change.consume()
                            currentDragPx = nextOffset
                            scope.launch { dragOffset.snapTo(nextOffset) }
                        }
                        if (!triggered && currentDragPx >= triggerThresholdPx) {
                            triggered = true
                            latestOnReply()
                        }
                    },
                    onDragEnd = {
                        currentDragPx = 0f
                        triggered = false
                        scope.launch {
                            dragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    },
                    onDragCancel = {
                        currentDragPx = 0f
                        triggered = false
                        scope.launch {
                            dragOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    }
                )
            }
    ) {
        val revealProgress = (dragOffset.value / triggerThresholdPx).coerceIn(0f, 1f)
        if (revealProgress > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(30.dp)
                    .alpha(revealProgress)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Reply,
                    contentDescription = "Reply to message",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Box(
            modifier = Modifier.offset {
                IntOffset(dragOffset.value.roundToInt(), 0)
            }
        ) {
            content()
        }
    }
}

/**
 * Messenger-style 16dp circular mini avatar shown beneath the latest read outgoing message.
 */
@Composable
fun NexoSeenAvatarIndicator(
    avatarUrl: String?,
    displayName: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, end = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Seen by $displayName",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayName.trim().take(1).uppercase().ifBlank { "S" },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

/**
 * Messenger-style horizontal filter bar with live Unread count badge.
 */
@Composable
fun NexoMessengerFilterChipsRow(
    selectedFilter: NexoInboxFilter,
    unreadConversationCount: Int,
    onSelectFilter: (NexoInboxFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = NexoSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
    ) {
        NexoInboxFilter.entries.forEach { filter ->
            val labelText = if (filter == NexoInboxFilter.UNREAD && unreadConversationCount > 0) {
                "${filter.label} ($unreadConversationCount)"
            } else {
                filter.label
            }
            FilterChip(
                selected = selectedFilter == filter,
                onClick = { onSelectFilter(filter) },
                label = { Text(labelText) }
            )
        }
    }
}
