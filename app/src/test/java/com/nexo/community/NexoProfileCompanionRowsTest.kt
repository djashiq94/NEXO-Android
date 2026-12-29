package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NexoProfileCompanionRowsTest {
    @Test
    fun missingPrivateInfoProducesAnEmptyOwnerScopedValue() {
        val fallback = emptyNexoPrivateInfo("member-123")

        assertEquals("member-123", fallback.userId)
        assertNull(fallback.dateOfBirth)
        assertNull(fallback.gender)
        assertNull(fallback.education)
        assertNull(fallback.workplace)
        assertNull(fallback.mobileNumber)
    }

    @Test
    fun missingPrivacyRowUsesTheDocumentedOwnerDefaults() {
        val fallback = defaultNexoProfilePrivacy("member-456")

        assertEquals("member-456", fallback.userId)
        assertEquals("friends", fallback.profileVisibility)
        assertEquals("only_me", fallback.dobVisibility)
        assertEquals("friends", fallback.friendListVisibility)
        assertEquals("friends", fallback.onlineStatusVisibility)
        assertEquals("friends", fallback.lastActiveVisibility)
        assertFalse(fallback.profileLocked)
        assertFalse(fallback.allowNameDiscovery)
        assertFalse(fallback.allowUsernameDiscovery)
    }
}
