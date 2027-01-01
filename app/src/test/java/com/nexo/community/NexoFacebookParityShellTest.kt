package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoFacebookParityShellTest {

    @Test
    fun themeModeResolvesDarkFlagFromSystemAndExplicitModes() {
        assertTrue(NexoThemeMode.SYSTEM.resolveIsDark(systemDark = true))
        assertFalse(NexoThemeMode.SYSTEM.resolveIsDark(systemDark = false))
        assertTrue(NexoThemeMode.DARK.resolveIsDark(systemDark = false))
        assertFalse(NexoThemeMode.LIGHT.resolveIsDark(systemDark = true))
    }

    @Test
    fun themeModeFromStorageKeyFallsBackSafelyToSystem() {
        assertEquals(NexoThemeMode.SYSTEM, NexoThemeMode.fromKey(null))
        assertEquals(NexoThemeMode.SYSTEM, NexoThemeMode.fromKey(""))
        assertEquals(NexoThemeMode.SYSTEM, NexoThemeMode.fromKey("unknown_mode"))
        assertEquals(NexoThemeMode.DARK, NexoThemeMode.fromKey("dark"))
        assertEquals(NexoThemeMode.LIGHT, NexoThemeMode.fromKey("LIGHT"))
    }

    @Test
    fun globalSearchNormalizesQueryAndScopeSafely() {
        assertNull(normalizeNexoGlobalSearchQuery("   "))
        assertNull(normalizeNexoGlobalSearchQuery("a"))
        assertEquals("dhaka", normalizeNexoGlobalSearchQuery("  dhaka  "))
        assertEquals(120, normalizeNexoGlobalSearchQuery("x".repeat(200))?.length)

        assertEquals(NexoSearchScope.ALL, NexoSearchScope.fromKey("invalid"))
        assertEquals(NexoSearchScope.PEOPLE, NexoSearchScope.fromKey("people"))
        assertEquals(NexoSearchScope.MARKETPLACE, NexoSearchScope.fromKey("marketplace"))
    }

    @Test
    fun recentSearchHistoryDeduplicatesAndCapsAtTen() {
        var history = emptyList<String>()
        for (i in 1..12) {
            history = addNexoRecentSearch(history, "query $i")
        }
        assertEquals(10, history.size)
        assertEquals("query 12", history.first())

        history = addNexoRecentSearch(history, "QUERY 5")
        assertEquals(10, history.size)
        assertEquals("QUERY 5", history.first())
        assertEquals(1, history.count { it.equals("query 5", ignoreCase = true) })
    }

    @Test
    fun quickCreateActionsExposeCoreFacebookAndMessengerFlows() {
        val actions = NexoQuickCreateAction.entries
        assertTrue(actions.contains(NexoQuickCreateAction.POST))
        assertTrue(actions.contains(NexoQuickCreateAction.STORY))
        assertTrue(actions.contains(NexoQuickCreateAction.REEL))
        assertTrue(actions.contains(NexoQuickCreateAction.LIVE_VIDEO))
        assertTrue(actions.contains(NexoQuickCreateAction.EVENT))
        assertTrue(actions.contains(NexoQuickCreateAction.PAGE))
        assertTrue(actions.contains(NexoQuickCreateAction.MARKETPLACE_LISTING))
        assertTrue(actions.contains(NexoQuickCreateAction.NEW_CHAT))
        assertTrue(actions.contains(NexoQuickCreateAction.GROUP))
    }
}
