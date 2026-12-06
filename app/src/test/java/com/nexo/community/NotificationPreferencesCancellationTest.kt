package com.nexo.community

import java.util.concurrent.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreferencesCancellationTest {
    @Test
    fun cancelledPreferenceRequestPropagatesOriginalCancellation() = runBlocking {
        val cancellation = CancellationException("preference request cancelled")

        val thrown = try {
            executeNotificationPreferencesRequest("Preferences unavailable.") {
                throw cancellation
            }
            null
        } catch (error: CancellationException) {
            error
        }

        assertSame(cancellation, thrown)
    }

    @Test
    fun ordinaryPreferenceFailureReturnsSafeFallback() = runBlocking {
        val result = executeNotificationPreferencesRequest("Preferences unavailable.") {
            throw IllegalStateException("private backend detail")
        }

        assertFalse(result.success)
        assertEquals("Preferences unavailable.", result.error)
        assertTrue(result.data == null)
    }

    @Test
    fun successfulPreferenceRequestReturnsLoadedValues() = runBlocking {
        val expected = NexoNotificationPreferences(
            messagesEnabled = false,
            quietHoursEnabled = true,
            quietHoursStart = "22:00",
            quietHoursEnd = "07:00",
            timezone = "Asia/Kolkata"
        )

        val result = executeNotificationPreferencesRequest("Preferences unavailable.") {
            expected
        }

        assertTrue(result.success)
        assertEquals(expected, result.data)
    }
}
