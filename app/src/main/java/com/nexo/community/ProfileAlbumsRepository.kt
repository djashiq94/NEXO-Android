package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.createOrContinueUpload
import io.github.jan.supabase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.JsonPrimitive
import io.ktor.http.ContentType
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

private const val PROFILE_ALBUM_BUCKET = "nexo-profile-album-media"
private const val PROFILE_ALBUM_MAX_BYTES = 25L * 1024L * 1024L
private val PROFILE_ALBUM_MIME_TYPES = setOf(
    "image/jpeg", "image/png", "image/webp", "image/gif"
)

@Serializable
data class NexoProfileAlbum(
    @SerialName("album_id") val albumId: String,
    @SerialName("owner_id") val ownerId: String,
    val title: String,
    val description: String = "",
    val visibility: String,
    @SerialName("cover_item_id") val coverItemId: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("item_count") val itemCount: Long = 0,
    @SerialName("cover_storage_path") val coverStoragePath: String? = null,
    @SerialName("cover_file_name") val coverFileName: String? = null,
    @SerialName("cover_mime_type") val coverMimeType: String? = null,
    @kotlinx.serialization.Transient val coverSignedUrl: String? = null
)

@Serializable
data class NexoProfileAlbumItem(
    @SerialName("item_id") val itemId: String,
    @SerialName("album_id") val albumId: String,
    @SerialName("storage_bucket") val storageBucket: String,
    @SerialName("storage_path") val storagePath: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("file_size_bytes") val fileSizeBytes: Long,
    @SerialName("sort_order") val sortOrder: Int,
    @SerialName("created_at") val createdAt: String,
    @kotlinx.serialization.Transient val signedUrl: String? = null
) {
    fun asViewerMedia(): NexoPostAttachment = NexoPostAttachment(
        attachmentId = itemId,
        postId = albumId,
        mediaType = "image",
        mimeType = mimeType,
        storageBucket = storageBucket,
        storagePath = storagePath,
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
        sortOrder = sortOrder,
        createdAt = createdAt,
        signedUrl = signedUrl
    )
}

object ProfileAlbumsRepository {

    /**
     * Preserve the Result-based API without converting cancellation into failure.
     */
    private suspend fun <T> profileAlbumResult(
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(error)
    }

