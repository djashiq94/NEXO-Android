package com.nexo.community

import io.github.jan.supabase.SupabaseClient

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.createOrContinueUpload
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.FileOutputStream
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoPost(
    @SerialName("post_id") val postId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "",
    val username: String? = null,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    val content: String,
    val visibility: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("reaction_count") val reactionCount: Long = 0,
    @SerialName("comment_count") val commentCount: Long = 0,
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @SerialName("shared_post_id") val sharedPostId: String? = null,
    @SerialName("shared_author_name") val sharedAuthorName: String? = null,
    @SerialName("shared_content") val sharedContent: String? = null,
    @SerialName("shared_created_at") val sharedCreatedAt: String? = null,
    @SerialName("recommendation_reason") val recommendationReason: String? = null,
    @SerialName("is_suggested") val isSuggested: Boolean = false,
    @kotlinx.serialization.Transient val isPinned: Boolean = false,
    @SerialName("background_style") val backgroundStyle: String? = null,
    @SerialName("feeling_activity") val feelingActivity: String? = null,
    @SerialName("location_name") val locationName: String? = null
)

@Serializable
data class NexoPostReactionResult(
    val reacted: Boolean,
    @SerialName("reaction_count") val reactionCount: Long
)

@Serializable
data class NexoPostCommentReactionResult(
    @SerialName("comment_id") val commentId: String,
    @SerialName("reaction_count") val reactionCount: Long,
    @SerialName("viewer_reaction") val viewerReaction: String?
)

@Serializable
data class NexoCommentDownvoteResult(
    @SerialName("comment_id") val commentId: String,
    @SerialName("viewer_downvoted") val viewerDownvoted: Boolean = false
)

@Serializable
data class NexoCommentSheetExtra(
    @SerialName("comment_id") val commentId: String,
    @SerialName("author_verified") val authorVerified: Boolean = false,
    @SerialName("viewer_following_author") val viewerFollowingAuthor: Boolean = false,
    @SerialName("viewer_downvoted") val viewerDownvoted: Boolean = false,
    @SerialName("top_reactions") val topReactions: List<String> = emptyList()
)

@Serializable
data class NexoCommentSheetMeta(
    @SerialName("post_share_count") val postShareCount: Long = 0,
    @SerialName("post_top_reactions") val postTopReactions: List<String> = emptyList(),
    @SerialName("comment_extras") val commentExtras: List<NexoCommentSheetExtra> = emptyList()
)

@Serializable
data class NexoPostCommentAttachment(
    @SerialName("attachment_id") val attachmentId: String,
    @SerialName("comment_id") val commentId: String,
    @SerialName("post_id") val postId: String,
    @SerialName("media_type") val mediaType: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("storage_bucket") val storageBucket: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Long,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("created_at") val createdAt: String,
    @kotlinx.serialization.Transient val signedUrl: String? = null
)

data class NexoCommentMediaUpload(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray
)

@Serializable
data class NexoPostComment(
    @SerialName("comment_id") val commentId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "",
    val username: String? = null,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("is_own_comment") val isOwnComment: Boolean = false,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    @SerialName("reaction_count") val reactionCount: Long = 0,
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @kotlinx.serialization.Transient val attachments: List<NexoPostCommentAttachment> = emptyList()
)

@Serializable
data class NexoPostCommentCursorRow(
    @SerialName("comment_id") val commentId: String,
    @SerialName("parent_comment_id") val parentCommentId: String? = null,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "",
    val username: String? = null,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    val body: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("is_own_comment") val isOwnComment: Boolean = false,
    @SerialName("page_has_more") val pageHasMore: Boolean = false,
    @SerialName("next_cursor_created_at") val nextCursorCreatedAt: String? = null,
    @SerialName("next_cursor_comment_id") val nextCursorCommentId: String? = null
) {
    fun toComment() = NexoPostComment(
        commentId = commentId,
        parentCommentId = parentCommentId,
        authorId = authorId,
        authorName = authorName,
        username = username,
        profilePhotoUrl = profilePhotoUrl,
        body = body,
        createdAt = createdAt,
        isOwnComment = isOwnComment
    )
}

data class NexoPostCommentPage(
    val comments: List<NexoPostComment>,
    val hasMore: Boolean,
    val nextCursorCreatedAt: String?,
    val nextCursorCommentId: String?
)

@Serializable
data class NexoContentModerationReport(
    @SerialName("report_id") val reportId: String,
    @SerialName("reporter_id") val reporterId: String,
    @SerialName("reported_user_id") val reportedUserId: String,
    @SerialName("post_id") val postId: String? = null,
    @SerialName("attachment_id") val attachmentId: String? = null,
    val reason: String,
    val details: String? = null,
    @SerialName("content_snapshot") val contentSnapshot: String,
    @SerialName("attachment_file_name") val attachmentFileName: String? = null,
    @SerialName("attachment_mime_type") val attachmentMimeType: String? = null,
    val status: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("resolution_note") val resolutionNote: String? = null
)

data class NexoCommentModerationReport(
    @SerialName("report_id") val reportId: String,
    @SerialName("reporter_id") val reporterId: String,
    @SerialName("reported_user_id") val reportedUserId: String,
    @SerialName("post_id") val postId: String?,
    @SerialName("comment_id") val commentId: String,
    val reason: String,
    val details: String? = null,
    @SerialName("content_snapshot") val contentSnapshot: String,
    val status: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("resolution_note") val resolutionNote: String? = null
)


@Serializable
data class NexoPostAttachment(
    @SerialName("attachment_id") val attachmentId: String,
    @SerialName("post_id") val postId: String,
    @SerialName("media_type") val mediaType: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("storage_bucket") val storageBucket: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Long,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("created_at") val createdAt: String,
    @kotlinx.serialization.Transient val signedUrl: String? = null,
    @kotlinx.serialization.Transient val thumbnailSignedUrl: String? = null,
    @kotlinx.serialization.Transient val thumbnailMimeType: String? = null,
    @kotlinx.serialization.Transient val thumbnailWidth: Int? = null,
    @kotlinx.serialization.Transient val thumbnailHeight: Int? = null
)

