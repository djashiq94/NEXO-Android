package com.nexo.community

import org.junit.Assert.assertEquals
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
}
