package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * Keeps the inbox mounted beside a selected conversation on wide surfaces.
 * Compact surfaces retain the familiar single-screen inbox/chat navigation.
 */
@Composable
internal fun NexoAdaptiveMessagesLayout(
    useTwoPane: Boolean,
    conversationSelected: Boolean,
    conversationStateKey: String? = null,
    paneGap: Dp,
    inboxContent: @Composable () -> Unit,
    conversationContent: @Composable () -> Unit,
    emptySelectionContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val stateHolder = rememberSaveableStateHolder()
    val conversationSaveKey = "conversation:${conversationStateKey.orEmpty()}"

    if (!useTwoPane) {
        if (conversationSelected) {
            stateHolder.SaveableStateProvider(key = conversationSaveKey) {
                conversationContent()
            }
        } else {
            stateHolder.SaveableStateProvider(key = "inbox") {
                inboxContent()
            }
        }
        return
    }

    Row(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
        ) {
            stateHolder.SaveableStateProvider(key = "inbox") {
                inboxContent()
            }
        }
        Spacer(
            modifier = Modifier
                .width(paneGap)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Box(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
        ) {
            if (conversationSelected) {
                stateHolder.SaveableStateProvider(key = conversationSaveKey) {
                    conversationContent()
                }
            } else {
                emptySelectionContent()
            }
        }
    }
}
