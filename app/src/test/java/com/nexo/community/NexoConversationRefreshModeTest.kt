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
    fun fullRefreshSkipsStarredAndPinnedReadsForAnEmptyMessagePage() {
        assertFalse(
            shouldLoadNexoConversationCollections(
                NexoConversationRefreshMode.FULL,
                loadedMessageCount = 0
            )
        )
    }

    @Test
    fun fullRefreshLoadsStarredAndPinnedForAnonEmptyMessagePage() {
        assertTrue(
            shouldLoadNexoConversationCollections(
                NexoConversationRefreshMode.FULL,
                loadedMessageCount = 1
            )
        )
    }

    @Test
    fun routineRefreshNeverLoadsStarredAndPinnedCollections() {
        assertFalse(
            shouldLoadNexoConversationCollections(
                NexoConversationRefreshMode.MESSAGES_ONLY,
                loadedMessageCount = 100
            )
        )
    }


    @Test
    fun fullRefreshIncludesConversationSettingsAndCollections() {
        val mode = NexoConversationRefreshMode.FULL

        assertTrue(mode.includeConversationSettings)
        assertTrue(mode.includeStarredAndPinned)
    }
}
