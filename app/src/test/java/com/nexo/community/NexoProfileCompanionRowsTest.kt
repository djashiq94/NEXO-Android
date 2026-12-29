package com.nexo.community

import org.junit.Assert.assertEquals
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
}
