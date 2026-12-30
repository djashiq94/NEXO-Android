package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.minutes

@Serializable
data class NexoShortVideoItem(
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
    @SerialName("video_attachment_id") val videoAttachmentId: String,
    @SerialName("video_post_id") val videoPostId: String,
    @SerialName("video_storage_bucket") val videoStorageBucket: String,
    @SerialName("video_storage_path") val videoStoragePath: String,
    @SerialName("video_file_name") val videoFileName: String,
    @SerialName("video_mime_type") val videoMimeType: String,
    @SerialName("video_file_size_bytes") val videoFileSizeBytes: Long,
    @SerialName("video_sort_order") val videoSortOrder: Int = 0,
    @SerialName("video_created_at") val videoCreatedAt: String,
    @kotlinx.serialization.Transient val videoSignedUrl: String? = null
) {
    fun asPost(): NexoPost = NexoPost(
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
        sharedCreatedAt = sharedCreatedAt
    )

    fun asAttachment(): NexoPostAttachment? {
        if (videoSignedUrl.isNullOrBlank() || videoStorageBucket != "nexo-post-media" ||
            videoMimeType != "video/mp4"
        ) return null
        return NexoPostAttachment(
            attachmentId = videoAttachmentId,
            postId = videoPostId,
            mediaType = "video",
            mimeType = videoMimeType,
            storageBucket = videoStorageBucket,
            storagePath = videoStoragePath,
            fileName = videoFileName,
            fileSizeBytes = videoFileSizeBytes,
            sortOrder = videoSortOrder,
            createdAt = videoCreatedAt,
            signedUrl = videoSignedUrl
        )
    }
}

object ShortVideoRepository {

    private suspend fun <T> shortVideoResult(
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    private suspend fun <T> shortVideoValueOrNull(
        block: suspend () -> T
    ): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    suspend fun loadVideos(
        scope: String = "all",
        limit: Int = 20,
        offset: Int = 0
    ): Result<List<NexoShortVideoItem>> = shortVideoResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        require(scope in setOf("all", "friends", "following")) { "Invalid video feed." }
        val rows = client.postgrest.rpc(
            "nexo_posts_get_video_feed_scoped",
            buildJsonObject {
                put("p_limit", limit.coerceIn(1, 30))
                put("p_offset", offset.coerceAtLeast(0))
                put("p_scope", scope)
            }
        ).decodeList<NexoShortVideoItem>()

        rows.map { item ->
            require(item.videoStorageBucket == "nexo-post-media" && item.videoMimeType == "video/mp4") {
                "Unsupported video attachment."
            }
            val signed = shortVideoValueOrNull {
                client.storage
                    .from(item.videoStorageBucket)
                    .createSignedUrl(item.videoStoragePath, expiresIn = 60.minutes)
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            item.copy(videoSignedUrl = signed)
        }
    }

    suspend fun loadMemberVideos(
        memberUserId: String,
        limit: Int = 20,
        offset: Int = 0
    ): Result<List<NexoShortVideoItem>> = shortVideoResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        require(memberUserId.isNotBlank()) { "Member profile is unavailable." }
        val rows = client.postgrest.rpc(
            "nexo_posts_get_member_reels",
            buildJsonObject {
                put("p_member_user_id", memberUserId)
                put("p_limit", limit.coerceIn(1, 30))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoShortVideoItem>()

        rows.map { item ->
            require(item.videoStorageBucket == "nexo-post-media" && item.videoMimeType == "video/mp4") {
                "Unsupported video attachment."
            }
            val signed = shortVideoValueOrNull {
                client.storage
                    .from(item.videoStorageBucket)
                    .createSignedUrl(item.videoStoragePath, expiresIn = 60.minutes)
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            item.copy(videoSignedUrl = signed)
        }
    }

    suspend fun submitReport(
        postId: String,
        attachmentId: String,
        reason: String,
        details: String
    ): Result<String> = shortVideoResult {
        require(NexoSupabase.client.auth.currentUserOrNull() != null) { "Please sign in again." }
        require(reason in setOf("spam", "harassment", "hate", "violence", "sexual_content", "scam", "misinformation", "other"))
        require(details.length <= 1000)
        NexoSupabase.client.postgrest.rpc(
            "nexo_content_submit_report",
            buildJsonObject {
                put("p_post_id", postId)
                put("p_attachment_id", attachmentId)
                put("p_reason", reason)
                put("p_details", details)
            }
        ).decodeAs<String>()
    }
}
