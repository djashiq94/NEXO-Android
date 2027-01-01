package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NexoMemoriesScreen(
    currentUserId: String? = PostsRepository.currentUserId(),
    onBack: () -> Unit,
    onOpenPost: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val todayLabel = remember(today) {
        today.format(DateTimeFormatter.ofPattern("MMMM d", Locale.US))
    }

    var includeThrowbacks by rememberSaveable(currentUserId) { mutableStateOf(true) }
    var refreshNonce by remember(currentUserId) { mutableIntStateOf(0) }
    var memories by remember(currentUserId) { mutableStateOf<List<NexoMemoryItem>>(emptyList()) }
    var loading by remember(currentUserId) { mutableStateOf(true) }
    var errorMessage by remember(currentUserId) { mutableStateOf<String?>(null) }
    var statusBanner by remember(currentUserId) { mutableStateOf<String?>(null) }
    var lastHiddenPostId by remember(currentUserId) { mutableStateOf<String?>(null) }
    var working by remember(currentUserId) { mutableStateOf(false) }
    var inFlightHideIds by remember(currentUserId) { mutableStateOf<Set<String>>(emptySet()) }

    var shareTarget by remember(currentUserId) { mutableStateOf<NexoMemoryItem?>(null) }
    var shareSubmitError by remember(currentUserId) { mutableStateOf<String?>(null) }

    LaunchedEffect(currentUserId, includeThrowbacks, refreshNonce) {
        loading = true
        errorMessage = null
        try {
            MemoriesRepository.loadMemories(
                date = today,
                includeThrowbacks = includeThrowbacks
            ).onSuccess { loaded ->
                memories = loaded
            }.onFailure { err ->
                errorMessage = err.message ?: "Memories could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    val (onThisDayMemories, throwbackMemories) = remember(memories) {
        partitionNexoMemories(memories)
    }

    fun hideMemory(postId: String) {
        if (postId in inFlightHideIds) return
        inFlightHideIds = inFlightHideIds + postId
        scope.launch {
            errorMessage = null
            try {
                MemoriesRepository.hideMemory(postId)
                    .onSuccess {
                        memories = memories.filterNot { it.postId == postId }
                        lastHiddenPostId = postId
                        statusBanner = "Memory hidden from On This Day."
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Memory could not be hidden."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                inFlightHideIds = inFlightHideIds - postId
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Memories",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "On This Day · $todayLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilterChip(
                selected = includeThrowbacks,
                onClick = { includeThrowbacks = !includeThrowbacks },
                label = { Text("Throwbacks", maxLines = 1, softWrap = false) }
            )
        }

        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (loading) {
            NexoLinearProgressIndicator(description = "Loading memories")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "memories-hero") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Look back on $todayLabel",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Only you can see your Memories until you choose to share one to your News Feed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            statusBanner?.let { banner ->
                item(key = "memories-status") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            lastHiddenPostId?.let { hiddenId ->
                                TextButton(
                                    enabled = !working,
                                    onClick = {
                                        if (working) return@TextButton
                                        scope.launch {
                                            working = true
                                            errorMessage = null
                                            try {
                                                MemoriesRepository.unhideMemory(hiddenId)
                                                    .onSuccess {
                                                        lastHiddenPostId = null
                                                        statusBanner = "Memory restored."
                                                        refreshNonce += 1
                                                    }
                                                    .onFailure { err ->
                                                        errorMessage = err.message ?: "Memory could not be restored."
                                                    }
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } finally {
                                                working = false
                                            }
                                        }
                                    }
                                ) {
                                    Text("Undo")
                                }
                            }
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                item(key = "memories-error") {
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!loading && memories.isEmpty() && errorMessage == null) {
                item(key = "memories-empty") {
                    NexoEmptyState(
                        title = "No memories for $todayLabel yet",
                        message = "Posts you share on NEXO will appear here on future anniversaries and as throwback highlights.",
                        icon = Icons.Default.History
                    )
                }
            } else {
                if (onThisDayMemories.isNotEmpty()) {
                    item(key = "memories-section-otd") {
                        Text(
                            text = "ON THIS DAY",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    items(onThisDayMemories, key = { "otd-${it.postId}" }) { memory ->
                        NexoMemoryCard(
                            memory = memory,
                            hideInFlight = memory.postId in inFlightHideIds,
                            onOpen = { onOpenPost(memory.postId) },
                            onShare = {
                                shareSubmitError = null
                                shareTarget = memory
                            },
                            onHide = { hideMemory(memory.postId) }
                        )
                    }
                }

                if (throwbackMemories.isNotEmpty()) {
                    item(key = "memories-section-throwbacks") {
                        Text(
                            text = "RECENT THROWBACKS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(throwbackMemories, key = { "tb-${it.postId}" }) { memory ->
                        NexoMemoryCard(
                            memory = memory,
                            hideInFlight = memory.postId in inFlightHideIds,
                            onOpen = { onOpenPost(memory.postId) },
                            onShare = {
                                shareSubmitError = null
                                shareTarget = memory
                            },
                            onHide = { hideMemory(memory.postId) }
                        )
                    }
                }
            }
        }
    }

    shareTarget?.let { target ->
        NexoShareMemoryDialog(
            memory = target,
            working = working,
            submitError = shareSubmitError,
            onClearError = { shareSubmitError = null },
            onDismiss = {
                if (!working) {
                    shareTarget = null
                    shareSubmitError = null
                }
            },
            onShare = { caption, visibility ->
                if (working) return@NexoShareMemoryDialog
                scope.launch {
                    working = true
                    shareSubmitError = null
                    try {
                        MemoriesRepository.shareMemoryToFeed(
                            postId = target.postId,
                            caption = caption,
                            visibility = visibility
                        ).onSuccess { newPostId ->
                            shareTarget = null
                            shareSubmitError = null
                            lastHiddenPostId = null
                            statusBanner = "Shared memory to your News Feed!"
                            onOpenPost(newPostId)
                        }.onFailure { err ->
                            shareSubmitError = err.message ?: "Memory could not be shared."
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } finally {
                        working = false
                    }
                }
            }
        )
    }
}

@Composable
private fun NexoMemoryCard(
    memory: NexoMemoryItem,
    hideInFlight: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onHide: () -> Unit
) {
    val headline = remember(memory.yearsAgo, memory.memoryKind) {
        formatNexoMemoryHeadline(memory.yearsAgo, memory.memoryKind)
    }
    val formattedDate = remember(memory.createdAt) {
        formatNexoLocalTimestamp(memory.createdAt)
    }
    val metaLine = remember(memory.feelingActivity, memory.locationName) {
        formatNexoPostMetaLine(memory.feelingActivity, memory.locationName)
    }

    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (memory.memoryKind == "on_this_day") {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                ) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (memory.memoryKind == "on_this_day") {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(enabled = !hideInFlight, onClick = onHide) {
                    Icon(
                        Icons.Default.VisibilityOff,
                        contentDescription = "Hide this memory",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            formattedDate?.let { stamp ->
                Text(
                    text = stamp,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            metaLine?.let { meta ->
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = memory.content.ifBlank { "(Photo or media post)" },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )

            NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text("View post", maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun NexoShareMemoryDialog(
    memory: NexoMemoryItem,
    working: Boolean,
    submitError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onShare: (String, NexoMemoryShareVisibility) -> Unit
) {
    val isOriginalOnlyMe = memory.visibility.equals("only_me", ignoreCase = true)
    var caption by rememberSaveable(memory.postId) { mutableStateOf("") }
    var visibility by rememberSaveable(memory.postId) {
        mutableStateOf(
            if (isOriginalOnlyMe) NexoMemoryShareVisibility.ONLY_ME else NexoMemoryShareVisibility.FRIENDS
        )
    }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: submitError

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share memory") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                displayedError?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = memory.content.ifBlank { "Your past NEXO post" },
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                NexoOutlinedTextField(
                    value = caption,
                    onValueChange = {
                        if (it.length <= 5000) {
                            localError = null
                            onClearError()
                            caption = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("Say something about this memory…") }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexoMemoryShareVisibility.entries.forEach { option ->
                        val optionAllowed = !isOriginalOnlyMe || option == NexoMemoryShareVisibility.ONLY_ME
                        FilterChip(
                            selected = visibility == option,
                            enabled = optionAllowed && !working,
                            onClick = { if (optionAllowed) visibility = option },
                            label = { Text(option.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (isOriginalOnlyMe) {
                    Text(
                        text = "This original post is set to Only Me, so it can only be shared with Only Me visibility unless you update the original post audience first.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !working,
                onClick = {
                    val validation = validateNexoMemoryShareCaption(caption)
                    if (validation != null) {
                        localError = validation
                        return@Button
                    }
                    onShare(caption, visibility)
                }
            ) {
                Text(if (working) "Sharing…" else "Share now")
            }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
