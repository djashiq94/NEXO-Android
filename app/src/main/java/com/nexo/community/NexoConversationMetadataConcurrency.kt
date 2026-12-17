package com.nexo.community

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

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
