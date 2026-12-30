package com.nexo.community

/**
 * Returns true only on an offline-to-online transition when a section needs
 * its failed request retried or its initial empty load restarted.
 */
internal fun shouldRetryNexoSectionAfterReconnect(
    wasNetworkAvailable: Boolean,
    isNetworkAvailable: Boolean,
    hasError: Boolean,
    initialLoadPending: Boolean
): Boolean =
    !wasNetworkAvailable && isNetworkAvailable && (hasError || initialLoadPending)
