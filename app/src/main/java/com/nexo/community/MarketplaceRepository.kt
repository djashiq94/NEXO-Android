package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

@Serializable
data class NexoMarketplaceListingImage(
    @SerialName("storage_path") val storagePath: String,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class NexoMarketplaceSavedItem(
    @SerialName("listing_id") val listingId: String
)

@Serializable
data class NexoMarketplaceListing(
    val id: String,
    @SerialName("seller_user_id") val sellerUserId: String,
    val title: String,
    val description: String? = null,
    val category: String,
    val price: Double? = null,
    @SerialName("compare_at_price") val compareAtPrice: Double? = null,
    val currency: String = "BDT",
    @SerialName("location_text") val locationText: String? = null,
    val status: String = "active",
    @SerialName("created_at") val createdAt: String
)

object MarketplaceRepository {
    private fun requireUserId() =
        NexoSupabase.client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in to use Marketplace.")

    suspend fun loadListings(query: String = "", category: String = "For you", limit: Int = 30): List<NexoMarketplaceListing> {
        requireUserId()
        return NexoSupabase.client.from("marketplace_listings")
            .select {
                filter {
                    eq("status", "active")
                    if (category != "For you") eq("category", category)
                    if (query.isNotBlank()) ilike("title", "%" + query.trim() + "%")
                }
            }
            .decodeList<NexoMarketplaceListing>()
            .take(limit)
    }

    suspend fun loadListingsByIds(ids: List<String>): List<NexoMarketplaceListing> {
        requireUserId()
        val distinctIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(30)
        if (distinctIds.isEmpty()) return emptyList()
        val rows = NexoSupabase.client.from("marketplace_listings")
            .select {
                filter {
                    eq("status", "active")
                    isIn("id", distinctIds)
                }
            }
            .decodeList<NexoMarketplaceListing>()
        val byId = rows.associateBy { it.id }
        return distinctIds.mapNotNull { byId[it] }
    }

    suspend fun loadListingImageRecords(listingId: String): List<NexoMarketplaceListingImage> {
        requireUserId()
        return NexoSupabase.client.from("marketplace_listing_images")
            .select { filter { eq("listing_id", listingId) } }
            .decodeList<NexoMarketplaceListingImage>()
            .sortedBy { it.sortOrder }
    }

    suspend fun loadListingImages(listingId: String): List<String> {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in to use Marketplace.")
        val paths = client.from("marketplace_listing_images")
            .select { filter { eq("listing_id", listingId) } }
            .decodeList<NexoMarketplaceListingImage>()
            .sortedBy { it.sortOrder }
            .map { it.storagePath }
        val signed = paths.map { client.storage.from("nexo-marketplace-media").createSignedUrl(it, expiresIn = 30.minutes) }
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        return signed
    }

    suspend fun deleteListingImage(listingId: String, storagePath: String) {
        val userId = requireUserId()
        require(storagePath.startsWith("$userId/$listingId/")) { "You can only remove your own listing photos." }
        NexoSupabase.client.storage.from("nexo-marketplace-media").delete(storagePath)
        NexoSupabase.client.from("marketplace_listing_images").delete { filter { eq("listing_id", listingId); eq("storage_path", storagePath) } }
    }

    suspend fun reorderListingImages(listingId: String, orderedPaths: List<String>) {
        val userId = requireUserId()
        orderedPaths.forEachIndexed { index, path ->
            require(path.startsWith("$userId/$listingId/")) { "Invalid listing photo." }
            NexoSupabase.client.from("marketplace_listing_images").update(buildJsonObject { put("sort_order", index) }) {
                filter { eq("listing_id", listingId); eq("storage_path", path) }
            }
        }
    }

    suspend fun uploadListingImages(listingId: String, imageBytes: List<ByteArray>) {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        require(imageBytes.size <= 5) { "You can add up to 5 photos." }
        imageBytes.forEachIndexed { index, bytes ->
            require(bytes.isNotEmpty() && bytes.size <= 10 * 1024 * 1024) { "Each photo must be 10 MB or smaller." }
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry."
            }
            val path = userId + "/" + listingId + "/" + UUID.randomUUID() + ".jpg"
            val bucket = client.storage.from("nexo-marketplace-media")
            bucket.upload(path = path, data = bytes)
            try {
                check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                    "The active account changed. Please retry."
                }
                client.from("marketplace_listing_images").insert(buildJsonObject {
                    put("listing_id", listingId)
                    put("storage_path", path)
                    put("sort_order", index)
                })
            } catch (error: Exception) {
                runCatching { bucket.delete(path) }
                throw error
            }
        }
    }
    suspend fun loadSavedListingIds(): Set<String> {
        val userId = requireUserId()
        return NexoSupabase.client.from("marketplace_saved_items")
            .select { filter { eq("user_id", userId) } }
            .decodeList<NexoMarketplaceSavedItem>()
            .mapTo(mutableSetOf()) { it.listingId }
    }

    suspend fun setSaved(listingId: String, saved: Boolean) {
        val userId = requireUserId()
        if (saved) {
            NexoSupabase.client.from("marketplace_saved_items").insert(
                buildJsonObject {
                    put("listing_id", listingId)
                    put("user_id", userId)
                }
            )
        } else {
            NexoSupabase.client.from("marketplace_saved_items").delete {
                filter {
                    eq("listing_id", listingId)
                    eq("user_id", userId)
                }
            }
        }
    }

    suspend fun loadMyListings(limit: Int = 50): List<NexoMarketplaceListing> {
        val userId = requireUserId()
        return NexoSupabase.client.from("marketplace_listings")
            .select { filter { eq("seller_user_id", userId) } }
            .decodeList<NexoMarketplaceListing>()
            .take(limit)
    }

    suspend fun loadSavedListings(query: String = "", category: String = "For you", limit: Int = 30): List<NexoMarketplaceListing> {
        val savedIds = loadSavedListingIds()
        if (savedIds.isEmpty()) return emptyList()
        return NexoSupabase.client.from("marketplace_listings")
            .select {
                filter {
                    eq("status", "active")
                    if (category != "For you") eq("category", category)
                    if (query.isNotBlank()) ilike("title", "%" + query.trim() + "%")
                    isIn("id", savedIds.toList())
                }
            }
            .decodeList<NexoMarketplaceListing>()
            .take(limit)
    }

    suspend fun updateListing(
        listingId: String,
        title: String,
        description: String,
        category: String,
        price: Double?,
        locationText: String?,
        compareAtPrice: Double? = null
    ): NexoMarketplaceListing {
        val userId = requireUserId()
        val sanitizedCompareAt = compareAtPrice?.takeIf { it > 0.0 && (price == null || it > price) }
        return NexoSupabase.client.from("marketplace_listings")
            .update(buildJsonObject {
                put("title", title.trim())
                put("description", description.trim())
                put("category", category)
                if (price != null) put("price", price) else put("price", null as String?)
                if (sanitizedCompareAt != null) put("compare_at_price", sanitizedCompareAt) else put("compare_at_price", null as String?)
                put("location_text", locationText?.trim())
            }) {
                filter {
                    eq("id", listingId)
                    eq("seller_user_id", userId)
                }
                select()
            }
            .decodeSingle<NexoMarketplaceListing>()
    }

    suspend fun setListingStatus(listingId: String, status: String) {
        val userId = requireUserId()
        require(status in setOf("draft", "active", "sold", "reserved", "hidden", "removed"))
        NexoSupabase.client.from("marketplace_listings")
            .update(buildJsonObject { put("status", status) }) {
                filter {
                    eq("id", listingId)
                    eq("seller_user_id", userId)
                }
            }
    }

    suspend fun createListing(
        title: String,
        description: String,
        category: String,
        price: Double?,
        locationText: String?,
        compareAtPrice: Double? = null
    ): NexoMarketplaceListing {
        val userId = requireUserId()
        val sanitizedCompareAt = compareAtPrice?.takeIf { it > 0.0 && (price == null || it > price) }
        val payload = buildJsonObject {
            put("seller_user_id", userId)
            put("title", title.trim())
            put("description", description.trim())
            put("category", category)
            if (price != null) put("price", price)
            if (sanitizedCompareAt != null) put("compare_at_price", sanitizedCompareAt)
            put("currency", "BDT")
            put("location_text", locationText?.trim())
            put("status", "active")
        }
        return NexoSupabase.client.from("marketplace_listings")
            .insert(payload) { select() }
            .decodeSingle<NexoMarketplaceListing>()
    }
}
