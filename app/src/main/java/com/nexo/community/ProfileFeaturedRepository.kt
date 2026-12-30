package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.minutes

@Serializable
data class NexoFeaturedContent(
    @SerialName("featured_id") val featuredId: String? = null,
    @SerialName("item_type") val itemType: String,
    @SerialName("source_id") val sourceId: String,
    val title: String = "",
    val summary: String? = null,
    @SerialName("media_bucket") val mediaBucket: String? = null,
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("file_name") val fileName: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    @SerialName("source_post_id") val sourcePostId: String? = null,
    @SerialName("source_album_id") val sourceAlbumId: String? = null,
    @SerialName("source_attachment_id") val sourceAttachmentId: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @kotlinx.serialization.Transient val mediaUrl: String? = null
) {
    fun asViewerMedia(): NexoPostAttachment? {
        if (mediaUrl.isNullOrBlank() || mediaBucket.isNullOrBlank() || mediaPath.isNullOrBlank()) return null
        if (itemType !in setOf("photo", "album")) return null
        val attachmentId = sourceAttachmentId ?: sourceAlbumId ?: sourceId
        val postId = sourcePostId ?: sourceAlbumId ?: sourceId
        return NexoPostAttachment(
            attachmentId = attachmentId,
            postId = postId,
            mediaType = "image",
            mimeType = mimeType ?: "image/jpeg",
            storageBucket = mediaBucket,
            storagePath = mediaPath,
            fileName = fileName ?: title,
            fileSizeBytes = 0L,
            sortOrder = sortOrder,
            createdAt = createdAt.orEmpty(),
            signedUrl = mediaUrl
        )
    }
}

object ProfileFeaturedRepository {

    private suspend fun <T> featuredResult(
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    private suspend fun <T> featuredValueOrNull(
        block: suspend () -> T
    ): T? = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    private fun currentUserId(): String? =
        NexoSupabase.client.auth.currentUserOrNull()?.id

    private suspend fun signMedia(
        item: NexoFeaturedContent,
        client: io.github.jan.supabase.SupabaseClient,
        accountSlotId: String,
        userId: String
    ): NexoFeaturedContent {
        val bucket = item.mediaBucket?.takeIf { it.isNotBlank() }
        val path = item.mediaPath?.takeIf { it.isNotBlank() }
        val signed = if (bucket != null && path != null) {
            featuredValueOrNull {
                client.storage.from(bucket).createSignedUrl(path, expiresIn = 60.minutes)
            }
        } else null
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        return item.copy(mediaUrl = signed)
    }

    suspend fun loadFeatured(memberUserId: String): Result<List<NexoFeaturedContent>> = featuredResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        client.postgrest.rpc(
            "nexo_profile_featured_list",
            buildJsonObject { put("p_member_user_id", memberUserId) }
        ).decodeList<NexoFeaturedContent>().map { signMedia(it, client, accountSlotId, userId) }
    }

    suspend fun loadCandidates(): Result<List<NexoFeaturedContent>> = featuredResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        client.postgrest.rpc(
            "nexo_profile_featured_candidates",
            buildJsonObject { put("p_owner_id", userId) }
        ).decodeList<NexoFeaturedContent>().map { signMedia(it, client, accountSlotId, userId) }
    }

    suspend fun add(itemType: String, sourceId: String): Result<Boolean> = featuredResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(itemType in setOf("post", "album", "photo") && sourceId.isNotBlank())
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_featured_add",
            buildJsonObject {
                put("p_item_type", itemType)
                put("p_source_id", sourceId)
            }
        ).decodeAs<String>().isNotBlank()
    }

    suspend fun remove(featuredId: String): Result<Boolean> = featuredResult {
        require(currentUserId() != null) { "Please sign in again." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_featured_remove",
            buildJsonObject { put("p_featured_id", featuredId) }
        ).decodeAs<Boolean>()
    }

    suspend fun reorder(featuredIds: List<String>): Result<Boolean> = featuredResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(featuredIds.size <= 6 && featuredIds.distinct().size == featuredIds.size)
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_featured_reorder",
            buildJsonObject {
                put("p_item_ids", buildJsonArray { featuredIds.forEach { add(JsonPrimitive(it)) } })
            }
        ).decodeAs<Boolean>()
    }
}
