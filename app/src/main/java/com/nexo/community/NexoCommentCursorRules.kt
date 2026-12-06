package com.nexo.community

/**
 * The server's threaded-comment cursor is the stable (created_at, comment_id)
 * tuple used by the SQL order: created_at ASC, id ASC.
 */
internal data class NexoCommentCursor(
    val createdAt: String,
    val commentId: String
)

internal fun resolveNexoCommentCursor(
    createdAt: String?,
    commentId: String?
): NexoCommentCursor? {
    require((createdAt == null) == (commentId == null)) {
        "Both comment cursor values must be supplied together."
    }
    if (createdAt == null || commentId == null) return null
    require(createdAt.isNotBlank() && commentId.isNotBlank()) {
        "Comment cursor values cannot be blank."
    }
    return NexoCommentCursor(createdAt, commentId)
}

/**
 * A page that advertises more rows must include a complete next cursor.
 * The final page may still carry its last-row cursor, which is retained when
 * present but is never required for hasMore=false.
 */
internal fun resolveNexoCommentPageCursor(
    hasMore: Boolean,
    nextCreatedAt: String?,
    nextCommentId: String?
): NexoCommentCursor? {
    val cursor = resolveNexoCommentCursor(nextCreatedAt, nextCommentId)
    require(!hasMore || cursor != null) {
        "A comment page with more results must include its next cursor."
    }
    return cursor
}
