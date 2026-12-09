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
        val shouldReconcile: Boolean,
        val shouldRestartChannel: Boolean
    )

    fun onChannelSubscriptionChanged(isSubscribed: Boolean): Transition {
        if (isSubscribed) {
            val reconcile = hasSubscribed && reconnectPending
            return Transition(
                state = copy(hasSubscribed = true, reconnectPending = false),
                shouldReconcile = reconcile,
                shouldRestartChannel = false
            )
        }

        val shouldRestart = hasSubscribed && !reconnectPending
        return Transition(
            state = if (hasSubscribed) copy(reconnectPending = true) else this,
            shouldReconcile = false,
            shouldRestartChannel = shouldRestart
        )
    }
}
