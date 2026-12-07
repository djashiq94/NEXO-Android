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
    fun callLaunchFailureDetailOmitsExceptionMessagesAndRequestData() {
        val error = IllegalArgumentException(
            "https://example.invalid/call?access_token=private.jwt.value&message=private"
        )

        val detail = buildNexoCallLaunchFailureDetail("audio", error)

        assertEquals(
            "call_type=audio; exception_type=IllegalArgumentException",
            detail
        )
        assertFalse(detail.contains("access_token"))
        assertFalse(detail.contains("private"))
        assertEquals(
            "call_type=unknown; exception_type=IllegalArgumentException",
            buildNexoCallLaunchFailureDetail("unexpected;token=private", error)
        )
    }

    @Test
    fun callSdkFailureDetailUsesOnlyAllowlistedStageAndOmitsProviderData() {
        val initialization = buildNexoCallSdkFailureDetail("initialization")
        assertEquals(
            "stage=initialization; provider_error_details=omitted",
            initialization
        )
        val roomJoin = buildNexoCallSdkFailureDetail("room_join")
        assertEquals("stage=room_join; provider_error_details=omitted", roomJoin)
        val unexpected = buildNexoCallSdkFailureDetail(
            "room_join; token=private https://example.invalid/session"
        )
        assertEquals("stage=unknown; provider_error_details=omitted", unexpected)
        assertFalse(unexpected.contains("private"))
        assertFalse(unexpected.contains("https"))
        assertFalse(unexpected.contains("token"))
    }

    @Test
    fun sdkLogSanitizerRemovesUrlsCredentialsAndMemberIdentifiers() {
        val raw = "RealtimeKit request https://realtime.cloudflare.com/v1/rooms/private-id?token=secret " +
            "Authorization=Bearer private.jwt.value user_id=member-123 email=person@example.invalid"
        val safe = sanitizeNexoSdkLogLine(raw)

        assertTrue(safe.contains("[REDACTED_URL]"))
        assertTrue(safe.contains("Authorization=[REDACTED]"))
        assertTrue(safe.contains("user_id=[REDACTED]"))
        assertTrue(safe.contains("email=[REDACTED]"))
        assertFalse(safe.contains("realtime.cloudflare.com"))
        assertFalse(safe.contains("private-id"))
        assertFalse(safe.contains("secret"))
        assertFalse(safe.contains("member-123"))
        assertFalse(safe.contains("person@example.invalid"))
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