@Serializable
data class NexoPostAttachmentThumbnailRow(
    @SerialName("attachment_id") val attachmentId: String,
    @SerialName("thumbnail_storage_bucket") val storageBucket: String,
    @SerialName("thumbnail_storage_path") val storagePath: String,
    @SerialName("thumbnail_mime_type") val mimeType: String,
    @SerialName("thumbnail_file_size_bytes") val fileSizeBytes: Long,
    @SerialName("thumbnail_width") val width: Int,
    @SerialName("thumbnail_height") val height: Int
)

/** Merge only URLs created from the visibility-gated thumbnail RPC response. */
internal fun applyNexoPostAttachmentThumbnails(
    attachments: List<NexoPostAttachment>,
    thumbnails: List<NexoPostAttachmentThumbnailRow>,
    signedUrls: Map<String, String>
): List<NexoPostAttachment> {
    val byAttachment = thumbnails.associateBy { it.attachmentId }
    return attachments.map { attachment ->
        val thumbnail = byAttachment[attachment.attachmentId]
        val signedUrl = signedUrls[attachment.attachmentId]
        if (thumbnail == null || signedUrl.isNullOrBlank() ||
            thumbnail.storageBucket != "nexo-post-media" ||
            thumbnail.storagePath.isBlank() ||
            thumbnail.mimeType !in setOf("image/jpeg", "image/png", "image/webp") ||
            thumbnail.fileSizeBytes !in 1..(5L * 1024 * 1024) ||
            thumbnail.width !in 1..4096 || thumbnail.height !in 1..4096
        ) {
            attachment
        } else {
            attachment.copy(
                thumbnailSignedUrl = signedUrl,
                thumbnailMimeType = thumbnail.mimeType,
                thumbnailWidth = thumbnail.width,
                thumbnailHeight = thumbnail.height
            )
        }
    }
}

data class NexoPostsResult(
    val success: Boolean,
    val posts: List<NexoPost> = emptyList(),
    val error: String? = null
)

internal suspend fun runNexoPostsLoad(
    fallbackMessage: String,
    load: suspend () -> List<NexoPost>
): NexoPostsResult {
    return try {
        NexoPostsResult(success = true, posts = load())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        NexoPostsResult(
            success = false,
            error = error.message ?: fallbackMessage
        )
    }
}

data class NexoFeedCursor(
    val score: Double? = null,
    val favoritePriority: Int? = null,
    val feedbackPriority: Int? = null,
    val rankingAsOf: String? = null,
    val createdAt: String,
    val postId: String
) {
    fun isValidFor(scope: String): Boolean {
        if (createdAt.isBlank() || postId.isBlank()) return false
        return if (scope == "all") {
            score != null && favoritePriority != null && favoritePriority in 0..1 &&
                feedbackPriority != null && feedbackPriority in 0..2 &&
                !rankingAsOf.isNullOrBlank()
        } else {
            score == null && favoritePriority == null &&
                feedbackPriority == null && rankingAsOf == null
        }
    }
}

data class NexoFeedCursorPage(
    val posts: List<NexoPost>,
    val hasMore: Boolean,
    val nextCursor: NexoFeedCursor?
)

@Serializable
data class NexoFeedCursorRow(
    @SerialName("post_id") val postId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String = "",
    val username: String? = null,
    @SerialName("profile_photo_url") val profilePhotoUrl: String? = null,
    val content: String,
    val visibility: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("reaction_count") val reactionCount: Long = 0,
    @SerialName("comment_count") val commentCount: Long = 0,
    @SerialName("viewer_reaction") val viewerReaction: String? = null,
    @SerialName("shared_post_id") val sharedPostId: String? = null,
    @SerialName("shared_author_name") val sharedAuthorName: String? = null,
    @SerialName("shared_content") val sharedContent: String? = null,
    @SerialName("shared_created_at") val sharedCreatedAt: String? = null,
    @SerialName("recommendation_reason") val recommendationReason: String? = null,
    @SerialName("is_suggested") val isSuggested: Boolean = false,
    @SerialName("page_has_more") val pageHasMore: Boolean = false,
    @SerialName("next_cursor_score") val nextCursorScore: Double? = null,
    @SerialName("next_cursor_favorite_priority") val nextCursorFavoritePriority: Int? = null,
    @SerialName("next_cursor_feedback_priority") val nextCursorFeedbackPriority: Int? = null,
    @SerialName("next_cursor_ranked_at") val nextCursorRankedAt: String? = null,
    @SerialName("next_cursor_created_at") val nextCursorCreatedAt: String? = null,
    @SerialName("next_cursor_post_id") val nextCursorPostId: String? = null
) {
    fun toPost() = NexoPost(
        postId = postId,
        authorId = authorId,
        authorName = authorName,
        username = username,
        profilePhotoUrl = profilePhotoUrl,
        content = content,
        visibility = visibility,
        createdAt = createdAt,
        reactionCount = reactionCount,
        commentCount = commentCount,
        viewerReaction = viewerReaction,
        sharedPostId = sharedPostId,
        sharedAuthorName = sharedAuthorName,
        sharedContent = sharedContent,
        sharedCreatedAt = sharedCreatedAt,
        recommendationReason = recommendationReason,
        isSuggested = isSuggested
    )
}

internal fun NexoFeedCursorRow.toNextCursor(scope: String): NexoFeedCursor? {
    val cursorCreatedAt = nextCursorCreatedAt ?: return null
    val cursorPostId = nextCursorPostId ?: return null
    return NexoFeedCursor(
        score = nextCursorScore.takeIf { scope == "all" },
        favoritePriority = nextCursorFavoritePriority.takeIf { scope == "all" },
        feedbackPriority = nextCursorFeedbackPriority.takeIf { scope == "all" },
        rankingAsOf = nextCursorRankedAt.takeIf { scope == "all" },
        createdAt = cursorCreatedAt,
        postId = cursorPostId
    )
}

