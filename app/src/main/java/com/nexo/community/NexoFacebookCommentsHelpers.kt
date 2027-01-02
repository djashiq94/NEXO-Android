package com.nexo.community

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import java.time.Instant
import java.time.temporal.ChronoUnit

internal val NexoQuickCommentEmojis: List<String> = listOf(
    "❤️", "🙌", "🔥", "👏", "😢", "😍", "😮", "😂"
)

internal val NexoQuickCommentStickers: List<Pair<String, String>> = listOf(
    "👍" to "Thumbs up",
    "❤️" to "Love",
    "😂" to "Haha",
    "🎉" to "Celebrate",
    "🔥" to "Fire",
    "👏" to "Applause",
    "🙏" to "Thanks",
    "🤗" to "Hug"
)

internal fun NexoCommentSortOrder.subtitleDescription(): String = when (this) {
    NexoCommentSortOrder.MOST_RELEVANT ->
        "Show friends' comments and the most engaging comments first. Some comments may be filtered out."
    NexoCommentSortOrder.NEWEST ->
        "Show all comments with the newest comments first."
    NexoCommentSortOrder.ALL_CHRONOLOGICAL ->
        "Show all comments, including potential spam."
}

internal fun formatFacebookCommentAge(
    isoTimestamp: String?,
    now: Instant = Instant.now()
): String {
    if (isoTimestamp.isNullOrBlank()) return "Just now"
    val instant = try {
        Instant.parse(isoTimestamp.trim())
    } catch (_: Exception) {
        return isoTimestamp.replace("T", " ").take(16)
    }
    val seconds = ChronoUnit.SECONDS.between(instant, now).coerceAtLeast(0L)
    return when {
        seconds < 60L -> "Just now"
        seconds < 3600L -> "${seconds / 60L}m"
        seconds < 86400L -> "${seconds / 3600L}h"
        seconds < 604800L -> "${seconds / 86400L}d"
        seconds < 31536000L -> "${seconds / 604800L}w"
        else -> "${seconds / 31536000L}y"
    }
}

internal fun isPureEmojiStickerComment(body: String): Boolean {
    val trimmed = body.trim()
    if (trimmed.isEmpty() || trimmed.length > 16) return false
    var hasEmoji = false
    var i = 0
    while (i < trimmed.length) {
        val cp = trimmed.codePointAt(i)
        val count = Character.charCount(cp)
        val type = Character.getType(cp)
        val isEmojiCodePoint = cp >= 0x1F000 ||
            cp in 0x2600..0x27BF ||
            cp == 0x200D ||
            cp == 0xFE0F ||
            cp in 0x1F3FB..0x1F3FF
        if (Character.isWhitespace(cp)) {
            i += count
            continue
        }
        if (isEmojiCodePoint || type == Character.OTHER_SYMBOL.toInt()) {
            hasEmoji = true
        } else {
            return false
        }
        i += count
    }
    return hasEmoji
}

internal fun buildFacebookCommentBodyAnnotatedString(
    body: String,
    parentAuthorName: String?,
    accentColor: Color
): AnnotatedString {
    val base = buildRichSocialAnnotatedString(body, accentColor)
    val prefixName = parentAuthorName?.trim()?.takeIf { it.length >= 2 } ?: return base
    if (!body.startsWith(prefixName, ignoreCase = false)) return base
    val nextIndex = prefixName.length
    if (nextIndex < body.length && !body[nextIndex].isWhitespace()) return base
    return buildAnnotatedString {
        append(base)
        addStyle(
            style = SpanStyle(
                color = accentColor,
                fontWeight = FontWeight.SemiBold,
                textDecoration = TextDecoration.None
            ),
            start = 0,
            end = nextIndex
        )
    }
}

internal fun reactionEmojiFor(id: String): String = when (id.lowercase()) {
    "like" -> "👍"
    "love" -> "❤️"
    "care" -> "🤗"
    "haha" -> "😂"
    "wow" -> "😮"
    "sad" -> "😢"
    "angry" -> "😡"
    else -> "👍"
}

internal fun reactionBadgeBgColor(id: String): Color = when (id.lowercase()) {
    "like" -> Color(0xFF1877F2)
    "love" -> Color(0xFFF33E58)
    "angry" -> Color(0xFFE9710F)
    else -> Color(0xFFF7B125)
}

internal fun prepareReplyDraftPrefix(
    currentDraft: String,
    targetAuthorName: String
): String {
    val cleanAuthor = targetAuthorName.trim()
    if (cleanAuthor.isEmpty() || cleanAuthor == "NEXO member") return currentDraft
    val trimmed = currentDraft.trimStart()
    if (trimmed.startsWith(cleanAuthor)) return currentDraft
    return if (trimmed.isEmpty()) "$cleanAuthor " else "$cleanAuthor $trimmed"
}

internal fun commentIdsNeedingMeta(comments: List<NexoPostComment>): List<String> =
    comments.map(NexoPostComment::commentId).distinct().take(100)
