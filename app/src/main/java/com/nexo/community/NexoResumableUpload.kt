package com.nexo.community

import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Retries only failures that can reasonably recover without changing the storage path.
 * The caller must reuse the same local file and object path for every attempt so the
 * Supabase resumable-upload session can continue instead of creating duplicate objects.
 */
internal suspend fun <T> retryNexoResumableUpload(
    maxAttempts: Int = 3,
    initialDelayMillis: Long = 500L,
    operation: suspend () -> T
): T {
    require(maxAttempts in 1..5) { "Upload retry attempts must be between 1 and 5." }
    require(initialDelayMillis in 0L..5_000L) { "Upload retry delay is outside the supported range." }

    var attempt = 1
    while (true) {
        try {
            return operation()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (attempt >= maxAttempts || !error.isRetryableNexoUploadFailure()) throw error
            val multiplier = 1L shl (attempt - 1).coerceAtMost(3)
            delay((initialDelayMillis * multiplier).coerceAtMost(10_000L))
            attempt += 1
        }
    }
}

private fun Exception.isRetryableNexoUploadFailure(): Boolean {
    if (this is IOException) return true
    val response = this as? ResponseException ?: return false
    val status = response.response.status.value
    return status == 408 || status == 429 || status in 500..599
}
