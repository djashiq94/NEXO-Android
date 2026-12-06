package com.nexo.community

internal data class NexoDraftMessageSendKey(
    val clientMessageId: String,
    val body: String
)

/**
 * Reuses an idempotency key only when retrying the exact same text payload.
 * A changed draft must get a fresh key or the server correctly rejects it as
 * an attempt to reuse one key for different message content.
 */
internal fun resolveNexoDraftMessageSendKey(
    currentClientMessageId: String,
    previousBody: String?,
    nextBody: String,
    newClientMessageId: String
): NexoDraftMessageSendKey =
    if (previousBody == nextBody) {
        NexoDraftMessageSendKey(currentClientMessageId, nextBody)
    } else {
        NexoDraftMessageSendKey(newClientMessageId, nextBody)
    }
