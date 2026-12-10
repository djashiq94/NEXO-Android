package com.nexo.community

/** Content states for the Home feed when there are no cached posts to render. */
internal enum class NexoFeedContentState {
    INITIAL_LOADING,
    LOAD_ERROR,
    EMPTY,
    CONTENT
}

/**
 * Keeps an unsuccessful initial load from being presented as a successful empty feed.
 * Existing posts remain visible during refreshes and refresh failures.
 */
internal fun resolveNexoFeedContentState(
    isLoading: Boolean,
    hasPosts: Boolean,
    errorMessage: String?
): NexoFeedContentState = when {
    !hasPosts && isLoading -> NexoFeedContentState.INITIAL_LOADING
    !hasPosts && !errorMessage.isNullOrBlank() -> NexoFeedContentState.LOAD_ERROR
    !hasPosts -> NexoFeedContentState.EMPTY
    else -> NexoFeedContentState.CONTENT
}


/** True when a scope change should reset the feed's scroll position to the top. */
internal fun shouldResetNexoFeedScroll(
    previousScope: String?,
    requestedScope: String
): Boolean = previousScope != requestedScope

/** Bounds how many pages a re-entry restoration may fetch before showing available content. */
internal const val NEXO_FEED_SCROLL_RESTORE_MAX_PAGES = 8
