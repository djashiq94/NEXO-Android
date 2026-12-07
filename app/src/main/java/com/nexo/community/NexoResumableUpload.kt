package com.nexo.community

import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Retries bounded operations only for transient network failures.
 *
 * Operations passed here must be safe to repeat. Storage callers must reuse the same
 * local file and object path; RPC callers must use an idempotent server operation.
 * Permanent HTTP errors and coroutine cancellation are propagated immediately.
 */
internal suspend fun <T> retryNexoTransientOperation(
    maxAttempts: Int = 3,
    initialDelayMillis: Long = 500L,
    onRetry: (nextAttempt: Int, error: Exception) -> Unit = { _, _ -> },
    operation: suspend () -> T
): T {
    require(maxAttempts in 1..5) { "Retry attempts must be between 1 and 5." }
    require(initialDelayMillis in 0L..5_000L) { "Retry delay is outside the supported range." }

    var attempt = 1
    while (true) {
        try {
            return operation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (attempt >= maxAttempts || !error.isRetryableNexoTransientFailure()) throw error
            onRetry(attempt + 1, error)
            val multiplier = 1L shl (attempt - 1).coerceAtMost(3)
            delay((initialDelayMillis * multiplier).coerceAtMost(10_000L))
            attempt += 1
        }
    }
}

/**
 * Storage compatibility wrapper. The upload call must retain its original object path
 * and local file for every retry so the resumable session can continue safely.
 */
internal suspend fun <T> retryNexoResumableUpload(
    maxAttempts: Int = 3,
    initialDelayMillis: Long = 500L,
    operation: suspend () -> T
): T = retryNexoTransientOperation(
    maxAttempts = maxAttempts,
    initialDelayMillis = initialDelayMillis,
    operation = operation
)

private fun Exception.isRetryableNexoTransientFailure(): Boolean {
    if (this is IOException) return true
    val response = this as? ResponseException ?: return false
    val status = response.response.status.value
    return status == 408 || status == 429 || status in 500..599
}
