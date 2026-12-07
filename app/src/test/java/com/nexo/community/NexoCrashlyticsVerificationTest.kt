package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCrashlyticsVerificationTest {
    @Test
    fun onlyRealThrowableErrorsCreateNonFatalReports() {
        assertFalse(shouldReportNexoCrashlyticsNonFatal(null))
        assertTrue(shouldReportNexoCrashlyticsNonFatal(IllegalStateException("test")))
    }

    @Test
    fun allowsCrashlyticsVerificationOnlyForDebuggableBuilds() {
        assertTrue(isNexoDebuggableBuild(NEXO_DEBUGGABLE_APPLICATION_FLAG))
        assertTrue(isNexoDebuggableBuild(NEXO_DEBUGGABLE_APPLICATION_FLAG or 0x80))
        assertFalse(isNexoDebuggableBuild(0))
        assertFalse(isNexoDebuggableBuild(0x80))
    }

    @Test
    fun extractsOnlyStaticScreenVisibleLabels() {
        assertEquals("Home", resolveNexoCrashlyticsScreen("screen_visible", "screen=Home"))
        assertEquals(
            "OtherUserProfile",
            resolveNexoCrashlyticsScreen("screen_visible", "screen=OtherUserProfile")
        )
    }

    @Test
    fun rejectsDynamicScreenValuesAndNonScreenEvents() {
        assertNull(resolveNexoCrashlyticsScreen("action_tapped", "screen=Home"))
        assertNull(resolveNexoCrashlyticsScreen("screen_visible", "screen=Home/12345"))
        assertNull(resolveNexoCrashlyticsScreen("screen_visible", "screen=https://example.com"))
        assertNull(resolveNexoCrashlyticsScreen("screen_visible", "screen=unknown"))
    }
}
