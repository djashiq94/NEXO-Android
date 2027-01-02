package com.nexo.community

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
    return NEXO_MARKETPLACE_CATEGORIES.firstOrNull { it.equals(trimmed, ignoreCase = true) } ?: "Other"
}

fun buildMarketplaceInquiryDraft(listingTitle: String): String {
    val clean = listingTitle.trim().replace(Regex("\\s+"), " ").take(80)
    return if (clean.isBlank()) {
        "Hi, is this still available?"
    } else {
        "Hi, is \"$clean\" still available?"
    }
}
