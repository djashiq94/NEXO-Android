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
