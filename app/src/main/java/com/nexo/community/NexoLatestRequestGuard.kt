package com.nexo.community

import java.util.concurrent.atomic.AtomicLong

/**
 * Prevents an older asynchronous read from publishing after a newer read starts.
 * Keep one guard per independently refreshed UI resource.
 */
internal class NexoLatestRequestGuard {
    private val latestRequestId = AtomicLong(0L)

    fun begin(): Long = latestRequestId.incrementAndGet()

    fun isLatest(requestId: Long): Boolean =
        requestId != 0L && latestRequestId.get() == requestId
}
