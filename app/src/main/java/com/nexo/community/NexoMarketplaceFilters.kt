package com.nexo.community

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

val NEXO_MARKETPLACE_CATEGORIES: List<String> = listOf(
    "Vehicles",
    "Electronics",
    "Home",
    "Fashion",
    "Jobs",
    "Free",
    "Other"
)

val NEXO_MARKETPLACE_TOP_CATEGORIES: List<String> = listOf(
    "Vehicles",
    "Rentals",
    "Womenswear",
    "Menswear",
    "Furniture",
    "Electronics"
)

val NEXO_MARKETPLACE_ALL_CATEGORIES: List<String> = listOf(
    "Antiques & Collectibles",
    "Arts & Crafts",
    "Auto Parts",
    "Baby",
    "Books, Movies & Music",
    "Electronics",
    "Fashion",
    "Free",
    "Furniture",
    "Garage Sale",
    "Health & Beauty",
    "Home",
    "Home & Kitchen",
    "Home Improvement",
    "Housing for Sale",
    "Jewelry & Watches",
    "Jobs",
    "Kidswear & Baby",
    "Luggage & Bags",
    "Menswear",
    "Miscellaneous",
    "Musical Instruments",
    "Other",
    "Patio & Garden",
    "Pet Supplies",
    "Rentals",
    "Sporting Goods",
    "Toys & Games",
    "Vehicles",
    "Womenswear"
)

enum class NexoMarketplaceBrowseTab(val label: String) {
    SELL("Sell"),
    EXPLORE("Explore"),
    LOCAL("Local"),
    MORE("More")
}

enum class NexoMarketplaceDistanceKm(val km: Int, val label: String) {
    KM_5(5, "5 km"),
    KM_10(10, "10 km"),
    KM_25(25, "25 km"),
    KM_60(60, "60 km"),
    ANY(0, "Suggested")
}

enum class NexoMarketplacePriceFilter(val label: String) {
    ALL("All prices"),
    FREE("Free"),
    UNDER_1000("Under ৳1,000"),
    UNDER_5000("Under ৳5,000")
}

enum class NexoMarketplaceSortOrder(val label: String) {
    NEWEST("Newest"),
    PRICE_LOW_TO_HIGH("Price: Low–High"),
    PRICE_HIGH_TO_LOW("Price: High–Low")
}

fun filterAndSortMarketplaceListings(
    listings: List<NexoMarketplaceListing>,
    priceFilter: NexoMarketplacePriceFilter,
    sortOrder: NexoMarketplaceSortOrder
): List<NexoMarketplaceListing> {
    val filtered = listings.filter { listing ->
        when (priceFilter) {
            NexoMarketplacePriceFilter.ALL -> true
            NexoMarketplacePriceFilter.FREE ->
                listing.category.equals("Free", ignoreCase = true) ||
                    (listing.price != null && listing.price == 0.0)
            NexoMarketplacePriceFilter.UNDER_1000 ->
                listing.price != null && listing.price in 0.0..1000.0
            NexoMarketplacePriceFilter.UNDER_5000 ->
                listing.price != null && listing.price in 0.0..5000.0
        }
    }
    return when (sortOrder) {
        NexoMarketplaceSortOrder.NEWEST ->
            filtered.sortedByDescending { it.createdAt }
        NexoMarketplaceSortOrder.PRICE_LOW_TO_HIGH ->
            filtered.sortedWith(
                compareBy<NexoMarketplaceListing> { it.price == null }
                    .thenBy { it.price ?: Double.MAX_VALUE }
                    .thenByDescending { it.createdAt }
            )
        NexoMarketplaceSortOrder.PRICE_HIGH_TO_LOW ->
            filtered.sortedWith(
                compareBy<NexoMarketplaceListing> { it.price == null }
                    .thenByDescending { it.price ?: Double.MIN_VALUE }
                    .thenByDescending { it.createdAt }
            )
    }
}

fun matchesMarketplaceLocation(
    listingLocation: String?,
    userLocation: String?
): Boolean {
    val target = userLocation?.trim()?.lowercase(Locale.US).orEmpty()
    if (target.isBlank()) return true
    val listingLoc = listingLocation?.trim()?.lowercase(Locale.US).orEmpty()
    if (listingLoc.isBlank()) return false
    if (listingLoc.contains(target) || target.contains(listingLoc)) return true
    val tokens = target.split(Regex("[,\\s]+")).map { it.trim() }.filter { it.length >= 2 }
    return tokens.any { token -> listingLoc.contains(token) }
}

fun isMarketplaceListingNearby(
    listingLocation: String?,
    userLocation: String?
): Boolean {
    if (listingLocation.isNullOrBlank()) return false
    return matchesMarketplaceLocation(listingLocation, userLocation)
}

