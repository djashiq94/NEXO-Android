package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun NexoChatHistoryPaginationStatus(
    olderMessagesLoadError: String?,
    hasOlderMessages: Boolean,
    isLoadingOlderMessages: Boolean,
    onLoadOlder: () -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        olderMessagesLoadError != null -> {
            NexoErrorState(
                message = olderMessagesLoadError,
                onRetry = {
                    if (!isLoadingOlderMessages) onLoadOlder()
                },
                modifier = modifier
            )
        }
        hasOlderMessages -> {
            Row(
                modifier = modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexoTextButton(
                    onClick = onLoadOlder,
                    enabled = !isLoadingOlderMessages
                ) {
                    if (isLoadingOlderMessages) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        if (isLoadingOlderMessages) {
                            "Loading older messages…"
                        } else {
                            "Load older messages"
                        }
                    )
                }
            }
        }
    }
}
