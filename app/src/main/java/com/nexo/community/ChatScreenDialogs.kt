package com.nexo.community

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader

@Composable
internal fun NexoChatComposeSection(content: @Composable () -> Unit) {
    content()
}

@Composable
internal fun NexoChatReadReceiptsDialog(
    isLoading: Boolean,
    isUpdating: Boolean,
    errorMessage: String?,
    selectedReadReceipts: Boolean,
    onSelect: (Boolean) -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        title = { Text("Read receipts") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                Text(
                    "When enabled, people you message can see when you've read their messages. This setting applies to your account across conversations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when {
                    isLoading -> NexoLoadingState(
                        message = "Loading privacy setting…",
                        modifier = Modifier.height(76.dp)
                    )
                    errorMessage != null -> NexoErrorState(
                        message = errorMessage,
                        onRetry = onRetry
                    )
                    else -> Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = selectedReadReceipts,
                            onClick = { onSelect(true) },
                            label = { Text("On") },
                            enabled = !isUpdating
                        )
                        FilterChip(
                            selected = !selectedReadReceipts,
                            onClick = { onSelect(false) },
                            label = { Text("Off") },
                            enabled = !isUpdating
                        )
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = !isLoading && errorMessage == null && !isUpdating,
                onClick = onSave
            ) {
                Text(if (isUpdating) "Saving…" else "Save")
            }
        },
        dismissButton = {
            NexoTextButton(enabled = !isUpdating, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun NexoChatMessagingPermissionsDialog(
    isLoading: Boolean,
    isUpdating: Boolean,
    errorMessage: String?,
    selectedPrivacy: String,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = { if (!isUpdating) onDismiss() },
        title = { Text("Message permissions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                Text(
                    "Choose who can start a new conversation with you. This is an account-wide privacy setting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                when {
                    isLoading -> NexoLoadingState(
                        message = "Loading message permissions…",
                        modifier = Modifier.height(72.dp)
                    )
                    errorMessage != null -> NexoErrorState(
                        message = errorMessage,
                        onRetry = onRetry
                    )
                    else -> {
                        listOf(
                            "everyone" to "Everyone",
                            "friends_only" to "Friends only",
                            "nobody" to "Nobody"
                        ).forEach { (value, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isUpdating) { onSelect(value) },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedPrivacy == value,
                                    onClick = { onSelect(value) },
                                    enabled = !isUpdating
                                )
                                Text(label)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = !isLoading && errorMessage == null && !isUpdating,
                onClick = onSave
            ) { Text(if (isUpdating) "Saving…" else "Save") }
        },
        dismissButton = {
            NexoTextButton(enabled = !isUpdating, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun NexoChatMediaGalleryDialog(
    galleryAttachments: List<NexoMessageAttachmentRow>,
    mediaGalleryFilter: String,
    isLoading: Boolean,
    loadError: String?,
    visibleLinks: List<Triple<NexoMessageRow, String, String>>,
    gifImageLoader: ImageLoader,
    onSelectFilter: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenAttachment: (NexoMessageAttachmentRow) -> Unit,
    onLinkError: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val visibleMedia = galleryAttachments.filter { attachment ->
        when (mediaGalleryFilter) {
            "Photos" -> attachment.mimeType.orEmpty().startsWith("image/")
            "Videos" -> attachment.mimeType.orEmpty().startsWith("video/")
            "Files" -> !attachment.mimeType.orEmpty().startsWith("image/") &&
                !attachment.mimeType.orEmpty().startsWith("video/")
            "Links" -> false
            else -> true
        }
    }
    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Shared media") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)
                ) {
                    listOf("All", "Photos", "Videos", "Files", "Links").forEach { filter ->
                        FilterChip(
                            selected = mediaGalleryFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = { Text(filter) }
                        )
                    }
                }
                Spacer(Modifier.height(NexoSpacing.xs))
                when {
                    isLoading -> NexoLoadingState(
                        message = "Loading shared media…",
                        modifier = Modifier.height(160.dp)
                    )
                    loadError != null && galleryAttachments.isEmpty() -> NexoErrorState(
                        message = loadError,
                        onRetry = onRetry,
                        modifier = Modifier.heightIn(min = 160.dp)
                    )
                    mediaGalleryFilter == "Links" && visibleLinks.isNotEmpty() -> LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp)
                    ) {
                        items(visibleLinks, key = { it.third }) { (_, decodedBody, url) ->
                            ListItem(
                                headlineContent = {
                                    Text(url, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    Text(decodedBody, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                leadingContent = {
                                    Icon(Icons.Default.Link, contentDescription = null)
                                },
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }.onFailure {
                                        onLinkError("This link could not be opened.")
                                    }
                                }
                            )
                        }
                    }
                    visibleMedia.isEmpty() && (mediaGalleryFilter != "Links" || visibleLinks.isEmpty()) -> Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (loadError != null) {
                            NexoErrorState(message = loadError, onRetry = onRetry)
                        } else {
                            Text(
                                if (galleryAttachments.isEmpty()) "No shared media or files in this conversation yet."
                                else "No items in this category.",
                                modifier = Modifier.padding(vertical = NexoSpacing.xl),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> Column(modifier = Modifier.fillMaxWidth()) {
                        if (loadError != null) {
                            NexoErrorState(message = loadError, onRetry = onRetry)
                        }
                        LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                            items(visibleMedia, key = { it.id }) { attachment ->
                                MessageGalleryItem(
                                    attachment = attachment,
                                    imageLoader = gifImageLoader,
                                    onOpen = { onOpenAttachment(attachment) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
internal fun NexoChatReportMessageDialog(
    reportReason: String,
    reportDetails: String,
    isSubmitting: Boolean,
    onSelectReason: (String) -> Unit,
    onDetailsChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    val reasons = listOf(
        "harassment_bullying" to "Harassment or bullying",
        "hate_discrimination" to "Hate or discrimination",
        "threats_intimidation" to "Threats or intimidation",
        "spam_scam" to "Spam or scam",
        "impersonation" to "Impersonation",
        "privacy_violation" to "Privacy violation",
        "inappropriate_content" to "Inappropriate content",
        "other" to "Other"
    )
    NexoAlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Report message") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Choose the reason that best describes the issue.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(NexoSpacing.xs))
                reasons.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = reportReason == value,
                                enabled = !isSubmitting,
                                role = Role.RadioButton,
                                onClick = { onSelectReason(value) }
                            )
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = reportReason == value,
                            onClick = null,
                            enabled = !isSubmitting
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(NexoSpacing.xs))
                NexoOutlinedTextField(
                    value = reportDetails,
                    onValueChange = { if (it.length <= 2000) onDetailsChange(it) },
                    label = { Text("Additional details (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isSubmitting,
                    supportingText = { Text("${reportDetails.length}/2000") }
                )
            }
        },
        confirmButton = {
            NexoTextButton(
                onClick = onSubmit,
                enabled = reportReason.isNotBlank() && !isSubmitting
            ) {
                if (isSubmitting) {
                    NexoInlineProgressIndicator(description = "Submitting message report", size = 18.dp)
                } else {
                    Text("Submit report")
                }
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        }
    )
}

@Composable
internal fun NexoChatForwardMessageDialog(
    previewText: String,
    isLoadingDestinations: Boolean,
    loadError: String?,
    destinations: List<NexoConversationSummary>,
    isForwarding: Boolean,
    onRetry: () -> Unit,
    onForwardTo: (NexoConversationSummary) -> Unit,
    onDismiss: () -> Unit
) {
    NexoAlertDialog(
        onDismissRequest = { if (!isForwarding) onDismiss() },
        title = { Text("Forward message") },
        text = {
            Column {
                Text(previewText, maxLines = 3, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(NexoSpacing.sm))
                when {
                    isLoadingDestinations -> NexoLoadingState(
                        message = "Loading conversations…",
                        modifier = Modifier.height(90.dp)
                    )
                    loadError != null -> NexoErrorState(
                        message = loadError,
                        onRetry = onRetry
                    )
                    destinations.isEmpty() -> Text(
                        "No other direct conversations are available to forward this message to.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> Column(
                        modifier = Modifier
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        destinations.forEach { destination ->
                            NexoTextButton(
                                onClick = { if (!isForwarding) onForwardTo(destination) },
                                enabled = !isForwarding,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    destination.otherUserName.ifBlank { "Direct conversation" },
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Start
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(onClick = onDismiss, enabled = !isForwarding) { Text("Close") }
        }
    )
}
