package com.nexo.community

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Runs independent conversation metadata reads as structured sibling tasks.
 * The caller awaits all operations; cancellation or failure cancels the siblings.
 */
internal suspend fun runNexoConversationMetadataConcurrently(
    operations: List<suspend () -> Unit>
) {
    coroutineScope {
        operations.map { operation ->
            async { operation() }
        }.awaitAll()
    }
}


/**
 * Loads the first message page while independent conversation settings reads run.
 * The page callback can publish messages before slower settings reads complete.
 * A newer refresh can cancel the registered settings child without cancelling
 * the message-page request that belongs to its own caller.
 */
internal suspend fun <T> loadNexoConversationPageAlongsideSettings(
    loadPage: suspend () -> T,
    loadSettings: suspend () -> Unit,
    isCurrentRequest: () -> Boolean,
    onPageLoaded: suspend (T) -> Unit,
    onSettingsJobChanged: (Job, Boolean) -> Unit
) {
    coroutineScope {
        val settingsJob = launch { loadSettings() }
        onSettingsJobChanged(settingsJob, true)
        try {
            val page = loadPage()
            if (isCurrentRequest()) {
                onPageLoaded(page)
            } else {
                settingsJob.cancel()
            }
            if (!isCurrentRequest()) settingsJob.cancel()
            settingsJob.join()
        } catch (failure: Throwable) {
            settingsJob.cancel()
            throw failure
        } finally {
            onSettingsJobChanged(settingsJob, false)
        }
    }
}


/**
 * Publishes a current message page and unlocks the chat before starting
 * independent metadata work. Every asynchronous metadata result remains under
 * the caller's structured coroutine scope and request-generation checks.
 */
internal suspend fun runNexoConversationMetadataAfterPageReady(
    isCurrentRequest: () -> Boolean,
    publishPage: () -> Unit,
    onPageReady: () -> Unit,
    metadataLoads: List<suspend () -> Unit>
) {
    if (!isCurrentRequest()) return
    publishPage()
    if (!isCurrentRequest()) return
    onPageReady()
    runNexoConversationMetadataConcurrently(metadataLoads)
}
