package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoRealtimeReconnectStateTest {
    @Test
    fun initialJoinDoesNotTriggerReconnectReconciliation() {
        val initial = NexoRealtimeReconnectState()
            .onChannelSubscriptionChanged(isSubscribed = false)
            .state
        val joined = initial.onChannelSubscriptionChanged(isSubscribed = true)

        assertTrue(joined.state.hasSubscribed)
        assertFalse(joined.state.reconnectPending)
        assertFalse(joined.shouldReconcile)
    }

    @Test
    fun reconnectAfterAnEstablishedSubscriptionRequestsOneReconciliation() {
        val joined = NexoRealtimeReconnectState()
            .onChannelSubscriptionChanged(isSubscribed = true)
            .state
        val disconnectedTransition =
            joined.onChannelSubscriptionChanged(isSubscribed = false)
        val disconnected = disconnectedTransition.state
        val rejoined = disconnected.onChannelSubscriptionChanged(isSubscribed = true)

        assertTrue(rejoined.shouldReconcile)
        assertFalse(rejoined.state.reconnectPending)
        assertFalse(
            rejoined.state.onChannelSubscriptionChanged(isSubscribed = true).shouldReconcile
        )
    }

    @Test
    fun repeatedDisconnectedStatusesKeepOnlyOnePendingReconciliation() {
        val joined = NexoRealtimeReconnectState()
            .onChannelSubscriptionChanged(isSubscribed = true)
            .state
        val firstDisconnect = joined.onChannelSubscriptionChanged(isSubscribed = false)
        val secondDisconnect = firstDisconnect.state.onChannelSubscriptionChanged(isSubscribed = false)

        assertFalse(firstDisconnect.shouldReconcile)
        assertFalse(secondDisconnect.shouldReconcile)
        assertTrue(secondDisconnect.state.reconnectPending)
        assertTrue(
            secondDisconnect.state.onChannelSubscriptionChanged(isSubscribed = true).shouldReconcile
        )
    }

    @Test
    fun channelRestartRequiresAnEarlierSuccessfulSubscription() {
        assertFalse(
            shouldRestartNexoRealtimeChannel(
                hasEverSubscribed = false,
                isCurrentlySubscribed = false
            )
        )
        assertTrue(
            shouldRestartNexoRealtimeChannel(
                hasEverSubscribed = true,
                isCurrentlySubscribed = false
            )
        )
        assertFalse(
            shouldRestartNexoRealtimeChannel(
                hasEverSubscribed = true,
                isCurrentlySubscribed = true
            )
        )
    }

    @Test
    fun failedInitialJoinNeverSchedulesReconnectReconciliation() {
        val state = NexoRealtimeReconnectState()
            .onChannelSubscriptionChanged(isSubscribed = false)
            .state
            .onChannelSubscriptionChanged(isSubscribed = false)
            .state

        assertFalse(state.hasSubscribed)
        assertFalse(state.reconnectPending)
        assertFalse(state.onChannelSubscriptionChanged(isSubscribed = true).shouldReconcile)
        assertFalse(state.onChannelSubscriptionChanged(isSubscribed = false).shouldReconcile)
    }
}
