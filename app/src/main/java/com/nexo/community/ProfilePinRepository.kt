package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class NexoPinnedPostRow(
    @SerialName("pinned_post_id") val postId: String
)

object ProfilePinRepository {

    private suspend fun <T> profilePinResult(
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }
    private fun currentUserId(): String? = NexoSupabase.client.auth.currentUserOrNull()?.id

    suspend fun loadPinnedPostId(memberUserId: String): Result<String?> = profilePinResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(memberUserId.isNotBlank()) { "Member profile is unavailable." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_pinned_post_get",
            buildJsonObject { put("p_member_user_id", memberUserId) }
        ).decodeList<NexoPinnedPostRow>().firstOrNull()?.postId
    }

    suspend fun pinPost(postId: String): Result<Boolean> = profilePinResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(postId.isNotBlank()) { "Choose a valid post." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_pin_post",
            buildJsonObject { put("p_post_id", postId) }
        ).decodeAs<Boolean>()
    }

    suspend fun unpinPost(): Result<Boolean> = profilePinResult {
        require(currentUserId() != null) { "Please sign in again." }
        NexoSupabase.client.postgrest.rpc("nexo_profile_unpin_post").decodeAs<Boolean>()
    }
}
