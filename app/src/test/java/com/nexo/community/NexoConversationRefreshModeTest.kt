package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoConversationRefreshModeTest {
    @Test
    fun routineMessageRefreshSkipsConversationSettingsAndCollections() {
        val mode = NexoConversationRefreshMode.MESSAGES_ONLY

        assertFalse(mode.includeConversationSettings)
        assertFalse(mode.includeStarredAndPinned)
    }

    @Test
    fun fullRefreshIncludesConversationSettingsAndCollections() {
        val mode = NexoConversationRefreshMode.FULL

        assertTrue(mode.includeConversationSettings)
        assertTrue(mode.includeStarredAndPinned)
    }
}
