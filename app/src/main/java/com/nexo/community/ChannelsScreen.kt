package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ChannelsScreen(
    onOpenChannel: (String, String) -> Unit,
    loadChannels: suspend (String) -> List<NexoBroadcastChannel> = { query ->
        ChannelRepository.discover(query)
    },
    createChannel: suspend (String, String?) -> String = { title, description ->
        ChannelRepository.create(title, description)
    }
) {
    val scope = rememberCoroutineScope()
    var channels by remember { mutableStateOf<List<NexoBroadcastChannel>>(emptyList()) }
    var search by rememberSaveable { mutableStateOf("") }
    var showSubscribed by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var workingChannelId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var createError by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var descriptionDraft by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var manageChannel by remember { mutableStateOf<NexoBroadcastChannel?>(null) }

    suspend fun refresh() {
        loading = true
        error = null
        try {
            channels = loadChannels(search)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            error = e.message ?: "Channels could not be loaded."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val visibleChannels = channels.filter { !showSubscribed || it.isSubscribed }

    Column(
        modifier = Modifier.fillMaxSize().padding(NexoSpacing.md).nexoResponsiveWidth(maxWidth = 1080.dp),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                NexoHeadingText("Broadcast channels", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Follow public channels for updates from their publishers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NexoPrimaryButton(
                text = "Create",
                onClick = { createError = null; showCreateDialog = true },
                loading = creating
            )
        }

        NexoOutlinedTextField(
            value = search,
            onValueChange = { search = it.take(80) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Search public channels") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            shape = RoundedCornerShape(14.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
            FilterChip(!showSubscribed, { showSubscribed = false }, label = { Text("Discover") })
            FilterChip(
                showSubscribed,
                { showSubscribed = true },
                label = { Text("Following (" + channels.count { it.isSubscribed }.toString() + ")") }
            )
            NexoOutlinedActionButton(
                text = "Search",
                onClick = { scope.launch { refresh() } },
                enabled = !loading
            )
        }

        if (loading) {
            NexoLoadingState(
                message = "Loading channels",
                modifier = Modifier.weight(1f)
            )
        } else {
            error?.let {
                NexoErrorState(
                    message = it,
                    onRetry = { scope.launch { refresh() } }
                )
            }

            if (visibleChannels.isEmpty() && error == null) {
                NexoEmptyState(
                    title = if (showSubscribed) "No followed channels" else "No public channels found",
                    message = if (showSubscribed) {
                        "Channels you follow will appear here."
                    } else {
                        "Create the first public channel to get started."
                    },
                    icon = Icons.Default.Groups,
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleChannels, key = { it.conversationId }) { channel ->
                        NexoSurfaceCard(shape = RoundedCornerShape(18.dp)) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Groups,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.size(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(channel.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                                        val label = channel.subscriberCount.toString() + " subscribers" +
                                            if (channel.isPublisher) " · Publisher" else if (channel.isSubscribed) " · Following" else ""
                                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                channel.description?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                                ) {
                                    if (channel.isSubscribed) {
                                        NexoPrimaryButton(
                                            text = "Open channel",
                                            onClick = { onOpenChannel(channel.conversationId, channel.title) },
                                            modifier = Modifier.weight(1f)
                                        )

                                        if (channel.isPublisher) {
                                            NexoOutlinedActionButton(
                                                text = "Publishers",
                                                onClick = { manageChannel = channel },
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            NexoOutlinedActionButton(
                                                text = "Leave",
                                                onClick = {
                                                    workingChannelId = channel.conversationId
                                                    scope.launch {
                                                        try {
                                                            ChannelRepository.leave(channel.conversationId)
                                                            refresh()
                                                        } catch (cancelled: CancellationException) {
                                                            throw cancelled
                                                        } catch (e: Exception) {
                                                            error = e.message ?: "Could not leave channel."
                                                        } finally {
                                                            workingChannelId = null
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.weight(1f),
                                                enabled = workingChannelId == null,
                                                loading = workingChannelId == channel.conversationId
                                            )
                                        }
                                    } else {
                                        NexoPrimaryButton(
                                            text = "Follow channel",
                                            onClick = {
                                                workingChannelId = channel.conversationId
                                                scope.launch {
                                                    try {
                                                        ChannelRepository.join(channel.conversationId)
                                                        refresh()
                                                    } catch (cancelled: CancellationException) {
                                                        throw cancelled
                                                    } catch (e: Exception) {
                                                        error = e.message ?: "Could not follow channel."
                                                    } finally {
                                                        workingChannelId = null
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            enabled = workingChannelId == null,
                                            loading = workingChannelId == channel.conversationId
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!creating) {
                    showCreateDialog = false
                    createError = null
                }
            },
            title = { Text("Create a public channel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Only publishers can post. Any signed-in NEXO member can discover and follow your channel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    createError?.let { message ->
                        NexoInlineError(message, modifier = Modifier.fillMaxWidth())
                    }
                    NexoOutlinedTextField(
                        value = titleDraft,
                        onValueChange = {
                            titleDraft = it.take(80)
                            createError = null
                        },
                        label = { Text("Channel name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    NexoOutlinedTextField(
                        value = descriptionDraft,
                        onValueChange = {
                            descriptionDraft = it.take(500)
                            createError = null
                        },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = titleDraft.isNotBlank() && !creating,
                    onClick = {
                        creating = true
                        createError = null
                        scope.launch {
                            try {
                                val id = createChannel(titleDraft, descriptionDraft)
                                showCreateDialog = false
                                val cleanTitle = titleDraft.trim()
                                titleDraft = ""
                                descriptionDraft = ""
                                refresh()
                                onOpenChannel(id, cleanTitle)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                createError = e.message ?: "Channel could not be created."
                            } finally {
                                creating = false
                            }
                        }
                    }
                ) { Text(if (creating) "Creating…" else "Create channel") }
            },
            dismissButton = {
                NexoTextButton(onClick = {
                    if (!creating) {
                        showCreateDialog = false
                        createError = null
                    }
                }) { Text("Cancel") }
            }
        )
    }

    manageChannel?.let { channel ->
        ChannelPublishersDialog(
            channelId = channel.conversationId,
            channelTitle = channel.title,
            onDismiss = { manageChannel = null },
            onChanged = { scope.launch { refresh() } }
        )
    }
}

@Composable
internal fun NexoChannelPublisherActionButton(
    isPublisher: Boolean,
    enabled: Boolean,
    onRemovePublisher: () -> Unit,
    onPromote: () -> Unit
) {
    NexoTextButton(
        enabled = enabled,
        onClick = {
            if (isPublisher) onRemovePublisher() else onPromote()
        }
    ) {
        Text(if (isPublisher) "Remove" else "Promote")
    }
}

@Composable
private fun ChannelPublishersDialog(
    channelId: String,
    channelTitle: String,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var members by remember(channelId) { mutableStateOf<List<NexoChannelMember>>(emptyList()) }
    var loading by remember(channelId) { mutableStateOf(true) }
    var workingUserId by remember(channelId) { mutableStateOf<String?>(null) }
    var loadError by remember(channelId) { mutableStateOf<String?>(null) }
    var actionError by remember(channelId) { mutableStateOf<String?>(null) }
    var memberToDemote by remember(channelId) { mutableStateOf<NexoChannelMember?>(null) }

    suspend fun reloadMembers() {
        loading = true
        loadError = null
        try {
            members = ChannelRepository.loadMembers(channelId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = e.message ?: "Channel members could not be loaded."
        } finally {
            loading = false
        }
    }

    fun updatePublisherAccess(member: NexoChannelMember, shouldPromote: Boolean) {
        if (workingUserId != null) return
        workingUserId = member.userId
        actionError = null
        scope.launch {
            try {
                ChannelRepository.setPublisher(channelId, member.userId, shouldPromote)
                if (!shouldPromote) memberToDemote = null
                onChanged()
                reloadMembers()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                actionError = exception.message ?: "Publisher access could not be changed."
                if (!shouldPromote) memberToDemote = null
            } finally {
                workingUserId = null
            }
        }
    }

    LaunchedEffect(channelId) { reloadMembers() }

    NexoAlertDialog(
        onDismissRequest = { if (workingUserId == null) onDismiss() },
        title = { Text("Publishers · " + channelTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                Text(
                    "Publishers can post messages and manage other publishers. Names follow each member's discovery privacy settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (loading) {
                    NexoLoadingState(
                        message = "Loading publishers",
                        modifier = Modifier.height(120.dp)
                    )
                } else {
                    actionError?.let {
                        NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                    }
                    loadError?.let { message ->
                        NexoErrorState(
                            message = message,
                            onRetry = {
                                if (workingUserId == null && !loading) {
                                    scope.launch { reloadMembers() }
                                }
                            }
                        )
                    }
                    if (loadError == null) {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                        ) {
                            items(members, key = { it.userId }) { member ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(member.displayName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            if (member.memberRole == "admin") "Publisher" else "Subscriber",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    NexoChannelPublisherActionButton(
                                        isPublisher = member.memberRole == "admin",
                                        enabled = workingUserId == null,
                                        onRemovePublisher = { memberToDemote = member },
                                        onPromote = {
                                            updatePublisherAccess(member, shouldPromote = true)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = workingUserId == null && !loading,
                onClick = onDismiss
            ) { Text("Done") }
        }
    )

    memberToDemote?.let { member ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (workingUserId != member.userId) memberToDemote = null },
            title = "Remove publisher access?",
            message = "${member.displayName} will no longer be able to publish messages in $channelTitle.",
            confirmLabel = "Remove publisher",
            dismissLabel = "Cancel",
            destructive = true,
            loading = workingUserId == member.userId,
            onConfirm = { updatePublisherAccess(member, shouldPromote = false) }
        )
    }
}