private suspend fun uploadNexoMediaResumable(
    context: android.content.Context,
    bucketName: String,
    storagePath: String,
    mimeType: String,
    bytes: ByteArray,
    tempPrefix: String,
    client: SupabaseClient = NexoSupabase.client
) {
    val tempFile = File.createTempFile(tempPrefix, ".upload", context.cacheDir)
    try {
        FileOutputStream(tempFile).use { output ->
            output.write(bytes)
            output.flush()
        }
        val bucket = client.storage.from(bucketName)
        retryNexoResumableUpload {
            val resumableUpload = bucket.resumable.createOrContinueUpload(storagePath, tempFile) {
                contentType = ContentType.parse(mimeType)
            }
            resumableUpload.startOrResumeUploading()
            resumableUpload.stateFlow.first { it.isDone }
        }
    } finally {
        tempFile.delete()
    }
}

internal suspend fun discardNexoPostDraftAfterFailure(
    postId: String,
    originalFailure: Throwable,
    discardDraft: suspend (String) -> Unit
) {
    withContext(NonCancellable) {
        try {
            discardDraft(postId)
        } catch (cleanupError: Exception) {
            if (cleanupError !== originalFailure) {
                originalFailure.addSuppressed(cleanupError)
            }
        }
    }
}

@kotlinx.serialization.Serializable
private data class NexoPostCustomAudienceRow(
    @kotlinx.serialization.SerialName("viewer_user_id")
    val viewerUserId: String
)

object PostsRepository {

    /**
     * Preserve the existing Result return contracts without swallowing coroutine cancellation.
     */
    private suspend fun <T> postsResult(
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
    private fun requireUserId(): String =
        NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in to use the feed.")

    @Serializable
    private data class NexoPostBackgroundStyleRow(
        @SerialName("post_id") val postId: String,
        @SerialName("background_style") val backgroundStyle: String
    )

    private suspend fun attachBackgroundStyles(posts: List<NexoPost>): List<NexoPost> {
        if (posts.isEmpty()) return posts
        return try {
            val postIds = posts.map { it.postId }.distinct()
            val styles = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_background_styles",
                parameters = buildJsonObject {
                    put("p_post_ids", JsonArray(postIds.map { JsonPrimitive(it) }))
                }
            ).decodeList<NexoPostBackgroundStyleRow>()
                .associate { it.postId to it.backgroundStyle }
            posts.map { post -> post.copy(backgroundStyle = styles[post.postId]) }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Background styling is optional presentation metadata; never fail
            // a feed/profile request if the metadata lookup is temporarily down.
            posts
        }
    }

    @Serializable
    private data class NexoPostMetaRow(
        @SerialName("post_id") val postId: String,
        @SerialName("feeling_activity") val feelingActivity: String? = null,
        @SerialName("location_name") val locationName: String? = null
    )

    private suspend fun attachPostMetadata(posts: List<NexoPost>): List<NexoPost> {
        if (posts.isEmpty()) return posts
        return try {
            val postIds = posts.map { it.postId }.distinct()
            val metaByPostId = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_meta",
                parameters = buildJsonObject {
                    put("p_post_ids", JsonArray(postIds.map { JsonPrimitive(it) }))
                }
            ).decodeList<NexoPostMetaRow>().associateBy(NexoPostMetaRow::postId)
            if (metaByPostId.isEmpty()) return posts
            posts.map { post ->
                val meta = metaByPostId[post.postId]
                if (meta != null) {
                    post.copy(
                        feelingActivity = meta.feelingActivity,
                        locationName = meta.locationName
                    )
                } else {
                    post
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Feeling/location metadata is optional presentation data; never fail
            // a feed or profile load if metadata lookup is temporarily unavailable.
            posts
        }
    }

    private suspend fun hydratePostPresentation(posts: List<NexoPost>): List<NexoPost> =
        attachPostMetadata(attachBackgroundStyles(posts))

    suspend fun setPostMeta(
        postId: String,
        feelingActivity: String?,
        locationName: String?
    ): Result<Boolean> = postsResult {
        requireUserId()
        require(postId.isNotBlank()) { "Choose a post." }
        val cleanFeeling = sanitizeNexoFeeling(feelingActivity)
        val cleanLocation = sanitizeNexoLocation(locationName)
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_posts_set_meta",
            parameters = buildJsonObject {
                put("p_post_id", postId)
                if (cleanFeeling != null) put("p_feeling_activity", cleanFeeling)
                if (cleanLocation != null) put("p_location_name", cleanLocation)
            }
        ).decodeAs<Boolean>()
    }

    private suspend fun applyPostMetaBestEffort(
        postId: String,
        feelingActivity: String?,
        locationName: String?
    ) {
        val cleanFeeling = sanitizeNexoFeeling(feelingActivity)
        val cleanLocation = sanitizeNexoLocation(locationName)
        if (cleanFeeling == null && cleanLocation == null) return
        val result = setPostMeta(postId, cleanFeeling, cleanLocation)
        if (result.isFailure) {
            NexoDiagnostics.record(
                "post_meta_save_failed",
                "postId=$postId",
                result.exceptionOrNull()
            )
        }
    }

    @Serializable
    data class FavoriteMemberRow(@SerialName("member_id") val memberId: String)

    suspend fun loadFavoriteMembers(): Result<Set<String>> = postsResult {
        requireUserId()
        NexoSupabase.client.postgrest.rpc("nexo_feed_get_favorites")
            .decodeList<FavoriteMemberRow>().map { it.memberId }.toSet()
    }

    suspend fun resetFeedPreferences(): Result<Boolean> = postsResult {
        requireUserId()
        NexoSupabase.client.postgrest.rpc("nexo_feed_reset_preferences").decodeAs<Boolean>()
    }

    suspend fun toggleFavoriteMember(memberId: String): Result<Boolean> = postsResult {
        requireUserId()
        require(memberId.isNotBlank())
        NexoSupabase.client.postgrest.rpc(
            "nexo_feed_toggle_favorite",
            buildJsonObject { put("p_member_id", memberId) }
        ).decodeAs<Boolean>()
    }

    suspend fun setFeedPostFeedback(postId: String, action: String): Result<Boolean> = postsResult {
        requireUserId()
        require(action in setOf("hide", "show_more", "show_less"))
        NexoSupabase.client.postgrest.rpc(
            "nexo_feed_set_post_feedback",
            buildJsonObject { put("p_post_id", postId); put("p_action", action) }
        ).decodeAs<Boolean>()
    }

