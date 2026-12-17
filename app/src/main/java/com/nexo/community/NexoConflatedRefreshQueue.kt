package com.nexo.community

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay

internal const val NEXO_REALTIME_REFRESH_QUIET_PERIOD_MS = 300L

/**
 * Serially processes conflated refresh requests after a quiet window.
 *
 * Requests arriving during the quiet window collapse into one refresh. Requests
 * arriving while [refresh] is suspended remain as one pending follow-up, so
 * refresh operations never overlap and event bursts cannot create an unbounded
 * backlog of database reads.
 */
internal suspend fun collectNexoConflatedRefreshRequests(
    requests: ReceiveChannel<Unit>,
    quietPeriodMs: Long,
    refresh: suspend () -> Unit
) {
    require(quietPeriodMs >= 0L) { "Quiet period cannot be negative." }

    for (ignored in requests) {
        delay(quietPeriodMs)
        while (requests.tryReceive().isSuccess) {
            delay(quietPeriodMs)
        }
        refresh()
    }
}
