package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoAppwriteAccountsTest {
    @Test
    fun mapsMultipleSessionsAndMarksOnlyTheActiveAccount() {
        val state = mapNexoAppwriteAccountState(
            activeSessionId = "session-work",
            sessions = listOf(
                NexoAppwriteSessionDescriptor(
                    sessionId = "session-personal",
                    userId = "user-1",
                    userName = "Personal",
                    expiresAt = "2027-01-01T00:00:00.000+00:00",
                    provider = "email"
                ),
                NexoAppwriteSessionDescriptor(
                    sessionId = "session-work",
                    userId = "user-2",
                    userName = "Work",
                    expiresAt = "2027-01-02T00:00:00.000+00:00",
                    provider = "email"
                )
            )
        )

        assertEquals("session-work", state.activeSessionId)
        assertEquals(2, state.accounts.size)
        assertEquals(listOf("user-1", "user-2"), state.accounts.map { it.userId })
        assertFalse(state.accounts[0].isActive)
        assertTrue(state.accounts[1].isActive)
        assertTrue(state.hasActiveAccount)
    }

    @Test
    fun emptyDeviceHasNoActiveAccount() {
        val state = mapNexoAppwriteAccountState(
            activeSessionId = "",
            sessions = emptyList()
        )

        assertTrue(state.accounts.isEmpty())
        assertFalse(state.hasActiveAccount)
    }

    @Test
    fun unmatchedActiveSessionDoesNotMarkAnotherAccountActive() {
        val state = mapNexoAppwriteAccountState(
            activeSessionId = "missing-session",
            sessions = listOf(
                NexoAppwriteSessionDescriptor(
                    sessionId = "session-1",
                    userId = "user-1",
                    userName = "Member",
                    expiresAt = "",
                    provider = "email"
                )
            )
        )

        assertFalse(state.accounts.single().isActive)
        assertFalse(state.hasActiveAccount)
    }
}
