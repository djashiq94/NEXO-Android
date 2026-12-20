package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoAppwriteSettingsTest {
    @Test
    fun missingProjectIdLeavesEvaluationClientDisabled() {
        val settings = NexoAppwriteSettings.from(
            endpoint = null,
            projectId = null
        )

        assertEquals(NexoAppwriteSettings.DEFAULT_ENDPOINT, settings.endpoint)
        assertEquals("", settings.projectId)
        assertFalse(settings.isConfigured)
    }

    @Test
    fun configuredProjectUsesTrimmedEndpointAndProjectId() {
        val settings = NexoAppwriteSettings.from(
            endpoint = " https://cloud.appwrite.io/v1 ",
            projectId = " nexo-evaluation "
        )

        assertEquals("https://cloud.appwrite.io/v1", settings.endpoint)
        assertEquals("nexo-evaluation", settings.projectId)
        assertTrue(settings.isConfigured)
    }

    @Test
    fun blankEndpointFallsBackToOfficialCloudEndpoint() {
        val settings = NexoAppwriteSettings.from(
            endpoint = "  ",
            projectId = "nexo-evaluation"
        )

        assertEquals(NexoAppwriteSettings.DEFAULT_ENDPOINT, settings.endpoint)
        assertTrue(settings.isConfigured)
    }
}
