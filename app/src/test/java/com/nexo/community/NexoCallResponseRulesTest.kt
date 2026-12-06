package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoCallResponseRulesTest {
    @Test
    fun explicitServerRejectionAlwaysWinsOverAnAvailableProviderToken() {
        assertFalse(
            isNexoCallActionAccepted(
                action = "start",
                serverSuccess = false,
                tokenPresent = true
            )
        )
        assertFalse(
            isNexoCallActionAccepted(
                action = "join",
                serverSuccess = false,
                tokenPresent = true
            )
        )
    }

    @Test
    fun omittedSuccessFlagRetainsTokenFallbackForStartAndJoin() {
        assertTrue(
            isNexoCallActionAccepted(
                action = "start",
                serverSuccess = null,
                tokenPresent = true
            )
        )
        assertTrue(
            isNexoCallActionAccepted(
                action = "join",
                serverSuccess = null,
                tokenPresent = true
            )
        )
    }

    @Test
    fun startAndJoinRequireProviderTokensEvenWhenServerSaysSuccess() {
        assertFalse(
            isNexoCallActionAccepted(
                action = "start",
                serverSuccess = true,
                tokenPresent = false
            )
        )
        assertFalse(
            isNexoCallActionAccepted(
                action = "join",
                serverSuccess = true,
                tokenPresent = false
            )
        )
    }

    @Test
    fun explicitSuccessAcceptsNonTokenCallActions() {
        assertTrue(
            isNexoCallActionAccepted(
                action = "decline",
                serverSuccess = true,
                tokenPresent = false
            )
        )
        assertTrue(
            isNexoCallActionAccepted(
                action = "end",
                serverSuccess = true,
                tokenPresent = false
            )
        )
        assertTrue(
            isNexoCallActionAccepted(
                action = "cancel",
                serverSuccess = true,
                tokenPresent = false
            )
        )
    }

    @Test
    fun unknownCallActionIsNeverAccepted() {
        assertFalse(
            isNexoCallActionAccepted(
                action = "unexpected",
                serverSuccess = true,
                tokenPresent = true
            )
        )
    }

    @Test
    fun missingSuccessDoesNotAcceptNonTokenCallActions() {
        assertFalse(
            isNexoCallActionAccepted(
                action = "decline",
                serverSuccess = null,
                tokenPresent = false
            )
        )
        assertFalse(
            isNexoCallActionAccepted(
                action = "end",
                serverSuccess = null,
                tokenPresent = false
            )
        )
    }
}
