package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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
    @SerialName("viewer_reaction") val viewerReaction: String? = null
)

@Serializable
data class NexoPostReactionResult(
    val reacted: Boolean,
    @SerialName("reaction_count") val reactionCount: Long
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
    @SerialName("is_own_comment") val isOwnComment: Boolean = false
)

data class NexoPostsResult(
    val success: Boolean,
    val posts: List<NexoPost> = emptyList(),
    val error: String? = null
)

object PostsRepository {
    private fun requireUserId(): String =
        NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in to use the feed.")

    suspend fun loadFeed(limit: Int = 30, offset: Int = 0): NexoPostsResult {
        return try {
            requireUserId()
            val posts = NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_feed",
                parameters = buildJsonObject {
                    put("p_limit", limit.coerceIn(1, 50))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            ).decodeList<NexoPost>()
            NexoPostsResult(success = true, posts = posts)
        } catch (e: Exception) {
            NexoPostsResult(success = false, error = e.message ?: "Unable to load the feed.")
        }
    }

    suspend fun createPost(content: String, visibility: String): Result<Unit> {
        return runCatching {
            requireUserId()
            require(content.trim().isNotEmpty()) { "Write something before posting." }
            require(content.trim().length <= 5000) { "Posts can contain up to 5,000 characters." }
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_create",
                parameters = buildJsonObject {
                    put("p_content", content.trim())
                    put("p_visibility", visibility)
                }
            ).decodeAs<String>()
            Unit
        }
    }

    suspend fun toggleLike(postId: String): Result<NexoPostReactionResult> {
        return runCatching {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_toggle_reaction",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_reaction", "like")
                }
            ).decodeList<NexoPostReactionResult>().single()
        }
    }

    suspend fun addComment(postId: String, body: String): Result<Unit> {
        return runCatching {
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


    suspend fun loadComments(postId: String, limit: Int = 50, offset: Int = 0): Result<List<NexoPostComment>> {
        return runCatching {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_get_comments",
                parameters = buildJsonObject {
                    put("p_post_id", postId)
                    put("p_limit", limit.coerceIn(1, 100))
                    put("p_offset", offset.coerceAtLeast(0))
                }
            ).decodeList<NexoPostComment>()
        }
    }

    suspend fun deletePost(postId: String): Result<Boolean> {
        return runCatching {
            requireUserId()
            NexoSupabase.client.postgrest.rpc(
                function = "nexo_posts_delete",
                parameters = buildJsonObject { put("p_post_id", postId) }
            ).decodeAs<Boolean>()
        }
    }

    fun currentUserId(): String? = NexoSupabase.client.auth.currentUserOrNull()?.id
}
