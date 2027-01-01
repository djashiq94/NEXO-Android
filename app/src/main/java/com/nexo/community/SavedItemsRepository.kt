package com.nexo.community

import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
private data class NexoSavedItemIdRow(
    @SerialName("item_id") val itemId: String
)

@Serializable
data class NexoSavedCollection(
    val id: String,
    val name: String,
    @SerialName("item_count") val itemCount: Long = 0L,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class NexoSavedItem(
    @SerialName("saved_id") val savedId: String,
    @SerialName("item_type") val itemType: String,
    @SerialName("item_id") val itemId: String,
    @SerialName("collection_id") val collectionId: String? = null,
    @SerialName("collection_name") val collectionName: String? = null,
    val title: String = "",
    val subtitle: String = "",
    @SerialName("preview_text") val previewText: String = "",
    @SerialName("created_at") val createdAt: String? = null
)

object SavedItemsRepository {

    suspend fun loadSavedItemIds(
        itemType: String,
        itemIds: List<String>
    ): Result<Set<String>> = try {
        val cleanIds = itemIds.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) {
            Result.success(emptySet())
        } else {
            val saved = mutableSetOf<String>()
            cleanIds.chunked(100).forEach { chunk ->
                val rows = NexoSupabase.client.postgrest.rpc(
                    "nexo_saved_get_saved_item_ids",
                    buildJsonObject {
                        put("p_item_type", itemType)
                        put("p_item_ids", JsonArray(chunk.map(::JsonPrimitive)))
                    }
                ).decodeList<NexoSavedItemIdRow>()
                rows.forEach { saved.add(it.itemId) }
            }
            Result.success(saved)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Saved status could not be checked.")
            )
        )
    }

    suspend fun toggleSaved(
        itemType: String,
        itemId: String,
        collectionId: String? = null
    ): Result<Boolean> = try {
        val saved = NexoSupabase.client.postgrest.rpc(
            "nexo_saved_toggle_item",
            buildJsonObject {
                put("p_item_type", itemType)
                put("p_item_id", itemId)
                if (collectionId.isNullOrBlank()) {
                    put("p_collection_id", JsonNull)
                } else {
                    put("p_collection_id", collectionId)
                }
            }
        ).decodeAs<Boolean>()
        Result.success(saved)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Could not update saved item.")
            )
        )
    }

    suspend fun loadSavedItems(
        itemType: String? = null,
        collectionId: String? = null,
        limit: Int = 40,
        offset: Int = 0
    ): Result<List<NexoSavedItem>> = try {
        val rows = NexoSupabase.client.postgrest.rpc(
            "nexo_saved_list_items",
            buildJsonObject {
                if (itemType.isNullOrBlank()) {
                    put("p_item_type", JsonNull)
                } else {
                    put("p_item_type", itemType)
                }
                if (collectionId.isNullOrBlank()) {
                    put("p_collection_id", JsonNull)
                } else {
                    put("p_collection_id", collectionId)
                }
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoSavedItem>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Saved items could not be loaded.")
            )
        )
    }

    suspend fun loadCollections(): Result<List<NexoSavedCollection>> = try {
        val rows = NexoSupabase.client.postgrest
            .rpc("nexo_saved_list_collections")
            .decodeList<NexoSavedCollection>()
        Result.success(rows)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Saved collections could not be loaded.")
            )
        )
    }

    suspend fun createCollection(name: String): Result<String> = try {
        val clean = name.trim()
        require(clean.length in 1..60) { "Collection name must be between 1 and 60 characters." }
        val id = NexoSupabase.client.postgrest.rpc(
            "nexo_saved_create_collection",
            buildJsonObject { put("p_name", clean) }
        ).decodeAs<String>()
        Result.success(id)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Collection could not be created.")
            )
        )
    }

    suspend fun deleteCollection(collectionId: String): Result<Boolean> = try {
        val deleted = NexoSupabase.client.postgrest.rpc(
            "nexo_saved_delete_collection",
            buildJsonObject { put("p_collection_id", collectionId) }
        ).decodeAs<Boolean>()
        Result.success(deleted)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Result.failure(
            IllegalStateException(
                nexoUserMessage(error.message, "Collection could not be deleted.")
            )
        )
    }
}
