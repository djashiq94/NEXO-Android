package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.net.URI
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale

import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.MenuBook

enum class NexoNotificationTimeBucket(val label: String) {
    NEW("New"),
    TODAY("Today"),
    EARLIER("Earlier")
}

private fun parseIsoEpochMs(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return try {
        Instant.parse(raw).toEpochMilli()
    } catch (_: Exception) {
        try {
            OffsetDateTime.parse(raw).toInstant().toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
}

fun formatCompactNotificationTime(
    lastEventAt: String?,
    nowEpochMs: Long = System.currentTimeMillis()
): String {
    val eventMs = parseIsoEpochMs(lastEventAt) ?: return ""
    val elapsed = (nowEpochMs - eventMs).coerceAtLeast(0L)
    return when {
        elapsed < 60_000L -> "Just now"
        elapsed < 3_600_000L -> "${elapsed / 60_000L}m"
        elapsed < 86_400_000L -> "${elapsed / 3_600_000L}h"
        elapsed < 30L * 86_400_000L -> "${elapsed / 86_400_000L}d"
        else -> {
            val months = elapsed / (30L * 86_400_000L)
            if (months < 12L) "${months}mo" else "${months / 12L}y"
        }
    }
}

fun buildNotificationSummaryAnnotatedText(item: NexoNotificationItem): AnnotatedString {
    val actor = item.actorName?.trim()?.takeIf { it.isNotBlank() }
    val rawBody = item.body.trim()
    val bodyText = when {
        item.eventCount > 1 && actor != null ->
            "and ${item.eventCount - 1} others ${rawBody.ifBlank { item.title }}"
        rawBody.isNotBlank() -> rawBody
        else -> item.title
    }
    return buildAnnotatedString {
        if (actor != null) {
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(actor)
            pop()
            if (bodyText.isNotBlank()) {
                append(" ")
                append(bodyText)
            }
        } else {
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(item.title)
            pop()
            if (rawBody.isNotBlank() && !rawBody.equals(item.title, ignoreCase = true)) {
                append(" ")
                append(rawBody)
            }
        }
    }
}

fun classifyNotificationTimeBucket(
    item: NexoNotificationItem,
    nowEpochMs: Long = System.currentTimeMillis()
): NexoNotificationTimeBucket {
    val eventMs = parseIsoEpochMs(item.lastEventAt) ?: parseIsoEpochMs(item.createdAt)
    val ageMs = if (eventMs != null) (nowEpochMs - eventMs).coerceAtLeast(0L) else Long.MAX_VALUE
    return when {
        item.readAt == null || ageMs < 2L * 3_600_000L -> NexoNotificationTimeBucket.NEW
        ageMs < 24L * 3_600_000L -> NexoNotificationTimeBucket.TODAY
        else -> NexoNotificationTimeBucket.EARLIER
    }
}

fun groupNotificationsByTimeBucket(
    items: List<NexoNotificationItem>,
    nowEpochMs: Long = System.currentTimeMillis()
): List<Pair<NexoNotificationTimeBucket, List<NexoNotificationItem>>> {
    if (items.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<NexoNotificationTimeBucket, MutableList<NexoNotificationItem>>()
    NexoNotificationTimeBucket.entries.forEach { grouped[it] = mutableListOf() }
    items.forEach { item ->
        grouped.getValue(classifyNotificationTimeBucket(item, nowEpochMs)).add(item)
    }
    return grouped.entries
        .filter { it.value.isNotEmpty() }
        .map { it.key to it.value.toList() }
}

data class NexoNotificationBadgeStyle(
    val icon: ImageVector,
    val backgroundColor: Color
)

fun resolveNotificationBadgeStyle(
    notificationType: String,
    category: String
): NexoNotificationBadgeStyle {
    val type = notificationType.lowercase(Locale.US)
    val cat = category.lowercase(Locale.US)
    return when {
        type.contains("reel") || type.contains("video") ->
            NexoNotificationBadgeStyle(Icons.Default.PlayArrow, Color(0xFFE11D48))
        type.contains("story") ->
            NexoNotificationBadgeStyle(Icons.Default.MenuBook, Color(0xFF1877F2))
        type.contains("reaction") || type.contains("like") ->
            NexoNotificationBadgeStyle(Icons.Default.ThumbUp, Color(0xFF1877F2))
        type.contains("comment") || type.contains("reply") || type.contains("share") ->
            NexoNotificationBadgeStyle(Icons.Default.ChatBubble, Color(0xFF22C55E))
        type.contains("friend") || type.contains("follow") ->
            NexoNotificationBadgeStyle(Icons.Default.PersonAdd, Color(0xFF1877F2))
        type.contains("page") || type.contains("invitation") ->
            NexoNotificationBadgeStyle(Icons.Default.Flag, Color(0xFFEA580C))
        cat == "messages" || type.contains("message") ->
            NexoNotificationBadgeStyle(Icons.Default.ChatBubble, Color(0xFF8B5CF6))
        cat == "groups" || type.contains("group") || type.contains("event") ->
            NexoNotificationBadgeStyle(Icons.Default.Groups, Color(0xFFF97316))
        cat == "calls" || type.contains("call") ->
            NexoNotificationBadgeStyle(Icons.Default.Call, Color(0xFF0D9488))
        else ->
            NexoNotificationBadgeStyle(Icons.Default.Notifications, Color(0xFF1877F2))
    }
}

fun isActionableFriendRequestNotification(item: NexoNotificationItem): Boolean {
    val type = item.notificationType.lowercase(Locale.US)
    return (type == "friend_request" || type == "friend_request_received") &&
        !item.targetId.isNullOrBlank()
}

enum class NexoCommentSortOrder(val label: String) {
    MOST_RELEVANT("Most relevant"),
    NEWEST("Newest"),
    ALL_CHRONOLOGICAL("All comments")
}

/**
 * Sorts top-level comments according to Facebook's comment sort modes while keeping
 * child replies grouped chronologically right beneath their parent comment.
 */
fun sortPostComments(
    comments: List<NexoPostComment>,
    sortOrder: NexoCommentSortOrder
): List<NexoPostComment> {
    if (comments.size <= 1) return comments
    val byId = comments.associateBy { it.commentId }
    val childrenByParent = mutableMapOf<String, MutableList<NexoPostComment>>()
    val topLevel = mutableListOf<NexoPostComment>()

    comments.forEach { comment ->
        val parentId = comment.parentCommentId
        if (parentId != null && parentId in byId && parentId != comment.commentId) {
            childrenByParent.getOrPut(parentId) { mutableListOf() }.add(comment)
        } else {
            topLevel.add(comment)
        }
    }

    val sortedTop = when (sortOrder) {
        NexoCommentSortOrder.MOST_RELEVANT -> topLevel.sortedWith(
            compareByDescending<NexoPostComment> {
                val replyCount = childrenByParent[it.commentId]?.size ?: 0
                it.reactionCount * 3L + replyCount * 2L
            }.thenByDescending { it.createdAt }
        )
        NexoCommentSortOrder.NEWEST -> topLevel.sortedByDescending { it.createdAt }
        NexoCommentSortOrder.ALL_CHRONOLOGICAL -> topLevel.sortedBy { it.createdAt }
    }

    val result = ArrayList<NexoPostComment>(comments.size)
    sortedTop.forEach { parent ->
        result.add(parent)
        childrenByParent[parent.commentId]
            ?.sortedBy { it.createdAt }
            ?.let { result.addAll(it) }
    }
    return result
}

data class NexoPostLinkPreview(
    val url: String,
    val host: String,
    val displayPath: String
)

private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
private val SOCIAL_TOKEN_REGEX = Regex("""(https?://[^\s<>"]+)|((?:^|(?<=\s))[#@][A-Za-z0-9_]{2,40})""")

fun extractFirstHttpUrl(text: String?): NexoPostLinkPreview? {
    if (text.isNullOrBlank()) return null
    val match = URL_REGEX.find(text) ?: return null
    val cleaned = match.value.trimEnd('.', ',', '!', '?', ')', ']', ';', ':')
    val uri = try {
        URI(cleaned)
    } catch (_: Exception) {
        return null
    }
    val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.lowercase(Locale.US)?.removePrefix("www.")?.takeIf { it.contains('.') } ?: return null
    val path = uri.rawPath.orEmpty().trimEnd('/').take(64)
    return NexoPostLinkPreview(
        url = cleaned,
        host = host,
        displayPath = if (path.isBlank()) host else "$host$path"
    )
}

fun buildRichSocialAnnotatedString(
    text: String,
    accentColor: Color
): AnnotatedString = buildAnnotatedString {
    append(text)
    SOCIAL_TOKEN_REGEX.findAll(text).forEach { match ->
        val raw = match.value
        val isUrl = raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)
        val endIndex = if (isUrl) {
            match.range.first + raw.trimEnd('.', ',', '!', '?', ')', ']', ';', ':').length
        } else {
            match.range.last + 1
        }
        if (endIndex > match.range.first) {
            addStyle(
                style = SpanStyle(
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (isUrl) TextDecoration.Underline else TextDecoration.None
                ),
                start = match.range.first,
                end = endIndex
            )
        }
    }
}

fun buildNexoPostShareUrl(postId: String): String {
    val cleanId = postId.trim()
    return "https://nexo.community/post/$cleanId"
}

/**
 * Facebook-style compact link preview card displayed under posts containing a web link.
 */
@Composable
fun NexoPostLinkPreviewCard(
    preview: NexoPostLinkPreview,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable { onOpenUrl(preview.url) },
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preview.host.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preview.displayPath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = "Open link",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
