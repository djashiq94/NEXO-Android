package com.nexo.community

/**
 * Tracks whether a Realtime channel has successfully joined before. A later
 * transition back to SUBSCRIBED means changes may have been missed while offline
 * and the screen should reconcile its server-backed state once.
 */
internal data class NexoRealtimeReconnectState(
    val hasSubscribed: Boolean = false,
    val reconnectPending: Boolean = false
) {
    data class Transition(
        val state: NexoRealtimeReconnectState,
        val shouldReconcile: Boolean
    )

    fun onChannelSubscriptionChanged(isSubscribed: Boolean): Transition {
        if (isSubscribed) {
            val reconcile = hasSubscribed && reconnectPending
            return Transition(
                state = copy(hasSubscribed = true, reconnectPending = false),
                shouldReconcile = reconcile
            )
        }

        return Transition(
            state = if (hasSubscribed) copy(reconnectPending = true) else this,
            shouldReconcile = false
        )
    }
}

internal fun shouldRestartNexoRealtimeChannel(
    hasEverSubscribed: Boolean,
    isCurrentlySubscribed: Boolean
): Boolean = hasEverSubscribed && !isCurrentlySubscribed
