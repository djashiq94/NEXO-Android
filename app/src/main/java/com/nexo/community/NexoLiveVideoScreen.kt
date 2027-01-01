package com.nexo.community

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NexoLiveVideoScreen(
    currentUserId: String? = PostsRepository.currentUserId(),
    openGoLiveInitially: Boolean = false,
    onInitialGoLiveConsumed: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFilter by rememberSaveable(currentUserId) { mutableStateOf(NexoLiveStreamsFilter.LIVE) }
    var refreshNonce by remember(currentUserId) { mutableIntStateOf(0) }
    var streams by remember(currentUserId) { mutableStateOf<List<NexoLiveStreamItem>>(emptyList()) }
    var loading by remember(currentUserId) { mutableStateOf(true) }
    var errorMessage by remember(currentUserId) { mutableStateOf<String?>(null) }
    var statusBanner by remember(currentUserId) { mutableStateOf<String?>(null) }
    var working by remember(currentUserId) { mutableStateOf(false) }
    var inFlightStreamIds by remember(currentUserId) { mutableStateOf<Set<String>>(emptySet()) }

    var showGoLiveDialog by rememberSaveable(currentUserId) { mutableStateOf(false) }
    var goLiveSubmitError by remember(currentUserId) { mutableStateOf<String?>(null) }
    var pendingGoLiveActive by rememberSaveable(currentUserId) { mutableStateOf(false) }
    var pendingGoLiveTitle by rememberSaveable(currentUserId) { mutableStateOf("") }
    var pendingGoLiveDescription by rememberSaveable(currentUserId) { mutableStateOf("") }
    var pendingGoLiveVisibilityKey by rememberSaveable(currentUserId) { mutableStateOf(NexoLiveVisibility.FRIENDS.rpcValue) }
    var pendingHostRejoinStreamId by rememberSaveable(currentUserId) { mutableStateOf<String?>(null) }
    var commentsTarget by remember(currentUserId) { mutableStateOf<NexoLiveStreamItem?>(null) }

    fun hasBroadcastPermissions(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun requestRefresh() {
        refreshNonce += 1
    }

    fun endAndRefresh(streamId: String, failureMessage: String? = null) {
        scope.launch {
            if (!failureMessage.isNullOrBlank()) {
                errorMessage = failureMessage
            }
            withContext(NonCancellable) {
                LiveVideoRepository.endBroadcast(streamId)
            }
            requestRefresh()
        }
    }

    fun leaveAndRefresh(streamId: String, failureMessage: String? = null) {
        scope.launch {
            if (!failureMessage.isNullOrBlank()) {
                errorMessage = failureMessage
            }
            withContext(NonCancellable) {
                LiveVideoRepository.leaveBroadcast(streamId)
            }
            requestRefresh()
        }
    }

    fun startBroadcastNow(title: String, description: String, visibility: NexoLiveVisibility) {
        if (working) return
        scope.launch {
            working = true
            goLiveSubmitError = null
            errorMessage = null
            statusBanner = null
            try {
                LiveVideoRepository.startBroadcast(title, description, visibility)
                    .onSuccess { session ->
                        showGoLiveDialog = false
                        goLiveSubmitError = null
                        statusBanner = "Going live: ${session.title}"
                        try {
                            launchNexoRealtimeKitMeeting(
                                context = context,
                                authToken = session.authToken,
                                callType = "video",
                                onCallEnded = { endAndRefresh(session.streamId) },
                                onCallError = { msg -> endAndRefresh(session.streamId, msg) }
                            )
                        } catch (launchErr: Exception) {
                            endAndRefresh(
                                session.streamId,
                                launchErr.message ?: "Live broadcast UI could not open."
                            )
                        }
                        requestRefresh()
                    }
                    .onFailure { err ->
                        goLiveSubmitError = err.message ?: "Live broadcast could not be started."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                working = false
            }
        }
    }

    fun joinStreamNow(streamId: String, isHost: Boolean) {
        if (streamId in inFlightStreamIds) return
        inFlightStreamIds = inFlightStreamIds + streamId
        scope.launch {
            errorMessage = null
            try {
                LiveVideoRepository.joinStream(streamId)
                    .onSuccess { session ->
                        try {
                            launchNexoRealtimeKitMeeting(
                                context = context,
                                authToken = session.authToken,
                                callType = "video",
                                onCallEnded = {
                                    if (isHost) endAndRefresh(session.streamId)
                                    else leaveAndRefresh(session.streamId)
                                },
                                onCallError = { msg ->
                                    if (isHost) endAndRefresh(session.streamId, msg)
                                    else leaveAndRefresh(session.streamId, msg)
                                }
                            )
                        } catch (launchErr: Exception) {
                            if (!isHost) {
                                leaveAndRefresh(
                                    session.streamId,
                                    launchErr.message ?: "Live viewer could not open."
                                )
                            } else {
                                errorMessage = launchErr.message ?: "Live broadcast UI could not open."
                            }
                        }
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Could not join Live stream."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                inFlightStreamIds = inFlightStreamIds - streamId
            }
        }
    }

    val broadcastPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val wasGoLive = pendingGoLiveActive
        val title = pendingGoLiveTitle
        val desc = pendingGoLiveDescription
        val visKey = pendingGoLiveVisibilityKey
        val rejoinId = pendingHostRejoinStreamId
        pendingGoLiveActive = false
        pendingHostRejoinStreamId = null

        if (hasBroadcastPermissions()) {
            when {
                wasGoLive -> startBroadcastNow(
                    title = title,
                    description = desc,
                    visibility = NexoLiveVisibility.fromKey(visKey)
                )
                !rejoinId.isNullOrBlank() -> joinStreamNow(rejoinId, isHost = true)
            }
        } else {
            if (wasGoLive) {
                goLiveSubmitError = "Camera and microphone permissions are required to Go Live."
            } else {
                errorMessage = "Camera and microphone permissions are required to rejoin your Live broadcast."
            }
        }
    }

    LaunchedEffect(openGoLiveInitially) {
        if (openGoLiveInitially) {
            goLiveSubmitError = null
            showGoLiveDialog = true
            onInitialGoLiveConsumed()
        }
    }

    LaunchedEffect(currentUserId, selectedFilter, refreshNonce) {
        loading = true
        errorMessage = null
        try {
            LiveVideoRepository.loadStreams(selectedFilter)
                .onSuccess { streams = it }
                .onFailure { err ->
                    errorMessage = err.message ?: "Live videos could not be loaded."
                }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    fun watchStream(stream: NexoLiveStreamItem) {
        if (stream.isHost && !hasBroadcastPermissions()) {
            pendingGoLiveActive = false
            pendingHostRejoinStreamId = stream.streamId
            broadcastPermissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
            return
        }
        joinStreamNow(stream.streamId, isHost = stream.isHost)
    }

    fun sendLiveHeart(stream: NexoLiveStreamItem) {
        if (stream.streamId in inFlightStreamIds) return
        inFlightStreamIds = inFlightStreamIds + stream.streamId
        scope.launch {
            try {
                LiveVideoRepository.sendReaction(stream.streamId, "love")
                    .onSuccess { newCount ->
                        streams = applyNexoLiveReactionCount(streams, stream.streamId, newCount)
                    }
                    .onFailure { err ->
                        errorMessage = err.message ?: "Could not send live reaction."
                    }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                inFlightStreamIds = inFlightStreamIds - stream.streamId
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
            Text(
                text = "Live Video",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    goLiveSubmitError = null
                    showGoLiveDialog = true
                },
                enabled = !working,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE11D48),
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Go Live", maxLines = 1, softWrap = false)
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(NexoLiveStreamsFilter.entries) { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter.label) }
                )
            }
        }

        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        if (loading) {
            NexoLinearProgressIndicator(description = "Loading live streams")
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            statusBanner?.let { banner ->
                item(key = "live-status-banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                item(key = "live-error-banner") {
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
            }

            if (!loading && streams.isEmpty() && errorMessage == null) {
                item(key = "live-empty") {
                    NexoEmptyState(
                        title = if (selectedFilter == NexoLiveStreamsFilter.LIVE) {
                            "No one is live right now"
                        } else {
                            "No broadcasts here yet"
                        },
                        message = "Tap Go Live to broadcast in real time with Cloudflare RealtimeKit and live comments.",
                        icon = Icons.Default.LiveTv
                    )
                }
            } else {
                items(streams, key = { it.streamId }) { stream ->
                    val isLive = stream.status.equals("live", ignoreCase = true)
                    val busy = stream.streamId in inFlightStreamIds
                    val startedLabel = remember(stream.startedAt) {
                        formatNexoLocalTimestamp(stream.startedAt)
                    }

                    NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isLive) Color(0xFFE11D48) else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (isLive) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                            )
                                        }
                                        Text(
                                            text = if (isLive) "LIVE" else "ENDED",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Visibility,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (isLive) "${stream.viewerCount} watching" else "${stream.peakViewerCount} peak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(Modifier.weight(1f))

                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = stream.visibility.replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Text(
                                text = stream.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Text(
                                text = buildString {
                                    append(stream.hostName)
                                    if (startedLabel != null) {
                                        append(" · ")
                                        append(startedLabel)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (stream.description.isNotBlank()) {
                                Text(
                                    text = stream.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLive) {
                                    Button(
                                        enabled = !busy,
                                        onClick = { watchStream(stream) },
                                        modifier = Modifier.weight(1.2f),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (stream.isHost) "Rejoin" else "Watch Live", maxLines = 1, softWrap = false)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { commentsTarget = stream },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Chat", maxLines = 1, softWrap = false)
                                }
                                if (isLive) {
                                    FilledTonalButton(
                                        enabled = !busy,
                                        onClick = { sendLiveHeart(stream) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Favorite,
                                            contentDescription = "Send live reaction",
                                            tint = Color(0xFFE11D48),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("${stream.reactionCount}", maxLines = 1, softWrap = false)
                                    }
                                }
                            }

                            if (isLive && stream.isHost) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        enabled = !working,
                                        onClick = {
                                            if (working) return@TextButton
                                            scope.launch {
                                                working = true
                                                try {
                                                    LiveVideoRepository.endBroadcast(stream.streamId)
                                                        .onSuccess {
                                                            statusBanner = "Broadcast ended."
                                                            requestRefresh()
                                                        }
                                                        .onFailure { err ->
                                                            errorMessage = err.message ?: "Could not end broadcast."
                                                        }
                                                } catch (cancelled: CancellationException) {
                                                    throw cancelled
                                                } finally {
                                                    working = false
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.StopCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("End Live", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoLiveDialog) {
        NexoGoLiveDialog(
            working = working,
            submitError = goLiveSubmitError,
            onClearError = { goLiveSubmitError = null },
            onDismiss = {
                if (!working) {
                    showGoLiveDialog = false
                    goLiveSubmitError = null
                }
            },
            onStart = { title, description, visibility ->
                if (hasBroadcastPermissions()) {
                    startBroadcastNow(title, description, visibility)
                } else {
                    pendingHostRejoinStreamId = null
                    pendingGoLiveTitle = title
                    pendingGoLiveDescription = description
                    pendingGoLiveVisibilityKey = visibility.rpcValue
                    pendingGoLiveActive = true
                    broadcastPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.CAMERA,
                            Manifest.permission.RECORD_AUDIO
                        )
                    )
                }
            }
        )
    }

    commentsTarget?.let { stream ->
        NexoLiveCommentsDialog(
            stream = stream,
            onDismiss = { commentsTarget = null }
        )
    }
}

@Composable
private fun NexoGoLiveDialog(
    working: Boolean,
    submitError: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onStart: (String, String, NexoLiveVisibility) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var visibility by rememberSaveable { mutableStateOf(NexoLiveVisibility.FRIENDS) }
    var localError by remember { mutableStateOf<String?>(null) }

    val displayedError = localError ?: submitError

    NexoAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go Live") },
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
                NexoOutlinedTextField(
                    value = title,
                    onValueChange = {
                        if (it.length <= 120) {
                            localError = null
                            onClearError()
                            title = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Broadcast title") }
                )
                NexoOutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= 500) {
                            localError = null
                            onClearError()
                            description = it
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("What are you streaming? (optional)") }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NexoLiveVisibility.entries.forEach { option ->
                        FilterChip(
                            selected = visibility == option,
                            onClick = { visibility = option },
                            leadingIcon = if (option == NexoLiveVisibility.PUBLIC) {
                                { Icon(Icons.Default.Public, null, Modifier.size(16.dp)) }
                            } else {
                                null
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !working,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE11D48),
                    contentColor = Color.White
                ),
                onClick = {
                    val validation = validateNexoLiveBroadcastDraft(title, description)
                    if (validation != null) {
                        localError = validation
                        return@Button
                    }
                    localError = null
                    onStart(title, description, visibility)
                }
            ) {
                Text(if (working) "Starting…" else "Start Live Video")
            }
        },
        dismissButton = {
            TextButton(enabled = !working, onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun NexoLiveCommentsDialog(
    stream: NexoLiveStreamItem,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val isLive = stream.status.equals("live", ignoreCase = true)
    var comments by remember(stream.streamId) { mutableStateOf<List<NexoLiveCommentItem>>(emptyList()) }
    var loading by remember(stream.streamId) { mutableStateOf(true) }
    var submitting by remember(stream.streamId) { mutableStateOf(false) }
    var errorMessage by remember(stream.streamId) { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(stream.streamId) { mutableStateOf("") }

    suspend fun reload() {
        loading = true
        errorMessage = null
        try {
            LiveVideoRepository.loadComments(stream.streamId)
                .onSuccess { comments = it }
                .onFailure { err -> errorMessage = err.message ?: "Live comments could not be loaded." }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    LaunchedEffect(stream.streamId) { reload() }

    NexoAlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Live comments") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (loading) {
                    NexoLinearProgressIndicator(description = "Loading live comments")
                }
                errorMessage?.let { err ->
                    NexoInlineError(message = err, modifier = Modifier.fillMaxWidth())
                }
                if (!loading && comments.isEmpty() && errorMessage == null) {
                    Text(
                        text = if (isLive) "No live comments yet. Say hello!" else "No comments were posted during this stream.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    comments.forEach { comment ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = comment.authorName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = comment.body,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                if (isLive) {
                    NexoOutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 500) draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Add a live comment…") }
                    )
                }
            }
        },
        confirmButton = {
            if (isLive) {
                Button(
                    enabled = !submitting && draft.isNotBlank(),
                    onClick = {
                        if (submitting) return@Button
                        val validation = validateNexoLiveCommentBody(draft)
                        if (validation != null) {
                            errorMessage = validation
                            return@Button
                        }
                        scope.launch {
                            submitting = true
                            errorMessage = null
                            try {
                                LiveVideoRepository.addComment(stream.streamId, draft)
                                    .onSuccess {
                                        draft = ""
                                        reload()
                                    }
                                    .onFailure { err ->
                                        errorMessage = err.message ?: "Live comment could not be posted."
                                    }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } finally {
                                submitting = false
                            }
                        }
                    }
                ) {
                    Text(if (submitting) "Sending…" else "Send")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
        dismissButton = if (isLive) {
            {
                TextButton(enabled = !submitting, onClick = onDismiss) {
                    Text("Close")
                }
            }
        } else {
            null
        }
    )
}
