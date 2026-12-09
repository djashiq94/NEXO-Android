package com.nexo.community

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoTypingBroadcastStateTest {
    @Test
    fun typingStartedBeforeSubscriptionIsBroadcastWhenChannelBecomesReady() {
        val typingBeforeSubscribe = NexoTypingBroadcastState()
            .onDraftChanged(isNonBlank = true)

        assertFalse(typingBeforeSubscribe.shouldBroadcast)

        val subscribed = typingBeforeSubscribe.onChannelReady(isReady = true)
        assertTrue(subscribed.shouldBroadcast)
    }

    @Test
    fun clearingDraftBeforeSubscriptionPreventsStaleTypingBroadcast() {
        val clearedBeforeSubscribe = NexoTypingBroadcastState()
            .onDraftChanged(isNonBlank = true)
            .onDraftChanged(isNonBlank = false)
            .onChannelReady(isReady = true)

        assertFalse(clearedBeforeSubscribe.shouldBroadcast)
    }

    @Test
    fun activeDraftResumesAfterRealtimeReconnect() {
        val connected = NexoTypingBroadcastState()
            .onDraftChanged(isNonBlank = true)
            .onChannelReady(isReady = true)
        assertTrue(connected.shouldBroadcast)

        val disconnected = connected.onChannelReady(isReady = false)
        assertFalse(disconnected.shouldBroadcast)

        val reconnected = disconnected.onChannelReady(isReady = true)
        assertTrue(reconnected.shouldBroadcast)
    }

    @Test
    fun connectingStateDoesNotTriggerReconnectBeforeFirstSubscription() {
        assertFalse(
            shouldReconnectNexoTypingChannel(
                hasEverSubscribed = false,
                isCurrentlySubscribed = false
            )
        )
    }

    @Test
    fun channelDropAfterSuccessfulSubscriptionTriggersReconnect() {
        assertTrue(
            shouldReconnectNexoTypingChannel(
                hasEverSubscribed = true,
                isCurrentlySubscribed = false
            )
        )
    }

    @Test
    fun healthySubscribedChannelDoesNotTriggerReconnect() {
        assertFalse(
            shouldReconnectNexoTypingChannel(
                hasEverSubscribed = true,
                isCurrentlySubscribed = true
            )
        )
    }

    @Test
    fun emptyDraftNeverBroadcastsEvenWhenChannelIsReady() {
        val state = NexoTypingBroadcastState()
            .onChannelReady(isReady = true)

        assertFalse(state.shouldBroadcast)
    }
}
