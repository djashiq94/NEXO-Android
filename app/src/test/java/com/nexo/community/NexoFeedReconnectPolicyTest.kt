package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoFeedReconnectPolicyTest {
    @Test
    fun retriesFailedSectionWhenConnectivityReturns() {
        assertTrue(
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = false,
                isNetworkAvailable = true,
                hasError = true,
                initialLoadPending = false
            )
        )
    }

    @Test
    fun restartsAnInitialLoadStillPendingWhenConnectivityReturns() {
        assertTrue(
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = false,
                isNetworkAvailable = true,
                hasError = false,
                initialLoadPending = true
            )
        )
    }

    @Test
    fun doesNotRetryWhenAlreadyOnlineAtComposition() {
        assertFalse(
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = true,
                isNetworkAvailable = true,
                hasError = true,
                initialLoadPending = true
            )
        )
    }

    @Test
    fun doesNotRetryAHealthySectionOnReconnect() {
        assertFalse(
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = false,
                isNetworkAvailable = true,
                hasError = false,
                initialLoadPending = false
            )
        )
    }

    @Test
    fun doesNotRetryWhileStillOfflineOrWhenGoingOffline() {
        assertFalse(
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = false,
                isNetworkAvailable = false,
                hasError = true,
                initialLoadPending = true
            )
        )
        assertFalse(
            shouldRetryNexoSectionAfterReconnect(
                wasNetworkAvailable = true,
                isNetworkAvailable = false,
                hasError = true,
                initialLoadPending = true
            )
        )
    }
}
