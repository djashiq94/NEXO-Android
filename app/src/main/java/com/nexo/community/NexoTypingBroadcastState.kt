package com.nexo.community

/**
 * Retains the local typing intent separately from Realtime transport state.
 * Text input may arrive before the private channel subscribes or while it
 * reconnects; only an active local draft and a ready channel may broadcast.
 */
internal data class NexoTypingBroadcastState(
    val hasDraftText: Boolean = false,
    val channelReady: Boolean = false
) {
    val shouldBroadcast: Boolean
        get() = hasDraftText && channelReady

    fun onDraftChanged(isNonBlank: Boolean): NexoTypingBroadcastState =
        copy(hasDraftText = isNonBlank)

    fun onChannelReady(isReady: Boolean): NexoTypingBroadcastState =
        copy(channelReady = isReady)
}
