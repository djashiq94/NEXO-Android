package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCrashlyticsVerificationTest {
    @Test
    fun allowsCrashlyticsVerificationOnlyForDebuggableBuilds() {
        assertTrue(isNexoDebuggableBuild(NEXO_DEBUGGABLE_APPLICATION_FLAG))
        assertTrue(isNexoDebuggableBuild(NEXO_DEBUGGABLE_APPLICATION_FLAG or 0x80))
        assertFalse(isNexoDebuggableBuild(0))
        assertFalse(isNexoDebuggableBuild(0x80))
    }
}
