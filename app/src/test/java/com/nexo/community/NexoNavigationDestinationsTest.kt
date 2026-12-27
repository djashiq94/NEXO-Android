package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoNavigationDestinationsTest {

    @Test
    fun phoneNavigationContainsExactlyFiveApprovedPrimaryDestinations() {
        assertEquals(
            listOf(
                NexoTab.Home,
                NexoTab.Videos,
                NexoTab.Groups,
                NexoTab.Messages,
                NexoTab.Profile
            ),
            NexoPhonePrimaryDestinations
        )
        assertEquals(5, NexoPhonePrimaryDestinations.distinct().size)
    }

    @Test
    fun secondaryDestinationsRemainInDrawerAndOutsidePhonePrimaryBar() {
        assertEquals(
            listOf(
                NexoTab.Discover,
                NexoTab.Friends,
                NexoTab.Channels,
                NexoTab.Marketplace,
                NexoTab.Notifications,
                NexoTab.Settings
            ),
            NexoDrawerSecondaryDestinations
        )
        assertEquals(
            listOf(
                NexoTab.Discover,
                NexoTab.Friends,
                NexoTab.Channels,
                NexoTab.Marketplace,
                NexoTab.Profile,
                NexoTab.Messages,
                NexoTab.Notifications,
                NexoTab.Settings
            ),
            NexoDrawerDestinations
        )
        assertTrue(
            NexoPhonePrimaryDestinations.none { it in NexoDrawerSecondaryDestinations }
        )
    }
}
