package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoFeedContentStateTest {
    @Test
    fun initialLoadShowsLoadingBeforeAnyPostsAreAvailable() {
        assertEquals(
            NexoFeedContentState.INITIAL_LOADING,
            resolveNexoFeedContentState(
                isLoading = true,
                hasPosts = false,
                errorMessage = null
            )
        )
    }

    @Test
    fun failedInitialLoadShowsRetryableErrorInsteadOfEmptyFeed() {
        assertEquals(
            NexoFeedContentState.LOAD_ERROR,
            resolveNexoFeedContentState(
                isLoading = false,
                hasPosts = false,
                errorMessage = "Feed could not be loaded."
            )
        )
    }

    @Test
    fun successfulInitialLoadWithNoPostsShowsTrueEmptyState() {
        assertEquals(
            NexoFeedContentState.EMPTY,
            resolveNexoFeedContentState(
                isLoading = false,
                hasPosts = false,
                errorMessage = null
            )
        )
    }

    @Test
    fun cachedPostsRemainVisibleWhileRefreshIsLoadingOrFails() {
        assertEquals(
            NexoFeedContentState.CONTENT,
            resolveNexoFeedContentState(
                isLoading = true,
                hasPosts = true,
                errorMessage = null
            )
        )
        assertEquals(
            NexoFeedContentState.CONTENT,
            resolveNexoFeedContentState(
                isLoading = false,
                hasPosts = true,
                errorMessage = "Refresh failed."
            )
        )
    }

    @Test
    fun firstFeedScopeStartsAtTheTop() {
        assertEquals(true, shouldResetNexoFeedScroll(previousScope = null, requestedScope = "all"))
    }

    @Test
    fun changingFeedScopeResetsScrollPosition() {
        assertEquals(true, shouldResetNexoFeedScroll(previousScope = "all", requestedScope = "friends"))
    }

    @Test
    fun returningToTheSameFeedScopeRestoresSavedScrollPosition() {
        assertEquals(false, shouldResetNexoFeedScroll(previousScope = "friends", requestedScope = "friends"))
    }

    @Test
    fun notificationAnchorUsesItsUpdatedIndexAfterRefresh() {
        assertEquals(
            2,
            resolveNexoNotificationScrollIndex(
                notificationIds = listOf("new", "other", "anchor", "older"),
                anchorId = "anchor",
                fallbackIndex = 0
            )
        )
    }

    @Test
    fun deletedNotificationAnchorFallsBackToTheNearestAvailableIndex() {
        assertEquals(
            1,
            resolveNexoNotificationScrollIndex(
                notificationIds = listOf("new", "other"),
                anchorId = "deleted",
                fallbackIndex = 8
            )
        )
    }

    @Test
    fun notificationScrollRestoreReturnsNullForAnEmptyPage() {
        assertEquals(
            null,
            resolveNexoNotificationScrollIndex(
                notificationIds = emptyList(),
                anchorId = null,
                fallbackIndex = 0
            )
        )
    }

    @Test
    fun blankErrorDoesNotTurnASuccessfulEmptyFeedIntoFailure() {
        assertEquals(
            NexoFeedContentState.EMPTY,
            resolveNexoFeedContentState(
                isLoading = false,
                hasPosts = false,
                errorMessage = "   "
            )
        )
    }
}