    suspend fun snoozeFeedMember(memberId: String, days: Int = 30): Result<Boolean> = postsResult {
        requireUserId()
        require(days in 1..30)
        NexoSupabase.client.postgrest.rpc(
            "nexo_feed_snooze_member",
            buildJsonObject { put("p_member_id", memberId); put("p_days", days) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadMemberPosts(
        memberUserId: String,
        limit: Int = 20,
        offset: Int = 0
    ): NexoPostsResult {
        return runNexoPostsLoad("Unable to load this profile's posts.") {
            requireUserId()
            require(memberUserId.isNotBlank()) { "Member ID is required." }
            val posts = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_member_profile",
                parameters = buildJsonObject {
                    put("p_member_user_id", memberUserId)
                    put("p_limit", limit.coerceIn(1, 50))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            ).decodeList<NexoPost>()
            hydratePostPresentation(posts)
        }
    }

    suspend fun loadFeedCursor(
        scope: String = "all",
        limit: Int = 30,
        cursor: NexoFeedCursor? = null
    ): Result<NexoFeedCursorPage> {
        return try {
        requireUserId()
        require(scope in setOf("all", "latest", "friends", "following", "favorites")) {
            "Choose a valid feed."
        }
        require(limit in 1..50) { "Choose a valid feed page size." }
        if (cursor != null) {
            require(cursor.isValidFor(scope)) {
                if (scope == "all") {
                    "The recommended feed cursor is incomplete or invalid."
                } else {
                    "This feed scope expects a timestamp and post ID cursor only."
                }
            }
        }

        val rows = NexoSupabase.client.postgrest.rpc(
            function = "nexo_posts_get_feed_cursor",
            parameters = buildJsonObject {
                put("p_scope", scope)
                put("p_limit", limit)
                if (cursor != null) {
                    put("p_after_created_at", cursor.createdAt)
                    put("p_after_post_id", cursor.postId)
                    cursor.rankingAsOf?.let { put("p_ranking_as_of", it) }
                    cursor.score?.let { put("p_after_score", it) }
                    cursor.favoritePriority?.let { put("p_after_favorite_priority", it) }
                    cursor.feedbackPriority?.let { put("p_after_feedback_priority", it) }
                }
            }
        ).decodeList<NexoFeedCursorRow>()

        val nextCursor = rows.firstOrNull()?.toNextCursor(scope)
        val hydratedPosts = hydratePostPresentation(rows.map(NexoFeedCursorRow::toPost))
        Result.success(
            NexoFeedCursorPage(
                posts = hydratedPosts,
                hasMore = rows.firstOrNull()?.pageHasMore ?: false,
                nextCursor = nextCursor
            )
        )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    suspend fun loadFeed(
        scope: String = "all",
        limit: Int = 30,
        offset: Int = 0
    ): NexoPostsResult {
        return runNexoPostsLoad("Unable to load the feed.") {
            requireUserId()
            require(scope in setOf("all", "latest", "friends", "following", "favorites")) { "Choose a valid feed." }
            val function = when (scope) {
                "all" -> "nexo_posts_get_feed_recommended"
                "favorites" -> "nexo_posts_get_feed_favorites"
                else -> "nexo_posts_get_feed_scoped"
            }
            val posts = NexoSupabase.client.postgrest.rpc(
                function = function,
                parameters = buildJsonObject {
                    put("p_limit", limit.coerceIn(1, 50))
                    put("p_offset", offset.coerceIn(0, 10000))
                    if (scope == "friends" || scope == "following" || scope == "latest")
                        put("p_scope", if (scope == "latest") "all" else scope)
                }
            ).decodeList<NexoPost>()
            hydratePostPresentation(posts)
        }
    }

    /**
     * Returns post media only after the server checks the member profile
     * audience and each post audience. Storage URLs are signed after that RPC.
     */
    suspend fun loadMemberMedia(
        memberUserId: String,
        limit: Int = 60,
        offset: Int = 0
    ): Result<List<NexoPostAttachment>> {
        return postsResult {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
            require(memberUserId.isNotBlank()) { "Member ID is required." }
            val attachments = client.postgrest.rpc(
                function = "nexo_posts_get_member_media",
                parameters = buildJsonObject {
                    put("p_member_user_id", memberUserId)
                    put("p_limit", limit.coerceIn(1, 60))
                    put("p_offset", offset.coerceIn(0, 10000))
                }
            ).decodeList<NexoPostAttachment>()
            attachments.map { attachment ->
                require(attachment.storageBucket == "nexo-post-media") {
                    "Invalid profile media storage location."
                }
                val signedUrl = client.storage
                    .from(attachment.storageBucket)
                    .createSignedUrl(attachment.storagePath, expiresIn = 60.minutes)
                attachment.copy(signedUrl = signedUrl)
            }.also {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
            }
        }
    }

    suspend fun loadNotificationPost(postId: String): Result<NexoPost?> {
        return postsResult {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_by_id",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeList<NexoPost>().firstOrNull()?.let { post ->
                hydratePostPresentation(listOf(post)).firstOrNull()
            }
        }
    }

    suspend fun createPost(
        content: String,
        visibility: String,
        feelingActivity: String? = null,
        locationName: String? = null
    ): Result<Unit> {
        return postsResult {
            requireUserId()
            require(content.trim().isNotEmpty()) { "Write something before posting." }
            require(content.trim().length <= 5000) { "Posts can contain up to 5,000 characters." }
            val postId = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create",
                parameters = buildJsonObject {
                    put("p_content", content.trim())
                    put("p_visibility", visibility)
                }
            ).decodeAs<String>()
            applyPostMetaBestEffort(postId, feelingActivity, locationName)
            Unit
        }
    }

    suspend fun createPostCustom(
        content: String,
        viewerUserIds: Set<String>,
        feelingActivity: String? = null,
        locationName: String? = null
    ): Result<Unit> {
        return postsResult {
            requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty()) { "Write something before posting." }
            require(cleanContent.length <= 5000) { "Posts can contain up to 5,000 characters." }
            require(viewerUserIds.size in 1..500 && viewerUserIds.none(String::isBlank)) {
                "Choose between 1 and 500 friends for your custom audience."
            }
            val postId = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create_custom",
                parameters = buildJsonObject {
                    put("p_content", cleanContent)
                    put("p_viewer_user_ids", JsonArray(viewerUserIds.map(::JsonPrimitive)))
                }
            ).decodeAs<String>()
            applyPostMetaBestEffort(postId, feelingActivity, locationName)
            Unit
        }
    }

    suspend fun createPostWithBackgroundCustom(
        content: String,
        backgroundStyle: String,
        viewerUserIds: Set<String>,
        feelingActivity: String? = null,
        locationName: String? = null
    ): Result<Unit> {
        return postsResult {
            requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty() && cleanContent.length <= 280) {
                "Background posts must contain between 1 and 280 characters."
            }
            require(backgroundStyle in NexoPostBackgroundStyles.ids) {
                "Choose a valid post background."
            }
            require(viewerUserIds.size in 1..500 && viewerUserIds.none(String::isBlank)) {
                "Choose between 1 and 500 friends for your custom audience."
            }
            val postId = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create_with_background_custom",
                parameters = buildJsonObject {
                    put("p_content", cleanContent)
                    put("p_background_style", backgroundStyle)
                    put("p_viewer_user_ids", JsonArray(viewerUserIds.map(::JsonPrimitive)))
                }
            ).decodeAs<String>()
            applyPostMetaBestEffort(postId, feelingActivity, locationName)
            Unit
        }
    }

    suspend fun setPostCustomAudience(postId: String, viewerUserIds: Set<String>): Result<Boolean> {
        return postsResult {
            requireUserId()
            require(postId.isNotBlank()) { "Choose a post." }
            require(viewerUserIds.size in 1..500 && viewerUserIds.none(String::isBlank)) {
                "Choose between 1 and 500 friends for your custom audience."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_set_custom_audience",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_viewer_user_ids", JsonArray(viewerUserIds.map(::JsonPrimitive)))
                }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun updatePostCustom(
        postId: String,
        content: String,
        viewerUserIds: Set<String>
    ): Result<Boolean> {
        return postsResult {
            requireUserId()
            require(postId.isNotBlank()) { "Choose a post." }
            require(content.trim().length <= 5000) { "Posts can contain up to 5,000 characters." }
            require(viewerUserIds.size in 1..500 && viewerUserIds.none(String::isBlank)) {
                "Choose between 1 and 500 friends for your custom audience."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_update_custom",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_content", content.trim())
                    put("p_viewer_user_ids", JsonArray(viewerUserIds.map { JsonPrimitive(it) }))
                }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun loadPostCustomAudience(postId: String): Result<Set<String>> {
        return postsResult {
            requireUserId()
            require(postId.isNotBlank()) { "Choose a post." }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_custom_audience",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeAs<List<NexoPostCustomAudienceRow>>().map { it.viewerUserId }.toSet()
        }
    }

    suspend fun createPostWithBackground(
        content: String,
        visibility: String,
        backgroundStyle: String,
        feelingActivity: String? = null,
        locationName: String? = null
    ): Result<Unit> {
        return postsResult {
            requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty()) { "Write something before posting." }
            require(cleanContent.length <= 280) { "Background posts can contain up to 280 characters." }
            require(visibility in setOf("public", "friends", "followers", "only_me")) {
                "Invalid post visibility."
            }
            require(backgroundStyle in NexoPostBackgroundStyles.ids) {
                "Choose a valid post background."
            }
            val postId = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create_with_background",
                parameters = buildJsonObject {
                    put("p_content", cleanContent)
                    put("p_visibility", visibility)
                    put("p_background_style", backgroundStyle)
                }
            ).decodeAs<String>()
            applyPostMetaBestEffort(postId, feelingActivity, locationName)
            Unit
        }
    }

    suspend fun createRepost(
        postId: String,
        commentary: String,
        visibility: String
    ): Result<String> {
        return postsResult {
            requireUserId()
            require(postId.isNotBlank()) { "Choose a post to share." }
            require(commentary.length <= 5000) { "Commentary can contain up to 5,000 characters." }
            require(visibility in setOf("public", "friends", "followers", "only_me")) {
                "Choose a valid audience."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create_repost",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_comment", commentary.trim())
                    put("p_visibility", visibility)
                }
            ).decodeAs<String>()
        }
    }

    suspend fun toggleReaction(
        postId: String,
        reaction: String
    ): Result<NexoPostReactionResult> {
        return postsResult {
            requireUserId()
            require(reaction in setOf("like", "love", "care", "haha", "wow", "sad", "angry")) {
                "Choose a supported reaction."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_toggle_reaction",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_reaction", reaction)
                }
            ).decodeList<NexoPostReactionResult>().single()
        }
    }

    suspend fun toggleLike(postId: String): Result<NexoPostReactionResult> =
        toggleReaction(postId, "like")

    suspend fun addComment(postId: String, body: String): Result<Unit> {
        return postsResult {
            requireUserId()
            require(body.trim().isNotEmpty()) { "Write a comment first." }
            require(body.trim().length <= 2000) { "Comments can contain up to 2,000 characters." }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_add_comment",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_body", body.trim())
                }
            ).decodeAs<String>()
            Unit
        }
    }


    suspend fun addCommentReply(postId: String, parentCommentId: String, body: String): Result<Unit> {
        return postsResult {
            requireUserId()
            require(body.trim().isNotEmpty()) { "Write a reply first." }
            require(body.trim().length <= 2000) { "Replies can contain up to 2,000 characters." }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_add_comment_reply",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_parent_comment_id", parentCommentId)
                    put("p_body", body.trim())
                }
            ).decodeAs<String>()
            Unit
        }
    }

    private suspend fun rollbackCommentMediaUpload(
        commentId: String?,
        storagePaths: List<String>,
        client: SupabaseClient
    ) {
        withContext(NonCancellable) {
            storagePaths.forEach { path ->
                try {
                    client.storage.from("nexo-comment-media").delete(path)
                } catch (_: Exception) {
                    // Retain the original upload/registration error; the cleanup worker handles registered leftovers.
                }
            }
            commentId?.let { id ->
                try {
                    client.postgrest.rpc(
                        function = "nexo_posts_delete_comment",
                        parameters = buildJsonObject { put("p_comment_id", id) }
                    ).decodeAs<Boolean>()
                } catch (_: Exception) {
                    // Preserve the original failure if comment rollback is temporarily unavailable.
                }
            }
        }
    }

    suspend fun addCommentWithMedia(
        context: android.content.Context,
        postId: String,
        body: String,
        parentCommentId: String?,
        media: List<NexoCommentMediaUpload>
    ): Result<Unit> {
        var commentId: String? = null
        val uploadedPaths = mutableListOf<String>()
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: return Result.failure(
            IllegalStateException("Please sign in again.")
        )
        return try {
            val cleanBody = body.trim()
            require(cleanBody.isNotEmpty()) { "Write a comment before attaching media." }
            require(cleanBody.length <= 2000) { "Comments can contain up to 2,000 characters." }
            require(NexoCommentMediaRules.isValidSelection(media.map { it.bytes.size })) {
                "Choose up to four files with a combined size of 25 MB or less."
            }
            media.forEach { item ->
                require(NexoCommentMediaRules.isSupportedMimeType(item.mimeType)) {
                    "Choose a JPG, PNG, WebP, GIF or MP4 file."
                }
                require(NexoMediaFileRules.hasValidSignature(
                    item.mimeType,
                    item.bytes.copyOfRange(0, minOf(item.bytes.size, 12))
                )) {
                    "The selected comment media does not match its file type."
                }
            }

            val createdCommentId = if (parentCommentId == null) {
                client.postgrest.rpc(
                    function = "nexo_posts_add_comment",
                    parameters = buildJsonObject {
                        put("p_post_id", postId)
                        put("p_body", cleanBody)
                    }
                ).decodeAs<String>()
            } else {
                client.postgrest.rpc(
                    function = "nexo_posts_add_comment_reply",
                    parameters = buildJsonObject {
                        put("p_post_id", postId)
                        put("p_parent_comment_id", parentCommentId)
                        put("p_body", cleanBody)
                    }
                ).decodeAs<String>()
            }
            commentId = createdCommentId
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }

            media.forEachIndexed { index, item ->
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
                val safeName = item.fileName
                    .substringAfterLast('/')
                    .substringAfterLast('\\')
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .take(120)
                    .ifBlank { "comment-media" }
                val storagePath = "$userId/$postId/$createdCommentId/${UUID.randomUUID()}_$safeName"
                uploadedPaths += storagePath

                uploadNexoMediaResumable(
                    context = context,
                    bucketName = "nexo-comment-media",
                    storagePath = storagePath,
                    mimeType = item.mimeType,
                    bytes = item.bytes,
                    tempPrefix = "nexo_comment_",
                    client = client
                )
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
                client.postgrest.rpc(
                    function = "nexo_posts_register_comment_attachment",
                    parameters = buildJsonObject {
                        put("p_comment_id", createdCommentId)
                        put("p_storage_path", storagePath)
                        put("p_file_name", safeName)
                        put("p_mime_type", item.mimeType)
                        put("p_file_size_bytes", item.bytes.size.toLong())
                        put("p_sort_order", index)
                    }
                ).decodeAs<String>()
            }
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            rollbackCommentMediaUpload(commentId, uploadedPaths, client)
            throw cancelled
        } catch (exception: Exception) {
            rollbackCommentMediaUpload(commentId, uploadedPaths, client)
            Result.failure(exception)
        }
    }

    suspend fun updateComment(commentId: String, body: String): Result<Boolean> {
        return postsResult {
            requireUserId()
            require(body.trim().isNotEmpty()) { "Write a comment first." }
            require(body.trim().length <= 2000) { "Comments can contain up to 2,000 characters." }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_update_comment",
                parameters = buildJsonObject {
                    put("p_comment_id", commentId)
                    put("p_body", body.trim())
                }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun deleteComment(commentId: String): Result<Boolean> {
        return postsResult {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_delete_comment",
                parameters = buildJsonObject { put("p_comment_id", commentId) }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun toggleCommentReaction(
        commentId: String,
        reaction: String
    ): Result<NexoPostCommentReactionResult> {
        return try {
            requireUserId()
            require(reaction in NexoCommentReactions.ids) { "Choose a supported comment reaction." }
            val result = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_toggle_comment_reaction",
                parameters = buildJsonObject {
                    put("p_comment_id", commentId)
                    put("p_reaction", reaction)
                }
            ).decodeList<NexoPostCommentReactionResult>().singleOrNull()
                ?: throw IllegalStateException("The comment reaction could not be confirmed.")
            Result.success(result)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            Result.failure(exception)
        }
    }

    suspend fun toggleCommentDownvote(
        commentId: String
    ): Result<NexoCommentDownvoteResult> = try {
        requireUserId()
        val result = NexoSupabase.client.postgrest.rpc(
            function = "nexo_posts_toggle_comment_downvote",
            parameters = buildJsonObject {
                put("p_comment_id", commentId)
            }
        ).decodeList<NexoCommentDownvoteResult>().singleOrNull()
            ?: NexoCommentDownvoteResult(commentId = commentId, viewerDownvoted = false)
        Result.success(result)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        Result.failure(exception)
    }

    suspend fun loadCommentSheetMeta(
        postId: String,
        commentIds: List<String>
    ): Result<NexoCommentSheetMeta> = try {
        requireUserId()
        val meta = NexoSupabase.client.postgrest.rpc(
            function = "nexo_posts_get_comment_sheet_meta",
            parameters = buildJsonObject {
                put("p_post_id", postId)
                put("p_comment_ids", JsonArray(commentIds.distinct().map { JsonPrimitive(it) }))
            }
        ).decodeAs<NexoCommentSheetMeta>()
        Result.success(meta)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        Result.failure(exception)
    }

    suspend fun loadComments(postId: String, limit: Int = 50, offset: Int = 0): Result<List<NexoPostComment>> {
        return postsResult {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
            val comments = client.postgrest.rpc(
                function = "nexo_posts_get_comments_threaded",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            ).decodeList<NexoPostComment>()
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            hydrateCommentPresentation(comments, client, accountSlotId, userId)
        }
    }

    suspend fun loadCommentPage(
        postId: String,
        afterCreatedAt: String? = null,
        afterCommentId: String? = null,
        limit: Int = 20
    ): Result<NexoPostCommentPage> {
        return postsResult {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
            val afterCursor = resolveNexoCommentCursor(afterCreatedAt, afterCommentId)
            val rows = client.postgrest.rpc(
                function = "nexo_posts_get_comments_threaded_cursor",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_limit", limit.coerceIn(1, 50))
                    afterCursor?.let { cursor ->
                        put("p_after_created_at", cursor.createdAt)
                        put("p_after_comment_id", cursor.commentId)
                    }
                }
            ).decodeList<NexoPostCommentCursorRow>()
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            if (rows.isEmpty()) {
                return@postsResult NexoPostCommentPage(
                    comments = emptyList(),
                    hasMore = false,
                    nextCursorCreatedAt = null,
                    nextCursorCommentId = null
                )
            }
            val firstRow = rows.first()
            val nextCursor = resolveNexoCommentPageCursor(
                hasMore = firstRow.pageHasMore,
                nextCreatedAt = firstRow.nextCursorCreatedAt,
                nextCommentId = firstRow.nextCursorCommentId
            )
            NexoPostCommentPage(
                comments = hydrateCommentPresentation(
                    rows.map(NexoPostCommentCursorRow::toComment),
                    client,
                    accountSlotId,
                    userId
                ),
                hasMore = firstRow.pageHasMore,
                nextCursorCreatedAt = nextCursor?.createdAt,
                nextCursorCommentId = nextCursor?.commentId
            )
        }
    }

    private suspend fun hydrateCommentPresentation(
        comments: List<NexoPostComment>,
        client: io.github.jan.supabase.SupabaseClient,
        accountSlotId: String,
        userId: String
    ): List<NexoPostComment> {
        if (comments.isEmpty()) return comments

        val commentIds = comments.map { it.commentId }
        val summaries = try {
            client.postgrest.rpc(
                function = "nexo_posts_get_comment_reaction_summaries",
                parameters = buildJsonObject {
                    put("p_comment_ids", JsonArray(commentIds.map { JsonPrimitive(it) }))
                }
            ).decodeList<NexoPostCommentReactionResult>()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        val byCommentId = summaries.associateBy(NexoPostCommentReactionResult::commentId)
        val hydratedComments = comments.map { comment ->
            byCommentId[comment.commentId]?.let { summary ->
                comment.copy(
                    reactionCount = summary.reactionCount,
                    viewerReaction = summary.viewerReaction
                )
            } ?: comment
        }

        val attachments = try {
            client.postgrest.rpc(
                function = "nexo_posts_get_comment_attachments",
                parameters = buildJsonObject {
                    put("p_comment_ids", JsonArray(commentIds.map { JsonPrimitive(it) }))
                }
            ).decodeList<NexoPostCommentAttachment>()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        val byCommentAttachments = attachments.groupBy(NexoPostCommentAttachment::commentId)
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        return hydratedComments.map { comment ->
            val signedAttachments = byCommentAttachments[comment.commentId].orEmpty().map { attachment ->
                if (attachment.storageBucket != "nexo-comment-media") {
                    attachment.copy(signedUrl = null)
                } else {
                    val signed = try {
                        client.storage
                            .from(attachment.storageBucket)
                            .createSignedUrl(attachment.storagePath, expiresIn = 60.minutes)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        null
                    }
                    attachment.copy(signedUrl = signed)
                }
            }
            comment.copy(attachments = signedAttachments)
        }.also {
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
        }
    }

    suspend fun submitCommentReport(
        commentId: String,
        reason: String,
        details: String
    ): Result<String> = postsResult {
        requireUserId()
        require(reason in setOf("spam", "harassment", "hate", "violence", "sexual_content", "scam", "misinformation", "other")) {
            "Choose a valid report reason."
        }
        require(details.length <= 1000) { "Report details can contain up to 1,000 characters." }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_content_submit_comment_report",
            parameters = buildJsonObject {
                put("p_comment_id", commentId)
                put("p_reason", reason)
                put("p_details", details)
            }
        ).decodeAs<String>()
    }

    suspend fun withdrawCommentReport(reportId: String): Result<Boolean> = postsResult {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_content_withdraw_own_comment_report",
            parameters = buildJsonObject { put("p_report_id", reportId) }
        ).decodeAs<Boolean>()
    }

    suspend fun isCurrentUserPlatformAdmin(): Result<Boolean> = postsResult {
        requireUserId()
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_moderation_is_platform_admin"
        ).decodeAs<Boolean>()
    }

    suspend fun loadContentModerationReports(
        status: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): Result<List<NexoContentModerationReport>> = postsResult {
        requireUserId()
        require(status == null || status in setOf("pending", "reviewing", "resolved", "dismissed")) {
            "Invalid moderation status."
        }
        require(limit in 1..100 && offset in 0..10000) {
            "Invalid moderation page."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_moderation_get_content_reports",
            parameters = buildJsonObject {
                if (status != null) put("p_status", status)
                put("p_limit", limit)
                put("p_offset", offset)
            }
        ).decodeList<NexoContentModerationReport>()
    }

    suspend fun reviewContentModerationReport(
        reportId: String,
        newStatus: String,
        resolutionNote: String
    ): Result<Boolean> = postsResult {
        requireUserId()
        require(newStatus in setOf("reviewing", "resolved", "dismissed")) {
            "Choose a valid moderation action."
        }
        require(resolutionNote.length <= 2000) {
            "Resolution note can contain up to 2,000 characters."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_moderation_review_content_report",
            parameters = buildJsonObject {
                put("p_report_id", reportId)
                put("p_new_status", newStatus)
                put("p_resolution_note", resolutionNote)
            }
        ).decodeAs<Boolean>()
    }

    suspend fun loadCommentModerationReports(
        status: String? = null,
        limit: Int = 50,
        offset: Int = 0
    ): Result<List<NexoCommentModerationReport>> = postsResult {
        requireUserId()
        require(status == null || status in setOf("pending", "reviewing", "resolved", "dismissed")) {
            "Invalid moderation status."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_moderation_get_comment_reports",
            parameters = buildJsonObject {
                if (status != null) put("p_status", status)
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoCommentModerationReport>()
    }

    suspend fun reviewCommentModerationReport(
        reportId: String,
        newStatus: String,
        resolutionNote: String
    ): Result<Boolean> = postsResult {
        requireUserId()
        require(newStatus in setOf("reviewing", "resolved", "dismissed")) {
            "Choose a valid moderation action."
        }
        require(resolutionNote.length <= 1000) {
            "Resolution note can contain up to 1,000 characters."
        }
        NexoSupabase.client.postgrest.rpc(
            function = "nexo_moderation_review_content_report",
            parameters = buildJsonObject {
                put("p_report_id", reportId)
                put("p_new_status", newStatus)
                put("p_resolution_note", resolutionNote)
            }
        ).decodeAs<Boolean>()
    }

    suspend fun updatePost(postId: String, content: String, visibility: String): Result<Boolean> {
        return postsResult {
            requireUserId()
            require(content.trim().length <= 5000) { "Posts can contain up to 5,000 characters." }
            require(visibility in setOf("public", "friends", "followers", "only_me")) {
                "Invalid post visibility."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_update",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_content", content.trim())
                    put("p_visibility", visibility)
                }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun deletePost(postId: String): Result<Boolean> {
        return postsResult {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_delete",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeAs<Boolean>()
        }
    }


    suspend fun createPostDraft(content: String, visibility: String): Result<String> {
        return postsResult {
            requireUserId()
            require(content.trim().length <= 5000) { "Posts can contain up to 5,000 characters." }
            require(visibility in setOf("public", "friends", "followers", "only_me")) {
                "Invalid post visibility."
            }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create_draft",
                parameters = buildJsonObject {
                    put("p_content", content.trim())
                    put("p_visibility", visibility)
                }
            ).decodeAs<String>()
        }
    }

    suspend fun uploadPostAttachment(
        context: android.content.Context,
        postId: String,
        originalFileName: String,
        mimeType: String,
        bytes: ByteArray,
        sortOrder: Int
    ): Result<String> {
        return postsResult {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
            require(mimeType in setOf("image/jpeg", "image/png", "image/webp", "video/mp4")) {
                "Only JPG, PNG, WebP images and MP4 videos are supported."
            }
            require(bytes.isNotEmpty() && bytes.size <= 25 * 1024 * 1024) {
                "Each photo or video must be 25 MB or smaller."
            }
            require(NexoMediaFileRules.hasValidSignature(
                mimeType,
                bytes.copyOfRange(0, minOf(bytes.size, 12))
            )) {
                "The selected post media does not match its file type."
            }
            require(sortOrder in 0..9) { "A post can contain up to 10 media files." }
            val safeName = originalFileName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(120)
                .ifBlank { "media" }
            val storagePath = "$userId/$postId/${UUID.randomUUID()}_$safeName"

            uploadNexoMediaResumable(
                context = context,
                bucketName = "nexo-post-media",
                storagePath = storagePath,
                mimeType = mimeType,
                bytes = bytes,
                tempPrefix = "nexo_post_",
                client = client
            )

            try {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry the upload."
                }
                client.postgrest.rpc(
                    function = "nexo_posts_register_attachment",
                    parameters = buildJsonObject {
                        put("p_post_id", postId)
                        put("p_storage_path", storagePath)
                        put("p_file_name", safeName)
                        put("p_mime_type", mimeType)
                        put("p_file_size_bytes", bytes.size.toLong())
                        put("p_sort_order", sortOrder)
                    }
                ).decodeAs<String>()
            } catch (registerError: Exception) {
                // The database may reject metadata after the private object uploads.
                // Storage RLS permits this owner to delete only their unregistered object.
                try {
                    client.storage.from("nexo-post-media").delete(storagePath)
                } catch (_: Exception) {
                    // Best-effort cleanup; preserve the original registration error.
                }
                throw registerError
            }
        }.onFailure { error ->
            if (error is CancellationException) throw error
        }
    }

    suspend fun publishPostDraft(postId: String): Result<Boolean> {
        return postsResult {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_publish_draft",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun discardPostDraft(postId: String): Result<Boolean> {
        return postsResult {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_discard_draft",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeAs<Boolean>()
        }
    }

    suspend fun loadPostAttachments(postId: String): Result<List<NexoPostAttachment>> {
        return postsResult {
            val client = NexoSupabase.client
            val accountSlotId = NexoSupabase.activeAccountSlotId()
            val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
            val attachments = client.postgrest.rpc(
                function = "nexo_posts_get_attachments",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeList<NexoPostAttachment>()
            val originals = attachments.map { attachment ->
                require(attachment.storageBucket == "nexo-post-media") {
                    "Invalid post media storage location."
                }
                val signedUrl = client.storage
                    .from(attachment.storageBucket)
                    .createSignedUrl(attachment.storagePath, expiresIn = 60.minutes)
                attachment.copy(signedUrl = signedUrl)
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            if (originals.isEmpty()) return@postsResult originals

            // This RPC is introduced by a forward-only migration. Until it is deployed,
            // or if thumbnail metadata is temporarily unavailable, original media remains usable.
            val thumbnailRows = try {
                client.postgrest.rpc(
                    function = "nexo_posts_get_attachment_thumbnails",
                    parameters = buildJsonObject { put("p_post_id", postId) }
                ).decodeList<NexoPostAttachmentThumbnailRow>()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            if (thumbnailRows.isEmpty()) return@postsResult originals

            val signedThumbnailUrls = buildMap {
                thumbnailRows.forEach { thumbnail ->
                    if (thumbnail.storageBucket == "nexo-post-media" &&
                        thumbnail.storagePath.isNotBlank() &&
                        thumbnail.mimeType in setOf("image/jpeg", "image/png", "image/webp") &&
                        thumbnail.fileSizeBytes in 1..(5L * 1024 * 1024) &&
                        thumbnail.width in 1..4096 && thumbnail.height in 1..4096
                    ) {
                        try {
                            put(
                                thumbnail.attachmentId,
                                client.storage.from(thumbnail.storageBucket)
                                    .createSignedUrl(thumbnail.storagePath, expiresIn = 15.minutes)
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            // A missing/unavailable derivative must not break original media.
                        }
                    }
                }
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            applyNexoPostAttachmentThumbnails(originals, thumbnailRows, signedThumbnailUrls)
        }
    }

    fun currentUserId(): String? = NexoSupabase.client.auth.currentUserOrNull()?.id
}
