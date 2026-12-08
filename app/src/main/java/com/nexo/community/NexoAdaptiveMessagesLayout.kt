package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.weight
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
    paneGap: Dp,
    inboxContent: @Composable () -> Unit,
    conversationContent: @Composable () -> Unit,
    emptySelectionContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!useTwoPane) {
        if (conversationSelected) conversationContent() else inboxContent()
        return
    }

    Row(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
        ) {
            inboxContent()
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
            if (conversationSelected) conversationContent() else emptySelectionContent()
        }
    }
}