    /**
     * Signed-URL enrichment is best-effort but still must respect cancellation.
     */
    private suspend fun <T> profileAlbumValueOrNull(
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

    suspend fun createAlbum(
        title: String,
        description: String,
        visibility: String
    ): Result<String> = profileAlbumResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(title.trim().length in 1..80) { "Album title must be 1–80 characters." }
        require(description.length <= 500) { "Description can contain up to 500 characters." }
        require(visibility in setOf("public", "friends", "followers", "only_me")) {
            "Choose a valid album audience."
        }
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_albums_create",
            buildJsonObject {
                put("p_title", title.trim())
                put("p_description", description.trim())
                put("p_visibility", visibility)
            }
        ).decodeAs<String>()
    }

    suspend fun updateAlbum(
        albumId: String,
        title: String,
        description: String,
        visibility: String,
        coverItemId: String?
    ): Result<Boolean> = profileAlbumResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(title.trim().length in 1..80) { "Album title must be 1–80 characters." }
        require(description.length <= 500) { "Description can contain up to 500 characters." }
        require(visibility in setOf("public", "friends", "followers", "only_me")) {
            "Choose a valid album audience."
        }
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_albums_update",
            buildJsonObject {
                put("p_album_id", albumId)
                put("p_title", title.trim())
                put("p_description", description.trim())
                put("p_visibility", visibility)
                if (coverItemId == null) put("p_cover_item_id", kotlinx.serialization.json.JsonNull)
                else put("p_cover_item_id", coverItemId)
            }
        ).decodeAs<Boolean>()
    }

    suspend fun deleteEmptyAlbum(albumId: String): Result<Boolean> = profileAlbumResult {
        require(currentUserId() != null) { "Please sign in again." }
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_albums_delete_empty",
            buildJsonObject { put("p_album_id", albumId) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadAlbums(memberUserId: String): Result<List<NexoProfileAlbum>> = profileAlbumResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        val rows = client.postgrest.rpc(
            "nexo_profile_albums_list",
            buildJsonObject { put("p_member_user_id", memberUserId) }
        ).decodeList<NexoProfileAlbum>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        rows.map { album ->
            val coverUrl = album.coverStoragePath?.takeIf { it.isNotBlank() }?.let { path ->
                profileAlbumValueOrNull {
                    client.storage.from(PROFILE_ALBUM_BUCKET)
                        .createSignedUrl(path, expiresIn = 60.minutes)
                }
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            album.copy(coverSignedUrl = coverUrl)
        }
    }

    suspend fun loadItems(
        albumId: String,
        limit: Int = 200,
        offset: Int = 0
    ): Result<List<NexoProfileAlbumItem>> = profileAlbumResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        val rows = client.postgrest.rpc(
            "nexo_profile_albums_items",
            buildJsonObject {
                put("p_album_id", albumId)
                put("p_limit", limit.coerceIn(1, 200))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoProfileAlbumItem>()
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        rows.map { item ->
            val signed = profileAlbumValueOrNull {
                require(item.storageBucket == PROFILE_ALBUM_BUCKET)
                client.storage.from(PROFILE_ALBUM_BUCKET)
                    .createSignedUrl(item.storagePath, expiresIn = 60.minutes)
            }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            item.copy(signedUrl = signed)
        }
    }

    suspend fun uploadAlbumItem(
        albumId: String,
        originalFileName: String,
        mimeType: String,
        file: File,
        sortOrder: Int
    ): Result<String> = profileAlbumResult {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        require(mimeType in PROFILE_ALBUM_MIME_TYPES) {
            "Albums support JPEG, PNG, WebP and GIF photos."
        }
        require(file.isFile && file.length() in 1L..PROFILE_ALBUM_MAX_BYTES) {
            "Each photo must be 25 MB or smaller."
        }
        require(sortOrder in 0..199) { "An album can contain up to 200 photos." }
        require(albumId.isNotBlank()) { "Choose an album first." }

        val safeName = originalFileName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(140)
            .ifBlank { "photo" }
        val storagePath = "$userId/$albumId/${UUID.randomUUID()}_$safeName"
        val bucket = client.storage.from(PROFILE_ALBUM_BUCKET)
        val upload = bucket.resumable.createOrContinueUpload(storagePath, file) {
            contentType = ContentType.parse(mimeType)
        }
        upload.startOrResumeUploading()
        upload.stateFlow.first { it.isDone }

        try {
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry the upload."
            }
            client.postgrest.rpc(
                "nexo_profile_albums_register_item",
                buildJsonObject {
                    put("p_album_id", albumId)
                    put("p_storage_path", storagePath)
                    put("p_file_name", safeName)
                    put("p_mime_type", mimeType)
                    put("p_file_size_bytes", file.length())
                    put("p_sort_order", sortOrder)
                }
            ).decodeAs<String>()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (registerError: Exception) {
            try {
                bucket.delete(storagePath)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Preserve the registration failure when cleanup also fails.
            }
            throw registerError
        }
    }

    suspend fun removeAlbumItem(item: NexoProfileAlbumItem): Result<Boolean> = profileAlbumResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(item.storageBucket == PROFILE_ALBUM_BUCKET)
        // Storage policy authorizes the album owner by path, so this may run
        // before metadata removal without weakening access to another member's files.
        NexoSupabase.client.storage.from(PROFILE_ALBUM_BUCKET).delete(item.storagePath)
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_albums_remove_item",
            buildJsonObject { put("p_item_id", item.itemId) }
        ).decodeAs<String>()
        true
    }

    suspend fun reorderItems(albumId: String, itemIds: List<String>): Result<Boolean> = profileAlbumResult {
        require(currentUserId() != null) { "Please sign in again." }
        require(itemIds.size <= 200 && itemIds.distinct().size == itemIds.size)
        NexoSupabase.client.postgrest.rpc(
            "nexo_profile_albums_reorder_items",
            buildJsonObject {
                put("p_album_id", albumId)
                put("p_item_ids", buildJsonArray { itemIds.forEach { add(JsonPrimitive(it)) } })
            }
        ).decodeAs<Boolean>()
    }
}
