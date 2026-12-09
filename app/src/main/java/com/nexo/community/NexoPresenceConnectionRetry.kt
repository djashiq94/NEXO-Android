package com.nexo.community

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Retries a transient initial presence-channel connection failure with a capped
 * delay schedule. Cancellation always escapes so foreground/account lifecycle
 * changes can stop the retry loop immediately.
 */
internal suspend fun <T> connectNexoPresenceWithRetry(
    retryDelaysMs: List<Long>,
    connect: suspend () -> T,
    onRetry: (attempt: Int, delayMs: Long, error: Exception) -> Unit = { _, _, _ -> },
    pause: suspend (Long) -> Unit = { delay(it) }
): T {
    require(retryDelaysMs.isNotEmpty()) { "At least one retry delay is required." }
    require(retryDelaysMs.all { it > 0L }) { "Retry delays must be positive." }

    var retryIndex = 0
    while (true) {
        try {
            return connect()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val retryDelayMs = retryDelaysMs[retryIndex]
            try {
                onRetry(retryIndex + 1, retryDelayMs, error)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Diagnostics are best-effort and must not stop presence recovery.
            }
            pause(retryDelayMs)
            if (retryIndex < retryDelaysMs.lastIndex) retryIndex += 1
        }
    }
}
