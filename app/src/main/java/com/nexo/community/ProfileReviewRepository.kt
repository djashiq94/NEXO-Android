package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
data class NexoPendingProfilePostReview(
    @SerialName("post_id") val postId: String,
    @SerialName("author_id") val authorId: String,
    @SerialName("author_name") val authorName: String,
    val username: String? = null,
    val content: String,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class NexoPendingTagReview(
    @SerialName("tag_id") val tagId: String,
    @SerialName("post_id") val postId: String,
    @SerialName("tagger_user_id") val taggerUserId: String,
    @SerialName("tagger_name") val taggerName: String,
    val username: String? = null,
    @SerialName("post_content") val postContent: String,
    @SerialName("created_at") val createdAt: String
)

object ProfileReviewRepository {
    private suspend fun <T> reviewResult(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        Result.failure(exception)
    }

    private fun requireUserId(): String =
        NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in to review profile activity.")

    suspend fun loadPendingProfilePosts(
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoPendingProfilePostReview>> = reviewResult {
        require(limit in 1..100 && offset in 0..10000) { "Invalid review page." }
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = requireUserId()
        val rows = client.postgrest.rpc(
            function = "nexo_posts_get_profile_post_reviews",
            parameters = buildJsonObject {
                put("p_limit", limit)
                put("p_offset", offset)
            }
        ).decodeList<NexoPendingProfilePostReview>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        rows
    }

    suspend fun loadMyPendingTags(
        limit: Int = 30,
        offset: Int = 0
    ): Result<List<NexoPendingTagReview>> = reviewResult {
        require(limit in 1..100 && offset in 0..10000) { "Invalid review page." }
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = requireUserId()
        val rows = client.postgrest.rpc(
            function = "nexo_posts_get_my_pending_tags",
            parameters = buildJsonObject {
                put("p_limit", limit)
                put("p_offset", offset)
            }
        ).decodeList<NexoPendingTagReview>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        rows
    }

    suspend fun reviewProfilePost(postId: String, decision: String): Result<Boolean> = reviewResult {
        require(postId.isNotBlank()) { "Choose a profile post." }
        require(decision in setOf("approve", "reject")) { "Invalid review decision." }
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = requireUserId()
        val reviewed = client.postgrest.rpc(
            function = "nexo_posts_review_profile_post",
            parameters = buildJsonObject {
                put("p_post_id", postId)
                put("p_decision", decision)
            }
        ).decodeAs<Boolean>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        reviewed
    }

    suspend fun reviewTag(tagId: String, decision: String): Result<Boolean> = reviewResult {
        require(tagId.isNotBlank()) { "Choose a tag request." }
        require(decision in setOf("approve", "reject")) { "Invalid review decision." }
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = requireUserId()
        val reviewed = client.postgrest.rpc(
            function = "nexo_posts_review_tag",
            parameters = buildJsonObject {
                put("p_tag_id", tagId)
                put("p_decision", decision)
            }
        ).decodeAs<Boolean>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        reviewed
    }
}
