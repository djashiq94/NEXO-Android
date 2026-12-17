package com.nexo.community

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NexoConversationSettingsConcurrencyTest {
    @Test
    fun pageCallbackRunsWithoutWaitingForSettingsReads() = runBlocking {
        val settingsStarted = CompletableDeferred<Unit>()
        val releaseSettings = CompletableDeferred<Unit>()
        val pageStarted = CompletableDeferred<Unit>()
        val releasePage = CompletableDeferred<Unit>()
        val pageProcessed = CompletableDeferred<Unit>()
        var settingsJob: Job? = null

        val request = launch {
            loadNexoConversationPageAlongsideSettings(
                loadPage = {
                    pageStarted.complete(Unit)
                    releasePage.await()
                    "first-page"
                },
                loadSettings = {
                    settingsStarted.complete(Unit)
                    releaseSettings.await()
                },
                isCurrentRequest = { true },
                onPageLoaded = { page ->
                    assertEquals("first-page", page)
                    pageProcessed.complete(Unit)
                },
                onSettingsJobChanged = { job, active ->
                    settingsJob = if (active) job else null
                }
            )
        }

        settingsStarted.await()
        pageStarted.await()
        releasePage.complete(Unit)
        pageProcessed.await()
        assertFalse(request.isCompleted)
        releaseSettings.complete(Unit)
        request.join()
        assertEquals(null, settingsJob)
    }

    @Test
    fun supersedingRefreshCanCancelSettingsWhilePageReadIsPending() = runBlocking {
        val settingsStarted = CompletableDeferred<Unit>()
        val settingsCancelled = CompletableDeferred<Unit>()
        val releasePage = CompletableDeferred<Unit>()
        val pageProcessed = CompletableDeferred<Unit>()
        var settingsJob: Job? = null
        var isCurrent = true

        val request = launch {
            loadNexoConversationPageAlongsideSettings(
                loadPage = {
                    releasePage.await()
                    "obsolete-page"
                },
                loadSettings = {
                    settingsStarted.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        settingsCancelled.complete(Unit)
                    }
                },
                isCurrentRequest = { isCurrent },
                onPageLoaded = { pageProcessed.complete(Unit) },
                onSettingsJobChanged = { job, active ->
                    settingsJob = if (active) job else null
                }
            )
        }

        settingsStarted.await()
        isCurrent = false
        settingsJob?.cancel()
        settingsCancelled.await()
        releasePage.complete(Unit)
        request.join()

        assertFalse(pageProcessed.isCompleted)
        assertEquals(null, settingsJob)
    }

    @Test
    fun cancellingParentRequestCancelsSettingsRead() = runBlocking {
        val settingsStarted = CompletableDeferred<Unit>()
        val settingsCancelled = CompletableDeferred<Unit>()
        val pageStarted = CompletableDeferred<Unit>()

        val request = launch {
            loadNexoConversationPageAlongsideSettings(
                loadPage = {
                    pageStarted.complete(Unit)
                    awaitCancellation()
                },
                loadSettings = {
                    settingsStarted.complete(Unit)
                    try {
                        awaitCancellation()
                    } finally {
                        settingsCancelled.complete(Unit)
                    }
                },
                isCurrentRequest = { true },
                onPageLoaded = {},
                onSettingsJobChanged = { _, _ -> }
            )
        }

        settingsStarted.await()
        pageStarted.await()
        request.cancelAndJoin()
        settingsCancelled.await()
    }
}
