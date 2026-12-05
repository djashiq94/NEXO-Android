package com.nexo.community

import java.util.concurrent.atomic.AtomicBoolean

/**
 * One-shot guard for ending a RealtimeKit-backed call. SDK callbacks such as
 * join failure, leave completion, timeout and UI launch failure may race; only
 * the first caller should perform local/network cleanup.
 */
internal class NexoCallFinishGate(
    private val cleanup: () -> Unit
) {
    private val finished = AtomicBoolean(false)

    val isFinished: Boolean
        get() = finished.get()

    fun finish(): Boolean {
        if (!finished.compareAndSet(false, true)) return false
        cleanup()
        return true
    }
}
