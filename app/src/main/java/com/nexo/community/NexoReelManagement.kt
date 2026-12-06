package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal fun canManageNexoReel(
    currentUserId: String?,
    authorId: String,
    postId: String,
    videoPostId: String,
    sharedPostId: String?
): Boolean {
    return !currentUserId.isNullOrBlank() &&
        currentUserId == authorId &&
        postId.isNotBlank() &&
        postId == videoPostId &&
        sharedPostId.isNullOrBlank()
}

@Composable
internal fun NexoReelEditDialog(
    postId: String,
    initialCaption: String,
    initialVisibility: String,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var caption by remember(postId) { mutableStateOf(initialCaption) }
    var visibility by remember(postId) { mutableStateOf(initialVisibility) }
    var audienceExpanded by remember(postId) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Edit Reel") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(5000) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving,
                    label = { Text("Caption") },
                    minLines = 2,
                    maxLines = 5,
                    supportingText = { Text("${caption.length}/5000") }
                )
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    NexoOutlinedActionButton(
                        text = "Audience: " + when (visibility) {
                            "public" -> "Public"
                            "followers" -> "Followers"
                            "only_me" -> "Only me"
                            else -> "Friends"
                        },
                        onClick = { audienceExpanded = true },
                        enabled = !isSaving
                    )
                    DropdownMenu(
                        expanded = audienceExpanded,
                        onDismissRequest = { audienceExpanded = false }
                    ) {
                        listOf(
                            "public" to "Public",
                            "friends" to "Friends",
                            "followers" to "Followers",
                            "only_me" to "Only me"
                        ).forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    visibility = value
                                    audienceExpanded = false
                                },
                                enabled = !isSaving
                            )
                        }
                    }
                }
                if (errorMessage != null) {
                    Text(errorMessage, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                }
                Text(
                    "Editing updates the original post and keeps its current video attachment.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            NexoPrimaryButton(
                text = if (isSaving) "Saving…" else "Save changes",
                loading = isSaving,
                enabled = !isSaving,
                onClick = { onSave(caption.trim(), visibility) }
            )
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun NexoReelDeleteDialog(
    isDeleting: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        title = { Text("Delete Reel?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                Text("This permanently deletes the Reel post and its video from the feed and profile. This can't be undone.")
                if (errorMessage != null) {
                    Text(errorMessage, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            NexoPrimaryButton(
                text = if (isDeleting) "Deleting…" else "Delete Reel",
                loading = isDeleting,
                enabled = !isDeleting,
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.error,
                contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onError,
                onClick = onConfirm
            )
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text("Cancel")
            }
        }
    )
}
