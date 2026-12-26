package com.nexo.community

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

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

    suspend fun createListing(title: String, description: String, category: String, price: Double?, locationText: String?): NexoMarketplaceListing {
        val userId = requireUserId()
        val payload = buildJsonObject {
            put("seller_user_id", userId)
            put("title", title.trim())
            put("description", description.trim())
            put("category", category)
            if (price != null) put("price", price)
            put("currency", "BDT")
            put("location_text", locationText?.trim())
            put("status", "active")
        }
        return NexoSupabase.client.from("marketplace_listings")
            .insert(payload) { select() }
            .decodeSingle<NexoMarketplaceListing>()
    }
}
