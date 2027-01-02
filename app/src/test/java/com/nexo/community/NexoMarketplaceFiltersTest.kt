package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class NexoMarketplaceFiltersTest {

    private val sampleListings = listOf(
        NexoMarketplaceListing(
            id = "1",
            sellerUserId = "u1",
            title = "Free Desk Lamp",
            category = "Free",
            price = 0.0,
            createdAt = "2027-01-01T10:00:00Z"
        ),
        NexoMarketplaceListing(
            id = "2",
            sellerUserId = "u2",
            title = "Bluetooth Speaker",
            category = "Electronics",
            price = 850.0,
            createdAt = "2027-01-01T12:00:00Z"
        ),
        NexoMarketplaceListing(
            id = "3",
            sellerUserId = "u3",
            title = "Wooden Study Table",
            category = "Home",
            price = 4200.5,
            createdAt = "2027-01-01T11:00:00Z"
        ),
        NexoMarketplaceListing(
            id = "4",
            sellerUserId = "u4",
            title = "Used Scooter",
            category = "Vehicles",
            price = 65000.0,
            createdAt = "2027-01-01T13:00:00Z"
        ),
        NexoMarketplaceListing(
            id = "5",
            sellerUserId = "u5",
            title = "Freelance Design Role",
            category = "Jobs",
            price = null,
            createdAt = "2027-01-01T14:00:00Z"
        )
    )

    @Test
    fun `price filters select expected listings`() {
        assertEquals(
            listOf("1"),
            filterAndSortMarketplaceListings(sampleListings, NexoMarketplacePriceFilter.FREE, NexoMarketplaceSortOrder.NEWEST).map { it.id }
        )
        assertEquals(
            listOf("2", "1"),
            filterAndSortMarketplaceListings(sampleListings, NexoMarketplacePriceFilter.UNDER_1000, NexoMarketplaceSortOrder.NEWEST).map { it.id }
        )
        assertEquals(
            listOf("2", "3", "1"),
            filterAndSortMarketplaceListings(sampleListings, NexoMarketplacePriceFilter.UNDER_5000, NexoMarketplaceSortOrder.NEWEST).map { it.id }
        )
    }

    @Test
    fun `sort orders place null prices last for price sorts and respect newest`() {
        assertEquals(
            listOf("5", "4", "2", "3", "1"),
            filterAndSortMarketplaceListings(sampleListings, NexoMarketplacePriceFilter.ALL, NexoMarketplaceSortOrder.NEWEST).map { it.id }
        )
        assertEquals(
            listOf("1", "2", "3", "4", "5"),
            filterAndSortMarketplaceListings(sampleListings, NexoMarketplacePriceFilter.ALL, NexoMarketplaceSortOrder.PRICE_LOW_TO_HIGH).map { it.id }
        )
        assertEquals(
            listOf("4", "3", "2", "1", "5"),
            filterAndSortMarketplaceListings(sampleListings, NexoMarketplacePriceFilter.ALL, NexoMarketplaceSortOrder.PRICE_HIGH_TO_LOW).map { it.id }
        )
    }

    @Test
    fun `formatMarketplacePrice uses ASCII digits even under Bengali locale`() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale("bn", "BD"))
            assertEquals("Free", formatMarketplacePrice(0.0))
            assertEquals("Contact for price", formatMarketplacePrice(null))
            assertEquals("৳4,200", formatMarketplacePrice(4200.0))
            assertEquals("৳4,200.50", formatMarketplacePrice(4200.5))
            assertEquals("$99", formatMarketplacePrice(99.0, "USD"))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun `status labels and category normalization match database constraints`() {
        assertEquals("Available", marketplaceStatusBadgeLabel("active"))
        assertEquals("Pending", marketplaceStatusBadgeLabel("reserved"))
        assertEquals("Sold", marketplaceStatusBadgeLabel("sold"))
        assertEquals("Electronics", normalizeMarketplaceCategory(" electronics "))
        assertEquals("Other", normalizeMarketplaceCategory("UnknownCategory"))
        assertEquals(
            listOf("Vehicles", "Electronics", "Home", "Fashion", "Jobs", "Free", "Other"),
            NEXO_MARKETPLACE_CATEGORIES
        )
    }

    @Test
    fun `buildMarketplaceInquiryDraft formats and truncates cleanly`() {
        assertEquals("Hi, is this still available?", buildMarketplaceInquiryDraft("   "))
        assertEquals(
            "Hi, is \"Gaming Laptop\" still available?",
            buildMarketplaceInquiryDraft("  Gaming   Laptop ")
        )
        val longDraft = buildMarketplaceInquiryDraft("A".repeat(200))
        assertTrue(longDraft.length <= 120)
    }

    @Test
    fun `normalizeMarketplaceCategory recognizes expanded Facebook categories cleanly`() {
        assertEquals("Rentals", normalizeMarketplaceCategory(" rentals "))
        assertEquals("Womenswear", normalizeMarketplaceCategory("WOMENSWEAR"))
        assertEquals("Auto Parts", normalizeMarketplaceCategory("auto parts"))
        assertEquals("Patio & Garden", normalizeMarketplaceCategory("Patio & Garden"))
        assertEquals("Musical Instruments", normalizeMarketplaceCategory("musical instruments"))
        assertEquals("Other", normalizeMarketplaceCategory("not-a-category"))
        assertEquals(
            listOf("Vehicles", "Rentals", "Womenswear", "Menswear", "Furniture", "Electronics"),
            NEXO_MARKETPLACE_TOP_CATEGORIES
        )
    }

    @Test
    fun `formatMarketplaceCompareAtPrice displays strikethrough original only when higher than price`() {
        val base = sampleListings[1]
        assertEquals(
            "৳1,500",
            formatMarketplaceCompareAtPrice(base.copy(compareAtPrice = 1500.0))
        )
        assertNull(formatMarketplaceCompareAtPrice(base.copy(compareAtPrice = 850.0)))
        assertNull(formatMarketplaceCompareAtPrice(base.copy(compareAtPrice = 500.0)))
        assertNull(formatMarketplaceCompareAtPrice(base.copy(price = null, compareAtPrice = 1500.0)))
        assertNull(formatMarketplaceCompareAtPrice(base))
    }

    @Test
    fun `location helpers match nearby listings and filter local feed accurately`() {
        val dhakaListing = sampleListings[1].copy(locationText = "Dhanmondi, Dhaka")
        val sylhetListing = sampleListings[2].copy(locationText = "Sylhet")
        val noLocationListing = sampleListings[3].copy(locationText = null)

        assertTrue(isMarketplaceListingNearby(dhakaListing.locationText, "Dhaka, BD"))
        assertFalse(isMarketplaceListingNearby(sylhetListing.locationText, "Dhaka, BD"))
        assertFalse(isMarketplaceListingNearby(noLocationListing.locationText, "Dhaka, BD"))

        val localFiltered = filterLocalMarketplaceListings(
            listOf(dhakaListing, sylhetListing, noLocationListing),
            userLocation = "Dhaka"
        )
        assertEquals(listOf("2"), localFiltered.map { it.id })

        val fallbackWithLoc = filterLocalMarketplaceListings(
            listOf(dhakaListing, sylhetListing, noLocationListing),
            userLocation = ""
        )
        assertEquals(listOf("2", "3"), fallbackWithLoc.map { it.id })
    }

    @Test
    fun `recordMarketplaceRecentId prepends latest, deduplicates, and caps list size`() {
        var ids = listOf("l1", "l2", "l3")
        ids = recordMarketplaceRecentId(ids, "   ")
        assertEquals(listOf("l1", "l2", "l3"), ids)

        ids = recordMarketplaceRecentId(ids, "l2", maxItems = 3)
        assertEquals(listOf("l2", "l1", "l3"), ids)

        ids = recordMarketplaceRecentId(ids, "l4", maxItems = 3)
        assertEquals(listOf("l4", "l2", "l1"), ids)
    }
}
