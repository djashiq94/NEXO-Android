package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoPostBackgroundStylesTest {
    @Test
    fun backgroundPresetIdsAreUniqueAndNonBlank() {
        val ids = NexoPostBackgroundStyles.presets.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it.isNotBlank() })
    }

    @Test
    fun everyServerAllowedBackgroundHasAUiPreset() {
        assertEquals(
            setOf("sunset", "ocean", "violet", "mint", "rose", "midnight"),
            NexoPostBackgroundStyles.ids
        )
    }

    @Test
    fun unknownBackgroundDoesNotResolveToAnArbitraryPreset() {
        assertEquals(null, NexoPostBackgroundStyles.find("unknown"))
        assertNotNull(NexoPostBackgroundStyles.find("ocean"))
    }
}
