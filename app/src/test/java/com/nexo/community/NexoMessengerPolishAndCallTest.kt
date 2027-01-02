package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoMessengerPolishAndCallTest {

    @Test
    fun `presence visual status maps active, busy, and offline accurately`() {
        assertEquals(NexoPresenceVisualStatus.ACTIVE, resolvePresenceVisualStatus(isOnline = true, isBusy = false))
        assertEquals(NexoPresenceVisualStatus.BUSY, resolvePresenceVisualStatus(isOnline = true, isBusy = true))
        assertEquals(NexoPresenceVisualStatus.BUSY, resolvePresenceVisualStatus(isOnline = false, isBusy = true))
        assertEquals(NexoPresenceVisualStatus.OFFLINE, resolvePresenceVisualStatus(isOnline = false, isBusy = false))
        assertEquals(NexoPresenceVisualStatus.OFFLINE, resolvePresenceVisualStatus(isOnline = null, isBusy = false))
    }

    @Test
    fun `computeAvatarInitials handles multi-word, single-word, and blank names`() {
        assertEquals("AR", computeAvatarInitials("Ashiqur Rahman"))
        assertEquals("OP", computeAvatarInitials("Opu"))
        assertEquals("N", computeAvatarInitials("   "))
        assertEquals("N", computeAvatarInitials(null))
    }

    @Test
    fun `formatMessengerCallTimer formats mm ss and hh mm ss cleanly`() {
        assertEquals("00:00", formatMessengerCallTimer(0))
        assertEquals("00:00", formatMessengerCallTimer(-5))
        assertEquals("00:42", formatMessengerCallTimer(42))
        assertEquals("03:07", formatMessengerCallTimer(187))
        assertEquals("1:02:05", formatMessengerCallTimer(3725))
    }

    @Test
    fun `shouldShowJumpToNewestButton is false when already at bottom even with few messages`() {
        // 5 messages all visible on screen: lastVisible=5, total=6 -> NOT scrolled up!
        assertFalse(shouldShowJumpToNewestButton(lastVisibleIndex = 5, totalItemsCount = 6))
        assertFalse(shouldShowJumpToNewestButton(lastVisibleIndex = 4, totalItemsCount = 6))
        assertFalse(shouldShowJumpToNewestButton(lastVisibleIndex = 0, totalItemsCount = 0))
        // Scrolled up by 3+ items -> show jump button!
        assertTrue(shouldShowJumpToNewestButton(lastVisibleIndex = 2, totalItemsCount = 10))
    }

    @Test
    fun `formatVanishModeStatusLabel maps timer seconds to clean labels`() {
        assertEquals("Off", formatVanishModeStatusLabel(0))
        assertEquals("24h", formatVanishModeStatusLabel(86400))
        assertEquals("7d", formatVanishModeStatusLabel(604800))
        assertEquals("90d", formatVanishModeStatusLabel(7776000))
    }
}