fun filterLocalMarketplaceListings(
    listings: List<NexoMarketplaceListing>,
    userLocation: String?
): List<NexoMarketplaceListing> {
    val cleanUserLocation = userLocation?.trim().orEmpty()
    return if (cleanUserLocation.isBlank()) {
        val withLocation = listings.filter { !it.locationText.isNullOrBlank() }
        if (withLocation.isNotEmpty()) withLocation else listings
    } else {
        listings.filter { matchesMarketplaceLocation(it.locationText, cleanUserLocation) }
    }
}

fun formatMarketplacePrice(price: Double?, currency: String = "BDT"): String {
    if (price == null) return "Contact for price"
    if (price <= 0.0) return "Free"
    val symbol = when (currency.uppercase(Locale.US)) {
        "BDT" -> "৳"
        "USD" -> "$"
        else -> "${currency.uppercase(Locale.US)} "
    }
    val isWhole = price % 1.0 == 0.0
    return if (isWhole) {
        String.format(Locale.US, "%s%,.0f", symbol, price)
    } else {
        String.format(Locale.US, "%s%,.2f", symbol, price)
    }
}

fun formatMarketplaceCompareAtPrice(listing: NexoMarketplaceListing): String? {
    val original = listing.compareAtPrice ?: return null
    val current = listing.price ?: return null
    if (original <= 0.0 || original <= current) return null
    return formatMarketplacePrice(original, listing.currency)
}

fun marketplaceStatusBadgeLabel(status: String): String = when (status.lowercase(Locale.US)) {
    "active" -> "Available"
    "reserved" -> "Pending"
    "sold" -> "Sold"
    "draft" -> "Draft"
    "hidden" -> "Hidden"
    "removed" -> "Removed"
    else -> status.replaceFirstChar { it.uppercase(Locale.US) }
}

fun normalizeMarketplaceCategory(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return NEXO_MARKETPLACE_ALL_CATEGORIES.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        ?: NEXO_MARKETPLACE_CATEGORIES.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        ?: "Other"
}

fun buildMarketplaceInquiryDraft(listingTitle: String): String {
    val clean = listingTitle.trim().replace(Regex("\\s+"), " ").take(80)
    return if (clean.isBlank()) {
        "Hi, is this still available?"
    } else {
        "Hi, is \"$clean\" still available?"
    }
}

internal fun recordMarketplaceRecentId(
    existing: List<String>,
    listingId: String,
    maxItems: Int = 20
): List<String> {
    val clean = listingId.trim()
    if (clean.isBlank()) return existing
    return (listOf(clean) + existing.filterNot { it == clean }).take(maxItems.coerceAtLeast(1))
}

object NexoMarketplaceRecentsStore {
    private const val PREFS_NAME = "nexo_marketplace_recents"
    private val json = Json { ignoreUnknownKeys = true }

    private fun key(accountSlotId: String): String {
        val safe = accountSlotId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "recent_ids_$safe"
    }

    fun load(context: Context, accountSlotId: String): List<String> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key(accountSlotId), null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
    }

    fun record(context: Context, accountSlotId: String, listingId: String): List<String> {
        val updated = recordMarketplaceRecentId(load(context, accountSlotId), listingId)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key(accountSlotId), json.encodeToString(updated))
            .apply()
        return updated
    }

    fun clear(context: Context, accountSlotId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(key(accountSlotId))
            .apply()
    }
}

object NexoMarketplaceLocationPrefsStore {
    private const val PREFS_NAME = "nexo_marketplace_location_prefs"

    private fun key(accountSlotId: String, suffix: String): String {
        val safe = accountSlotId.ifBlank { "default" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "${suffix}_$safe"
    }

    fun getLocation(context: Context, accountSlotId: String): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key(accountSlotId, "location"), "").orEmpty()
    }

    fun setLocation(context: Context, accountSlotId: String, location: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(key(accountSlotId, "location"), location.trim())
            .apply()
    }

    fun getDistanceKm(context: Context, accountSlotId: String): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(key(accountSlotId, "distance_km"), 25)
    }

    fun setDistanceKm(context: Context, accountSlotId: String, distanceKm: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(key(accountSlotId, "distance_km"), distanceKm.coerceAtLeast(0))
            .apply()
    }

    fun isLocalBannerDismissed(context: Context, accountSlotId: String): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(key(accountSlotId, "local_banner_dismissed"), false)
    }

    fun dismissLocalBanner(context: Context, accountSlotId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(key(accountSlotId, "local_banner_dismissed"), true)
            .apply()
    }
}
