package com.nexo.community

import java.util.UUID
import android.content.Intent
import android.net.Uri
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collect
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.File
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun NexoStickerPickerAction(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Open sticker picker"
        },
        enabled = enabled
    ) {
        Text("☺", style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
internal fun NexoStickerPackAction(
    pack: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    NexoTextButton(
        onClick = onClick,
        modifier = modifier.semantics { this.selected = selected },
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            pack,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Serializable
private data class NexoTypingPayload(
    @SerialName("user_id") val userId: String,
    @SerialName("is_typing") val isTyping: Boolean
)

private data class PendingCallAction(
    val action: String,
    val callType: String,
    val callId: String? = null
)

private fun typingPayloadJson(userId: String, isTyping: Boolean): JsonObject =
    buildJsonObject {
        put("user_id", userId)
        put("is_typing", isTyping)
    }


private fun formatLastSeen(value: String?): String {
    if (value.isNullOrBlank()) return "unavailable"
    return try {
        val instant = try {
            Instant.parse(value)
        } catch (_: Exception) {
            OffsetDateTime.parse(value).toInstant()
        }
        val local = instant.atZone(ZoneId.systemDefault())
        val now = java.time.ZonedDateTime.now()
        val minutes = java.time.Duration.between(local, now).toMinutes().coerceAtLeast(0)
        when {
            minutes < 1 -> "just now"
            minutes < 60 -> "${minutes}m ago"
            minutes < 1440 -> "${minutes / 60}h ago"
            minutes < 10080 -> "${minutes / 1440}d ago"
            else -> DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.MEDIUM)
                .withLocale(Locale.getDefault())
                .format(local)
        }
    } catch (_: Exception) {
        "unavailable"
    }
}

private fun chatThemePalette(theme: String): Triple<Color, Color, Color> = when (theme) {
    "ocean" -> Triple(NexoColors.ChatOutgoingOcean, Color(0xFFDDF4F7), Color(0xFFEAF7FA))
    "forest" -> Triple(NexoColors.ChatOutgoingForest, Color(0xFFE3F2E8), Color(0xFFF0F7F1))
    "sunset" -> Triple(NexoColors.ChatOutgoingSunset, Color(0xFFFBE8DF), Color(0xFFFFF5EF))
    "lavender" -> Triple(NexoColors.ChatOutgoingLavender, Color(0xFFEEE8FF), Color(0xFFF7F4FF))
    "midnight" -> Triple(NexoColors.ChatOutgoingMidnight, Color(0xFF3C4A63), Color(0xFF111827))
    else -> Triple(NexoColors.ChatOutgoingDefault, Color(0xFFE8ECF4), Color.Transparent)
}

private fun formatMessageTime(createdAt: String?): String {
    if (createdAt.isNullOrBlank()) return ""

    return try {
        val instant = try {
            Instant.parse(createdAt)
        } catch (_: Exception) {
            OffsetDateTime.parse(createdAt).toInstant()
        }

        val localTime = instant.atZone(ZoneId.systemDefault())

        DateTimeFormatter
            .ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(Locale.getDefault())
            .format(localTime)

    } catch (_: Exception) {
        ""
    }
}



private fun formatVoiceDuration(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    return "${safeSeconds / 60}:${(safeSeconds % 60).toString().padStart(2, '0')}"
}

@Composable
private fun VoiceMessageAttachment(
    attachment: NexoMessageAttachmentRow,
    isMine: Boolean
) {
    var isLoading by remember(attachment.id) { mutableStateOf(true) }
    var isPrepared by remember(attachment.id) { mutableStateOf(false) }
    var isPlaying by remember(attachment.id) { mutableStateOf(false) }
    var durationMs by remember(attachment.id) { mutableIntStateOf(0) }
    var positionMs by remember(attachment.id) { mutableIntStateOf(0) }
    var playbackError by remember(attachment.id) { mutableStateOf(false) }
    var playbackSpeed by remember(attachment.id) { mutableFloatStateOf(1f) }
    val player = remember(attachment.id) { MediaPlayer() }

    DisposableEffect(player) {
        onDispose {
            try {
                player.setOnPreparedListener(null)
                player.setOnCompletionListener(null)
                player.setOnErrorListener(null)
                player.release()
            } catch (_: Exception) {
                // The player may already have been released.
            }
        }
    }

    LaunchedEffect(attachment.id, NexoSupabase.activeAccountSlotId()) {
        val signed = MessagingRepository.getAttachmentSignedUrl(attachment)
        if (!signed.success || signed.data.isNullOrBlank()) {
            isLoading = false
            playbackError = true
            return@LaunchedEffect
        }
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setOnPreparedListener { preparedPlayer ->
                durationMs = preparedPlayer.duration.coerceAtLeast(0)
                isPrepared = true
                isLoading = false
            }
            player.setOnCompletionListener {
                isPlaying = false
                positionMs = 0
            }
            player.setOnErrorListener { _, _, _ ->
                playbackError = true
                isLoading = false
                isPlaying = false
                true
            }
            player.setDataSource(signed.data)
            player.prepareAsync()
        } catch (_: Exception) {
            isLoading = false
            playbackError = true
        }
    }

    LaunchedEffect(isPlaying, isPrepared) {
        while (isPlaying && isPrepared) {
            try {
                positionMs = player.currentPosition.coerceAtLeast(0)
            } catch (_: Exception) {
                isPlaying = false
            }
            delay(300)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NexoRadii.medium))
            .background(
                if (isMine) Color.White.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surface
            )
            .padding(horizontal = NexoSpacing.xs, vertical = NexoSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                try {
                    if (isPlaying) {
                        player.pause()
                        isPlaying = false
                    } else if (isPrepared) {
                        if (positionMs >= durationMs && durationMs > 0) {
                            player.seekTo(0)
                            positionMs = 0
                        }
                        player.start()
                        isPlaying = true
                    }
                } catch (_: Exception) {
                    playbackError = true
                    isPlaying = false
                }
            },
            enabled = isPrepared && !playbackError
        ) {
            Icon(
                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                tint = if (isMine) Color.White else MaterialTheme.colorScheme.primary
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "Voice message",
                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            NexoVoiceWaveformBarStrip(
                seed = attachment.id,
                progressFraction = if (durationMs > 0) positionMs.toFloat() / durationMs.toFloat() else 0f,
                isMine = isMine,
                accentColor = MaterialTheme.colorScheme.primary,
                enabled = isPrepared && !playbackError && durationMs > 0,
                onSeekFraction = { fraction ->
                    val targetMs = computeVoiceSeekPositionMs(fraction, durationMs)
                    positionMs = targetMs
                    try {
                        if (isPrepared && durationMs > 0) {
                            player.seekTo(targetMs)
                        }
                    } catch (_: Exception) {
                        playbackError = true
                        isPlaying = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                when {
                    playbackError -> "Audio unavailable"
                    isLoading -> "Loading audio…"
                    else -> "${formatVoiceDuration(positionMs / 1000)} / ${formatVoiceDuration(durationMs / 1000)}"
                },
                color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall
            )
        }
        NexoTextButton(
            onClick = {
                val nextSpeed = when (playbackSpeed) {
                    1f -> 1.5f
                    1.5f -> 2f
                    else -> 1f
                }
                try {
                    if (isPrepared) player.playbackParams = player.playbackParams.setSpeed(nextSpeed)
                    playbackSpeed = nextSpeed
                } catch (_: Exception) {
                    playbackError = true
                    isPlaying = false
                }
            },
            enabled = isPrepared && !playbackError,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                "${playbackSpeed}x",
                color = if (isMine) Color.White else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelMedium
            )
        }
        if (isLoading) {
            NexoMediaLoadingPlaceholder(
                modifier = Modifier.size(24.dp),
                description = "Loading voice message"
            )
        }
    }
}

@Composable
private fun MessageImageAttachment(
    attachment: NexoMessageAttachmentRow,
    imageLoader: ImageLoader
) {
    val context = LocalContext.current
    var signedUrl by remember(attachment.id) { mutableStateOf<String?>(null) }
    var previewFailed by remember(attachment.id) { mutableStateOf(false) }
    var openError by remember(attachment.id) { mutableStateOf(false) }
    var retryCount by remember(attachment.id) { mutableIntStateOf(0) }

    LaunchedEffect(attachment.id, retryCount, NexoSupabase.activeAccountSlotId()) {
        signedUrl = null
        previewFailed = false
        val result = MessagingRepository.getAttachmentSignedUrl(attachment)
        if (result.success && !result.data.isNullOrBlank()) {
            signedUrl = result.data
        } else {
            previewFailed = true
        }
    }

    if (signedUrl != null) {
        AsyncImage(
            model = signedUrl,
            imageLoader = imageLoader,
            contentDescription = attachment.fileName ?: "Image attachment",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .clip(RoundedCornerShape(NexoRadii.medium))
                .clickable(
                    onClickLabel = "Open image attachment ${attachment.fileName ?: "image"}",
                    role = Role.Button
                ) {
                    openError = false
                    try {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(Uri.parse(signedUrl), attachment.mimeType ?: "image/*")
                            }
                        )
                    } catch (_: Exception) {
                        openError = true
                    }
                }
        )
    } else if (previewFailed) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Image preview unavailable",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            NexoTextButton(onClick = { retryCount++ }) {
                Text("Retry")
            }
        }
    } else {
        NexoMediaLoadingPlaceholder(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
            description = "Loading image attachment",
            shape = RoundedCornerShape(NexoRadii.medium)
        )
    }
    if (openError) {
        NexoInlineError("No app is available to open this image.")
    }
}

@Composable
private fun ConversationAlbumVideoAttachment(
    item: NexoConversationAlbumItemRow
) {
    var signedUrl by remember(item.id) { mutableStateOf<String?>(null) }
    var failed by remember(item.id) { mutableStateOf(false) }
    var retryCount by remember(item.id) { mutableIntStateOf(0) }

    LaunchedEffect(item.id, retryCount) {
        signedUrl = null
        failed = false
        val result = MessagingRepository.getConversationAlbumItemSignedUrl(item)
        if (result.success && !result.data.isNullOrBlank()) {
            signedUrl = result.data
        } else {
            failed = true
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = NexoSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
    ) {
        Text(item.fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        Text(
            "${item.mimeType} · ${android.text.format.Formatter.formatShortFileSize(LocalContext.current, item.fileSizeBytes)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            !signedUrl.isNullOrBlank() -> NexoInlineVideoPreview(
                source = signedUrl.orEmpty(),
                modifier = Modifier.fillMaxWidth().height(180.dp),
                contentScale = ContentScale.Fit,
                description = "Album video: ${item.fileName}"
            )
            failed -> NexoErrorState(
                message = "Album video preview could not be loaded.",
                onRetry = { retryCount++ }
            )
            else -> NexoMediaLoadingPlaceholder(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                description = "Loading album video preview",
                shape = RoundedCornerShape(NexoRadii.medium)
            )
        }
    }
    NexoDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun MessageVideoAttachment(
    attachment: NexoMessageAttachmentRow
) {
    var signedUrl by remember(attachment.id) { mutableStateOf<String?>(null) }
    var previewFailed by remember(attachment.id) { mutableStateOf(false) }
    var showPlayer by remember(attachment.id) { mutableStateOf(false) }
    var playbackError by remember(attachment.id) { mutableStateOf(false) }
    var retryCount by remember(attachment.id) { mutableIntStateOf(0) }

    LaunchedEffect(attachment.id, retryCount) {
        signedUrl = null
        previewFailed = false
        val result = MessagingRepository.getAttachmentSignedUrl(attachment)
        if (result.success && !result.data.isNullOrBlank()) {
            signedUrl = result.data
        } else {
            previewFailed = true
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
    ) {
        when {
            showPlayer && !signedUrl.isNullOrBlank() -> {
                key(retryCount) {
                    NexoVideoPlayer(
                        url = signedUrl.orEmpty(),
                        modifier = Modifier.fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(NexoRadii.medium)),
                        shouldPlay = true,
                        repeat = false,
                        muted = false,
                        showControls = true,
                        contentScale = ContentScale.Fit,
                        onFirstFrame = { playbackError = false },
                        onError = { playbackError = true }
                    )
                }
                NexoTextButton(onClick = {
                    showPlayer = false
                    playbackError = false
                }) { Text("Close video preview") }
            }
            !signedUrl.isNullOrBlank() -> {
                NexoVideoPoster(
                    source = signedUrl.orEmpty(),
                    modifier = Modifier.fillMaxWidth().height(176.dp),
                    contentScale = ContentScale.Crop,
                    description = "Video attachment: ${attachment.fileName ?: "video"}",
                    onClick = {
                        playbackError = false
                        showPlayer = true
                    }
                )
            }
            !previewFailed -> {
                NexoMediaLoadingPlaceholder(
                    modifier = Modifier.fillMaxWidth().height(176.dp),
                    description = "Loading video attachment preview",
                    shape = RoundedCornerShape(NexoRadii.medium)
                )
            }
        }

        if (previewFailed) {
            NexoInlineError("Video preview could not be loaded.")
            NexoTextButton(onClick = { retryCount++ }) { Text("Retry") }
        }
        if (playbackError) {
            NexoInlineError("This video couldn't be decoded or played.")
            NexoTextButton(onClick = {
                playbackError = false
                retryCount++
            }) { Text("Retry video") }
        }
    }
}

@Composable
private fun MessageGalleryItem(
    attachment: NexoMessageAttachmentRow,
    imageLoader: ImageLoader,
    onOpen: () -> Unit
) {
    if (attachment.mimeType.orEmpty().startsWith("video/")) {
        MessageVideoAttachment(attachment = attachment)
        NexoDivider(color = MaterialTheme.colorScheme.outlineVariant)
        return
    }

    val context = LocalContext.current
    var signedUrl by remember(attachment.id) { mutableStateOf<String?>(null) }
    var failed by remember(attachment.id) { mutableStateOf(false) }
    var retryCount by remember(attachment.id) { mutableIntStateOf(0) }

    LaunchedEffect(attachment.id, retryCount) {
        signedUrl = null
        failed = false
        val result = MessagingRepository.getAttachmentSignedUrl(attachment)
        if (result.success && !result.data.isNullOrBlank()) signedUrl = result.data
        else failed = true
    }

    Row(
        modifier = Modifier.fillMaxWidth().clickable(
            enabled = signedUrl != null,
            onClickLabel = "Open shared attachment ${attachment.fileName ?: "file"}",
            role = Role.Button,
            onClick = onOpen
        ).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (attachment.mimeType.orEmpty().startsWith("image/") && signedUrl != null) {
            AsyncImage(
                model = signedUrl,
                imageLoader = imageLoader,
                contentDescription = attachment.fileName ?: "Shared image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(NexoRadii.small))
            )
        } else {
            Surface(
                modifier = Modifier.size(64.dp),
                shape = RoundedCornerShape(NexoRadii.small),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = NexoSpacing.sm)) {
            Text(attachment.fileName ?: "Shared attachment", style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            Text(
                buildString {
                    append(attachment.mimeType ?: "File")
                    attachment.fileSizeBytes?.let { append(" · ").append(android.text.format.Formatter.formatShortFileSize(context, it)) }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (failed) {
                Text("Preview unavailable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            } else if (signedUrl == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    NexoInlineProgressIndicator(
                        description = "Loading attachment preview",
                        size = 12.dp
                    )
                    Text(
                        "Loading preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (failed) {
            NexoTextButton(onClick = { retryCount++ }) { Text("Retry") }
        } else {
            NexoTextButton(onClick = onOpen, enabled = signedUrl != null) { Text("Open") }
        }
    }
    NexoDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

internal class NexoChatTransientUiState {
    val isLoading = mutableStateOf(true)
    val isUploadingAttachment = mutableStateOf(false)
    val isSending = mutableStateOf(false)
    val errorMessage = mutableStateOf<String?>(null)
}

@Composable
internal fun rememberNexoChatTransientUiState(
    conversationId: String
): NexoChatTransientUiState = remember(conversationId) {
    NexoChatTransientUiState()
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun ChatScreen(
    conversationId: String,
    otherUserName: String,
    onBack: () -> Unit,
    isGroupConversation: Boolean = false,
    otherUserId: String? = null,
    isBroadcastChannel: Boolean = false,
    onOpenPost: (String) -> Unit = {},
    onOpenProfile: (String) -> Unit = {},
    onOpenGroupConversation: (String, String) -> Unit = { _, _ -> },
    initialDraftText: String? = null
) {
    val hasProfileIntro = !isGroupConversation && !isBroadcastChannel && !otherUserId.isNullOrBlank()
    val messages = remember(conversationId) {
        mutableStateListOf<NexoMessageRow>()
    }

    val messageAttachments = remember(conversationId) {
        mutableStateMapOf<String, List<NexoMessageAttachmentRow>>()
    }

    val messageReceipts = remember(conversationId) {
        mutableStateMapOf<String, NexoMessageReceiptRow>()
    }

    val messageReactions = remember(conversationId) {
        mutableStateMapOf<String, List<NexoMessageReactionRow>>()
    }
    val messageReactionRefreshGuards = remember(conversationId) {
        mutableMapOf<String, NexoLatestRequestGuard>()
    }
    var pollRefreshNonce by remember(conversationId) { mutableStateOf(0) }

    // Message actions are contextual: reveal only after a deliberate long press.
    var selectedActionMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }
    var messageDetailsTarget by remember(conversationId) { mutableStateOf<NexoMessageRow?>(null) }
    var translateMessageTarget by remember(conversationId) { mutableStateOf<NexoMessageRow?>(null) }
    var translationTargetLanguage by remember(conversationId) { mutableStateOf("bn") }
    var translationResult by remember(conversationId) { mutableStateOf<String?>(null) }
    var translationError by remember(conversationId) { mutableStateOf<String?>(null) }
    var isTranslating by remember(conversationId) { mutableStateOf(false) }

    var selectedReactionMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }
    var selectedReactionAnchor by remember(conversationId) {
        mutableStateOf<IntOffset?>(null)
    }
    val messageReactionAnchors = remember(conversationId) {
        mutableStateMapOf<String, IntOffset>()
    }

    var replyingToMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }

    var editingMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }

    var deletingMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }

    var starredMessageIds by remember(conversationId) {
        mutableStateOf<Set<String>>(emptySet())
    }

    var pinnedMessageIds by remember(conversationId) {
        mutableStateOf<Set<String>>(emptySet())
    }

    var currentUserId by remember(conversationId) {
        mutableStateOf<String?>(null)
    }
    var e2eeSession by remember(conversationId, currentUserId) {
        mutableStateOf<NexoE2eeSessionContext?>(null)
    }
    var e2eeLoaded by remember(conversationId, currentUserId) {
        mutableStateOf(false)
    }
    var e2eeLoadError by remember(conversationId, currentUserId) {
        mutableStateOf<String?>(null)
    }
    var e2eeLastFetchedAtMs by remember(conversationId, currentUserId) {
        mutableLongStateOf(0L)
    }
    // Cache (plaintext, peerFingerprint, encryptedEnvelope) by clientMessageId so idempotent retries send identical ciphertext.
    var e2eeWireCache by remember(conversationId, currentUserId) {
        mutableStateOf<Map<String, Triple<String, String?, String>>>(emptyMap())
    }
    var showE2eeDialog by remember(conversationId, currentUserId) {
        mutableStateOf(false)
    }
    var e2eeWorking by remember(conversationId, currentUserId) {
        mutableStateOf(false)
    }
    var e2eeError by remember(conversationId, currentUserId) {
        mutableStateOf<String?>(null)
    }
    fun resolveDisplayBody(rawBody: String?): String {
        val text = rawBody.orEmpty()
        if (!NexoE2eeCrypto.isEncryptedEnvelope(text)) return text
        return e2eeSession?.decryptForDisplay(text) ?: NexoE2eeCrypto.UNDECRYPTABLE_PLACEHOLDER
    }
    val e2eeContext = LocalContext.current
    suspend fun refreshE2eeSession(force: Boolean = false): Result<NexoE2eeSessionContext?> {
        if (isGroupConversation || isBroadcastChannel) {
            e2eeSession = null
            e2eeLoaded = true
            e2eeLoadError = null
            return Result.success(null)
        }
        val uid = currentUserId ?: MessagingRepository.currentUserId()
        if (uid.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Sign in to verify Secret Chat status."))
        }
        val nowMs = android.os.SystemClock.elapsedRealtime()
        val current = e2eeSession
        if (!force && e2eeLoaded && current != null && e2eeLoadError == null && (nowMs - e2eeLastFetchedAtMs) < 10_000L) {
            return Result.success(current)
        }
        val loaded = E2eeRepository.loadConversationSession(e2eeContext, conversationId, uid)
        loaded.onSuccess { session ->
            e2eeSession = session
            e2eeLoaded = true
            e2eeLoadError = null
            e2eeLastFetchedAtMs = android.os.SystemClock.elapsedRealtime()
        }.onFailure { err ->
            e2eeLoadError = err.message ?: "Secret Chat status could not be verified."
        }
        return loaded
    }
    suspend fun prepareWireTextForDirectChat(
        plaintext: String,
        clientMessageId: String?,
        forceEncryptExistingE2ee: Boolean = false
    ): Result<String> {
        if (isGroupConversation || isBroadcastChannel) {
            return Result.success(plaintext)
        }
        val session = refreshE2eeSession(force = false).getOrElse { err ->
            return Result.failure(
                IllegalStateException(
                    err.message ?: "Could not verify Secret Chat encryption status. Please try again."
                )
            )
        } ?: return Result.failure(
            IllegalStateException("Could not verify Secret Chat encryption status. Please try again.")
        )

        val mustEncrypt = session.state.enabled || forceEncryptExistingE2ee
        if (!mustEncrypt) {
            return Result.success(plaintext)
        }
        if (!session.localKeyPublishedAndSynced) {
            return Result.failure(
                IllegalStateException("Your device encryption key is not synced yet. Please retry before sending in Secret Chat.")
            )
        }
        if (session.conversationKey == null) {
            return Result.failure(
                IllegalStateException(
                    "Secret Chat is waiting for $otherUserName to open this conversation and publish their device encryption key."
                )
            )
        }
        val peerFp = session.state.peerKeyFingerprint
        if (clientMessageId != null) {
            val cached = e2eeWireCache[clientMessageId]
            if (cached != null && cached.first == plaintext && cached.second == peerFp) {
                return Result.success(cached.third)
            }
        }
        val encrypted = session.encryptRequired(plaintext)
            ?: return Result.failure(
                IllegalStateException("Message could not be encrypted on this device.")
            )
        if (encrypted.length > 10_000) {
            return Result.failure(
                IllegalStateException("This Secret Chat message is too long after encryption. Shorten it slightly and try again.")
            )
        }
        if (clientMessageId != null) {
            e2eeWireCache = (e2eeWireCache + (clientMessageId to Triple(plaintext, peerFp, encrypted)))
                .entries.toList().takeLast(8).associate { it.key to it.value }
        }
        return Result.success(encrypted)
    }
    var groupMemberProfiles by remember(conversationId) {
        mutableStateOf<Map<String, NexoOtherMemberProfile>>(emptyMap())
    }

    var typingChannel by remember(conversationId) {
        mutableStateOf<RealtimeChannel?>(null)
    }
    // Track each remote sender independently so one group member's "stopped"
    // event cannot hide another member who is still typing.
    val typingUsers = remember(conversationId) {
        mutableStateMapOf<String, Long>()
    }
    var isTypingBroadcastActive by remember(conversationId) {
        mutableStateOf(false)
    }
    var typingBroadcastState by remember(conversationId) {
        mutableStateOf(NexoTypingBroadcastState())
    }
    var typingStopJob by remember(conversationId) {
        mutableStateOf<Job?>(null)
    }
    // Refresh remote typing timestamps during long typing sessions. The
    // receiver expires silent indicators after six seconds.
    var typingHeartbeatJob by remember(conversationId) {
        mutableStateOf<Job?>(null)
    }

    LaunchedEffect(conversationId, isGroupConversation) {
        groupMemberProfiles = emptyMap()
        if (isGroupConversation) {
            try {
                groupMemberProfiles = GroupRepository.loadGroupMembers(conversationId)
                    .mapNotNull { it.profile }
                    .associateBy { it.userId }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Message content remains available if a member avatar cannot be loaded.
            }
        }
    }

    var canPinGroupMessages by remember(conversationId) {
        mutableStateOf(false)
    }
    var canPublishChannel by remember(conversationId) {
        mutableStateOf(false)
    }

    var isConversationMuted by remember(conversationId) {
        mutableStateOf(false)
    }

    var showNotificationSettingsDialog by remember(conversationId) { mutableStateOf(false) }
    var showConversationReportDialog by remember(conversationId) { mutableStateOf(false) }
    var showDeleteConversationDialog by remember(conversationId) { mutableStateOf(false) }
    var isDeletingConversation by remember(conversationId) { mutableStateOf(false) }
    var showMemberPreferencesDialog by remember(conversationId) { mutableStateOf(false) }
    var memberNickname by remember(conversationId) { mutableStateOf("") }
    var otherMemberProfile by remember(conversationId) { mutableStateOf<NexoOtherMemberProfile?>(null) }
    var isLoadingOtherMemberProfile by remember(conversationId) { mutableStateOf(false) }
    var typingIndicatorEnabled by remember(conversationId) { mutableStateOf(true) }
    var autoSavePhotosEnabled by remember(conversationId) { mutableStateOf(false) }
    var isLoadingMemberPreferences by remember(conversationId) { mutableStateOf(false) }
    var isSavingMemberPreferences by remember(conversationId) { mutableStateOf(false) }
    var memberPreferencesError by remember(conversationId) { mutableStateOf<String?>(null) }
    var showReadReceiptDialog by remember(conversationId) { mutableStateOf(false) }
    var showReadReceipts by remember(conversationId) { mutableStateOf(true) }
    var selectedReadReceipts by remember(conversationId) { mutableStateOf(true) }
    var isLoadingReadReceipts by remember(conversationId) { mutableStateOf(false) }
    var isUpdatingReadReceipts by remember(conversationId) { mutableStateOf(false) }
    var readReceiptSettingsError by remember(conversationId) { mutableStateOf<String?>(null) }
    var showMessagingPermissionsDialog by remember(conversationId) { mutableStateOf(false) }
    var messagingPrivacy by remember(conversationId) { mutableStateOf("friends_only") }
    var selectedMessagingPrivacy by remember(conversationId) { mutableStateOf("friends_only") }
    var isLoadingMessagingPrivacy by remember(conversationId) { mutableStateOf(false) }
    var isUpdatingMessagingPrivacy by remember(conversationId) { mutableStateOf(false) }
    var messagingPrivacyError by remember(conversationId) { mutableStateOf<String?>(null) }
    var showEncryptionInfoDialog by remember(conversationId) { mutableStateOf(false) }
    var showCreateGroupDialog by remember(conversationId) { mutableStateOf(false) }
    var createGroupTitle by remember(conversationId) {
        mutableStateOf("Group with $otherUserName")
    }
    var isCreatingGroup by remember(conversationId) { mutableStateOf(false) }
    var createGroupError by remember(conversationId) { mutableStateOf<String?>(null) }

    var showConversationMenu by remember(conversationId) {
        mutableStateOf(false)
    }
    var showPollComposer by remember(conversationId) { mutableStateOf(false) }

    var showPinnedMessagesDialog by remember(conversationId) { mutableStateOf(false) }
    var pinnedMessages by remember(conversationId) { mutableStateOf<List<NexoPinnedMessageRow>>(emptyList()) }
    var isLoadingPinnedMessages by remember(conversationId) { mutableStateOf(false) }
    var pinnedMessagesLoadError by remember(conversationId) { mutableStateOf<String?>(null) }

    var showMediaGallery by remember(conversationId) { mutableStateOf(false) }
    var galleryAttachments by remember(conversationId) { mutableStateOf<List<NexoMessageAttachmentRow>>(emptyList()) }
    var isLoadingMediaGallery by remember(conversationId) { mutableStateOf(false) }
    var mediaGalleryLoadError by remember(conversationId) { mutableStateOf<String?>(null) }
    var mediaGalleryFilter by remember(conversationId) { mutableStateOf("All") }
    var showAlbumsDialog by remember(conversationId) { mutableStateOf(false) }
    var showAlbumItemsDialog by remember(conversationId) { mutableStateOf(false) }
    var conversationAlbums by remember(conversationId) { mutableStateOf<List<NexoConversationAlbumRow>>(emptyList()) }
    var selectedAlbum by remember(conversationId) { mutableStateOf<NexoConversationAlbumRow?>(null) }
    var selectedAlbumItems by remember(conversationId) { mutableStateOf<List<NexoConversationAlbumItemRow>>(emptyList()) }
    var albumTitleDraft by remember(conversationId) { mutableStateOf("") }
    var isLoadingAlbums by remember(conversationId) { mutableStateOf(false) }
    var albumsLoadError by remember(conversationId) { mutableStateOf<String?>(null) }
    var isCreatingAlbum by remember(conversationId) { mutableStateOf(false) }
    var isLoadingAlbumItems by remember(conversationId) { mutableStateOf(false) }
    var albumItemsLoadError by remember(conversationId) { mutableStateOf<String?>(null) }
    var isUploadingAlbumItem by remember(conversationId) { mutableStateOf(false) }

    var isUpdatingMute by remember(conversationId) {
        mutableStateOf(false)
    }

    var disappearingTimerSeconds by remember(conversationId) {
        mutableIntStateOf(0)
    }
    var selectedDisappearingTimerSeconds by remember(conversationId) {
        mutableIntStateOf(0)
    }
    var showDisappearingTimerDialog by remember(conversationId) {
        mutableStateOf(false)
    }
    var chatTheme by remember(conversationId) { mutableStateOf("default") }
    var selectedChatTheme by remember(conversationId) { mutableStateOf("default") }
    var showChatThemeDialog by remember(conversationId) { mutableStateOf(false) }
    var isUpdatingChatTheme by remember(conversationId) { mutableStateOf(false) }
    var isUpdatingDisappearingTimer by remember(conversationId) {
        mutableStateOf(false)
    }
    val activeAccountSlotId = NexoSupabase.activeAccountSlotId()
    val quickEmojiContext = LocalContext.current
    var quickReactionEmoji by remember(conversationId, activeAccountSlotId) {
        mutableStateOf(NexoMessengerQuickEmojiStore.getQuickEmoji(quickEmojiContext, activeAccountSlotId, conversationId))
    }
    var showChatInfoDialog by remember(conversationId) { mutableStateOf(false) }
    var showQuickEmojiDialog by remember(conversationId) { mutableStateOf(false) }
    var composerToolsExpanded by remember(conversationId) { mutableStateOf(false) }

    var messageDraft by remember(conversationId, initialDraftText) {
        mutableStateOf(initialDraftText.orEmpty().take(500))
    }
    var draftClientMessageId by remember(conversationId) {
        mutableStateOf(UUID.randomUUID().toString())
    }
    var draftClientMessageBody by remember(conversationId) { mutableStateOf<String?>(null) }
    var textSendErrorMessage by remember(conversationId) { mutableStateOf<String?>(null) }
    var showStickerPicker by remember(conversationId) { mutableStateOf(false) }
    var stickerSearchQuery by remember(conversationId) { mutableStateOf("") }
    var selectedStickerPack by remember(conversationId) { mutableStateOf("All") }
    var pendingStickerBody by remember(conversationId) { mutableStateOf<String?>(null) }
    var pendingStickerClientMessageId by remember(conversationId) {
        mutableStateOf(UUID.randomUUID().toString())
    }
    var pendingStickerClientMessageBody by remember(conversationId) { mutableStateOf<String?>(null) }
    var stickerSendErrorMessage by remember(conversationId) { mutableStateOf<String?>(null) }

    val transientUiState = rememberNexoChatTransientUiState(conversationId)
    val conversationRefreshGuard = remember(conversationId) { NexoLatestRequestGuard() }
    var conversationSettingsJob by remember(conversationId) { mutableStateOf<Job?>(null) }
    val receiptRefreshGuard = remember(conversationId) { NexoLatestRequestGuard() }
    var isLoading by transientUiState.isLoading

    var isLoadingOlderMessages by remember(conversationId) { mutableStateOf(false) }
    val olderMessagePageRequestGuard = remember(conversationId) { NexoLatestRequestGuard() }
    var hasOlderMessages by remember(conversationId) { mutableStateOf(false) }
    var olderMessagesLoadError by remember(conversationId) { mutableStateOf<String?>(null) }
    var pendingPrependCount by remember(conversationId) { mutableIntStateOf(0) }
    var pendingReplyJumpId by remember(conversationId) { mutableStateOf<String?>(null) }
    var preservedFirstVisibleIndex by remember(conversationId) { mutableIntStateOf(0) }
    var preservedFirstVisibleOffset by remember(conversationId) { mutableIntStateOf(0) }

    var isUploadingAttachment by transientUiState.isUploadingAttachment
    var isRecordingVoice by remember(conversationId) { mutableStateOf(false) }
    var voiceRecordingFile by remember(conversationId) { mutableStateOf<File?>(null) }
    var voiceRecorder by remember(conversationId) { mutableStateOf<MediaRecorder?>(null) }
    var voiceRecordingStartedAt by remember(conversationId) { mutableLongStateOf(0L) }
    var voiceRecordingElapsedSeconds by remember(conversationId) { mutableIntStateOf(0) }
    var isSendingVoice by remember(conversationId) { mutableStateOf(false) }

    var isSending by transientUiState.isSending
    var errorMessage by transientUiState.errorMessage

    var isSearchVisible by remember(conversationId) {
        mutableStateOf(false)
    }

    var searchQuery by remember(conversationId) {
        mutableStateOf("")
    }

    var searchResults by remember(conversationId) {
        mutableStateOf<List<NexoMessageSearchResult>>(emptyList())
    }

    var isSearching by remember(conversationId) {
        mutableStateOf(false)
    }

    var forwardingMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }

    var forwardDestinations by remember(conversationId) {
        mutableStateOf<List<NexoConversationSummary>>(emptyList())
    }

    var isLoadingForwardDestinations by remember(conversationId) {
        mutableStateOf(false)
    }
    var forwardDestinationsLoadError by remember(conversationId) {
        mutableStateOf<String?>(null)
    }

    var isForwarding by remember(conversationId) {
        mutableStateOf(false)
    }

    var statusMessage by remember(conversationId) {
        mutableStateOf<String?>(null)
    }

    var reportingMessage by remember(conversationId) {
        mutableStateOf<NexoMessageRow?>(null)
    }

    var reportReason by remember(conversationId) { mutableStateOf("") }
    var reportDetails by remember(conversationId) { mutableStateOf("") }
    var isSubmittingReport by remember(conversationId) { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(conversationId, otherUserId) {
        if (isGroupConversation || isBroadcastChannel || otherUserId.isNullOrBlank()) {
            otherMemberProfile = null
            return@LaunchedEffect
        }
        isLoadingOtherMemberProfile = true
        otherMemberProfile = try {
            ProfileRepository.loadOtherMemberProfile(otherUserId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        isLoadingOtherMemberProfile = false
    }

    val resolvedE2eeUid = currentUserId ?: MessagingRepository.currentUserId()
    LaunchedEffect(conversationId, resolvedE2eeUid, isGroupConversation, isBroadcastChannel) {
        if (isGroupConversation || isBroadcastChannel || resolvedE2eeUid.isNullOrBlank()) {
            e2eeSession = null
            e2eeLoaded = true
            e2eeLoadError = null
            return@LaunchedEffect
        }
        refreshE2eeSession(force = true)
    }

    LaunchedEffect(conversationId) {
        val preferences = MessagingRepository.loadConversationMemberPreferences(conversationId)
        if (preferences.success) {
            memberNickname = preferences.data?.nickname.orEmpty()
            typingIndicatorEnabled = preferences.data?.typingIndicatorEnabled ?: true
            autoSavePhotosEnabled = preferences.data?.autoSavePhotos ?: false
        }
    }

    val autoSavePhotoAttachments = messageAttachments.values
        .flatten()
        .filter { it.mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif") }
    LaunchedEffect(
        conversationId,
        autoSavePhotosEnabled,
        autoSavePhotoAttachments.map { it.id }.joinToString("|")
    ) {
        if (autoSavePhotosEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            for (attachment in autoSavePhotoAttachments) {
                if (NexoMessengerPhotoSaver.wasSaved(context, attachment.id)) continue
                val message = messages.firstOrNull { it.id == attachment.messageId } ?: continue
                if (message.senderId == currentUserId) continue
                val signed = MessagingRepository.getAttachmentSignedUrl(attachment)
                val url = signed.data?.takeIf { signed.success && it.startsWith("https://") } ?: continue
                try {
                    NexoMessengerPhotoSaver.save(
                        context = context,
                        signedUrl = url,
                        fileName = attachment.fileName,
                        mimeType = attachment.mimeType
                    )
                    NexoMessengerPhotoSaver.markSaved(context, attachment.id)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Auto-save is best-effort and must never block message reading.
                }
            }
        }
    }

    val density = LocalDensity.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.roundToPx() }
    val screenHeightPx = with(density) { LocalConfiguration.current.screenHeightDp.dp.roundToPx() }


    val lifecycleOwner = LocalLifecycleOwner.current
    var appInForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    var isCallUiActive by remember(conversationId) { mutableStateOf(false) }
    var isStartingCall by remember(conversationId) { mutableStateOf(false) }
    var callDiagnosticActionId by remember(conversationId) { mutableStateOf<String?>(null) }
    var incomingCall by remember(conversationId) { mutableStateOf<NexoCallSessionRow?>(null) }
    var pendingCallAction by remember(conversationId) { mutableStateOf<PendingCallAction?>(null) }

    fun openCallUi(result: NexoCallResult) {
        if (!result.success) {
            CallDiagnostics.record(
                "call_ui_launch_blocked",
                "The call repository did not accept the session; provider UI was not launched."
            )
            errorMessage = result.error ?: "The call session was not accepted. Please try again."
            return
        }
        val token = result.authToken
        val callId = result.callId
        val type = result.callType
        CallDiagnostics.record("call_ui_result_received", "success=${result.success}; token_present=${!token.isNullOrBlank()}; call_type=${type.orEmpty()}")
        if (token.isNullOrBlank() || callId.isNullOrBlank() || type.isNullOrBlank()) {
            CallDiagnostics.record("call_ui_result_invalid", "Call result was missing call ID, call type, or participant token.")
            errorMessage = "The call could not be started. Please try again."
            return
        }
        try {
            CallDiagnostics.record("call_ui_launch_begin", "Launching provider UI for call_type=$type.")
            isCallUiActive = true
            launchNexoRealtimeKitMeeting(
                context = context,
                authToken = token,
                callType = type,
                onCallEnded = {
                    isCallUiActive = false
                    CallRepository.endCallInBackground(callId)
                },
                onCallError = { message ->
                    errorMessage = message
                }
            )
        } catch (error: Exception) {
            val safeDetail = buildNexoCallLaunchFailureDetail(type, error)
            // Route the Throwable through the app-wide sanitizer. Do not pass
            // raw exception messages or request/provider details to logcat or
            // Crashlytics directly from this call-launch path.
            CallDiagnostics.record(
                "call_ui_launch_failed",
                safeDetail,
                error
            )
            android.util.Log.e(
                "NEXO_CALL",
                "Unable to launch RealtimeKit screen. $safeDetail"
            )
            isCallUiActive = false
            CallRepository.endCallInBackground(callId)
            errorMessage = error.message?.takeIf { it.isNotBlank() }
                ?: "Unable to open the calling screen. Check your camera and microphone permissions."
        }
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val pending = pendingCallAction
        pendingCallAction = null
        if (pending == null) return@rememberLauncherForActivityResult

        // Check the final permission state, including permissions that were
        // already granted before this request was launched.
        val microphoneGranted = context.checkSelfPermission(
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val cameraGranted = pending.callType != "video" ||
            context.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED

        if (!microphoneGranted || !cameraGranted) {
            callDiagnosticActionId?.let { NexoDiagnostics.actionResult(it, "blocked", "microphone_granted=$microphoneGranted; camera_granted=$cameraGranted") }
            isStartingCall = false
            errorMessage = if (pending.callType == "video") {
                "Camera and microphone access are needed for a video call. Allow both in app permissions and try again."
            } else {
                "Microphone access is needed for an audio call. Allow it in app permissions and try again."
            }
            return@rememberLauncherForActivityResult
        }

        scope.launch {
            isStartingCall = true
            errorMessage = null
            android.util.Log.i("NEXO_CALL", "Starting call after permission approval.")
            CallDiagnostics.record("call_permission_result", "Permissions granted; action=${pending.action}; call_type=${pending.callType}.")
            callDiagnosticActionId?.let { NexoDiagnostics.record("permission_result", "action_id=$it; microphone_granted=$microphoneGranted; camera_granted=$cameraGranted") }
            val result = when (pending.action) {
                "start" -> CallRepository.startCall(conversationId, pending.callType)
                "join" -> {
                    val callId = pending.callId
                    if (callId.isNullOrBlank()) {
                        NexoCallResult(success = false, error = "This call is no longer available.")
                    } else {
                        CallRepository.joinCall(callId)
                    }
                }
                else -> NexoCallResult(success = false, error = "Unable to continue the call.")
            }
            if (result.success) {
                CallDiagnostics.record("call_backend_action_completed", "action=${pending.action}; success=true; call_type=${result.callType.orEmpty()}.")
                callDiagnosticActionId?.let { NexoDiagnostics.received(it, "call_backend_action_completed", "success=true") }
                if (pending.action == "join") incomingCall = null
                openCallUi(result)
            } else {
                CallDiagnostics.record("call_backend_action_failed", "action=${pending.action}; error=${result.error.orEmpty()}")
                callDiagnosticActionId?.let { NexoDiagnostics.actionResult(it, "failed", "backend_action=${pending.action}") }
                errorMessage = result.error ?: if (pending.action == "join") {
                    "Unable to join the call."
                } else {
                    "Unable to start the call."
                }
            }
            isStartingCall = false
        }
    }

    fun requestCallAccess(action: String, type: String, callId: String? = null) {
        if (isStartingCall || pendingCallAction != null) return
        val diagnosticActionId = NexoDiagnostics.beginAction("Chat", "$action $type call")
        callDiagnosticActionId = diagnosticActionId
        NexoDiagnostics.expect(diagnosticActionId, "call_backend_action_completed", 25000L)
        val requiredPermissions = if (type == "video") {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missingPermissions = requiredPermissions.filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingPermissions.isEmpty()) {
            pendingCallAction = PendingCallAction(action, type, callId)
            // Reuse the same permission-result path for already-granted permissions.
            scope.launch {
                isStartingCall = true
                errorMessage = null
                android.util.Log.i("NEXO_CALL", "Starting " + type + " call.")
                CallDiagnostics.record("call_permission_already_granted", "action=$action; call_type=$type.")
                val result = when (action) {
                    "start" -> CallRepository.startCall(conversationId, type)
                    "join" -> callId?.let { CallRepository.joinCall(it) }
                        ?: NexoCallResult(success = false, error = "This call is no longer available.")
                    else -> NexoCallResult(success = false, error = "Unable to continue the call.")
                }
                pendingCallAction = null
                if (result.success) {
                    CallDiagnostics.record("call_backend_action_completed", "action=$action; success=true; call_type=${result.callType.orEmpty()}.")
                    callDiagnosticActionId?.let { NexoDiagnostics.received(it, "call_backend_action_completed", "success=true") }
                    if (action == "join") incomingCall = null
                    openCallUi(result)
                } else {
                    CallDiagnostics.record("call_backend_action_failed", "action=$action; error=${result.error.orEmpty()}")
                    callDiagnosticActionId?.let { NexoDiagnostics.actionResult(it, "failed", "backend_action=$action") }
                    errorMessage = result.error ?: "Unable to continue the call."
                }
                isStartingCall = false
            }
            return
        }

        pendingCallAction = PendingCallAction(action, type, callId)
        isStartingCall = true
        errorMessage = null
        callPermissionLauncher.launch(missingPermissions.toTypedArray())
    }

    fun startCall(type: String) {
        requestCallAccess(action = "start", type = type)
    }

    DisposableEffect(lifecycleOwner, conversationId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    appInForeground = true
                    NexoDiagnostics.record("call_screen_foreground")
                    scope.launch {
                        try {
                            NexoSupabase.client.auth.refreshCurrentSession()
                            NexoDiagnostics.record("call_auth_session_refreshed", "source=foreground_resume")
                            if (!isCallUiActive && !isBroadcastChannel) {
                                incomingCall = CallRepository.loadIncomingCall(conversationId)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            NexoDiagnostics.record("call_auth_refresh_failed", "source=foreground_resume", error)
                        }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    appInForeground = false
                    NexoDiagnostics.record("call_screen_background")
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(conversationId, isBroadcastChannel) {
        if (isBroadcastChannel) return@LaunchedEffect
        val userId = MessagingRepository.currentUserId() ?: return@LaunchedEffect
        suspend fun refreshIncomingCall() {
            if (!appInForeground || isCallUiActive) return
            incomingCall = CallRepository.loadIncomingCall(conversationId)
        }
        if (appInForeground && !isCallUiActive) {
            try {
                NexoSupabase.client.auth.refreshCurrentSession()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                NexoDiagnostics.record("call_auth_refresh_failed", "source=call_screen_open", error)
            }
            refreshIncomingCall()
        }
        // Keep the existing 5-second server reconciliation alive even when
        // Realtime cannot establish or later loses its subscription.
        val refreshJob = launch {
            while (true) {
                delay(5_000)
                if (appInForeground && !isCallUiActive) refreshIncomingCall()
            }
        }

        try {
            val retryDelaysMs = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L)
            var reconnectAttempt = 0

            while (true) {
                val realtimeClient = NexoSupabase.client
                val channel = realtimeClient.channel(
                    "nexo:call-invites:$userId:$conversationId"
                )
                val inserts = channel.postgresChangeFlow<PostgresAction.Insert>(
                    schema = "public"
                ) {
                    table = "call_participants"
                    filter("user_id", FilterOperator.EQ, userId)
                }
                val updates = channel.postgresChangeFlow<PostgresAction.Update>(
                    schema = "public"
                ) {
                    table = "call_participants"
                    filter("user_id", FilterOperator.EQ, userId)
                }
                val hasEverSubscribed = AtomicBoolean(false)
                val disconnectedSignal = CompletableDeferred<Unit>()

                val insertCollector = launch {
                    inserts.collect {
                        if (appInForeground && !isCallUiActive) refreshIncomingCall()
                    }
                }
                val updateCollector = launch {
                    updates.collect {
                        if (appInForeground && !isCallUiActive) refreshIncomingCall()
                    }
                }
                val statusCollector = launch {
                    channel.status.collect { channelStatus ->
                        val channelReady =
                            channelStatus == RealtimeChannel.Status.SUBSCRIBED
                        if (channelReady) hasEverSubscribed.set(true)

                        if (
                            shouldRestartNexoRealtimeChannel(
                                hasEverSubscribed = hasEverSubscribed.get(),
                                isCurrentlySubscribed = channelReady
                            )
                        ) {
                            disconnectedSignal.complete(Unit)
                        }
                    }
                }

                try {
                    channel.subscribe(blockUntilSubscribed = true)
                    hasEverSubscribed.set(true)
                    reconnectAttempt = 0
                    NexoDiagnostics.record(
                        "call_invites_realtime_subscribed",
                        "subscription=active; fallback_poll_ms=5000"
                    )
                    // Catch invitations that arrived between the previous
                    // channel closing and this replacement subscription.
                    refreshIncomingCall()
                    disconnectedSignal.await()
                    NexoDiagnostics.record(
                        "call_invites_realtime_connection_lost",
                        "subscription_lost=true; reconnect_scheduled=true"
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    NexoDiagnostics.record(
                        "call_invites_realtime_unavailable",
                        "reconnect_scheduled=true; fallback_poll_ms=5000",
                        error
                    )
                } finally {
                    statusCollector.cancel()
                    insertCollector.cancel()
                    updateCollector.cancel()
                    try {
                        realtimeClient.realtime.removeChannel(channel)
                    } catch (_: Exception) {
                        // Best-effort cleanup must not replace screen cancellation.
                    }
                }

                reconnectAttempt += 1
                val retryIndex =
                    (reconnectAttempt - 1).coerceIn(0, retryDelaysMs.lastIndex)
                delay(retryDelaysMs[retryIndex])
            }
        } finally {
            refreshJob.cancel()
        }
    }
    val gifImageLoader = remember(context.applicationContext) {
        ImageLoader.Builder(context.applicationContext)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    DisposableEffect(gifImageLoader) {
        onDispose {
            gifImageLoader.shutdown()
        }
    }
    val listState = rememberLazyListState()
    val showJumpToLatest by remember {
        derivedStateOf {
            messages.isNotEmpty() && listState.firstVisibleItemIndex < messages.lastIndex - 2
        }
    }

    var otherUserOnline by remember(conversationId) {
        mutableStateOf<Boolean?>(null)
    }
    var otherUserLastActive by remember(conversationId) {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(otherUserId, isGroupConversation) {
        otherUserOnline = null
        otherUserLastActive = null

        if (!isGroupConversation && !otherUserId.isNullOrBlank()) {
            otherUserLastActive = PresenceRepository.getLastActive(otherUserId)

            try {
                PresenceRepository.observeOnlineStatus(otherUserId).collect { online ->
                    otherUserOnline = online
                    if (online) {
                        otherUserLastActive = null
                    } else {
                        otherUserLastActive = PresenceRepository.getLastActive(otherUserId)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the independently loaded last-seen value if Realtime is unavailable.
            }
        }
    }

    BackHandler {
        if (selectedActionMessage != null) {
            selectedActionMessage = null
        } else {
            onBack()
        }
    }

    fun safeError(raw: String?, fallback: String): String {
        val value = raw.orEmpty().lowercase(Locale.ROOT)

        return when {
            value.contains("network") ||
            value.contains("timeout") ||
            value.contains("connection") ->
                "Please check your internet connection and try again."

            value.contains("jwt") ||
            value.contains("token") ||
            value.contains("authorization") ||
            value.contains("bearer") ||
            value.contains("headers") ||
            value.contains("postgrest") ||
            value.contains("supabase") ||
            value.contains("https://") ||
            value.contains("http://") ||
            value.contains("row-level security") ||
            value.contains("permission denied") ->
                fallback

            else -> fallback
        }
    }


    suspend fun refreshMessageReceipts(
        loadedMessages: List<NexoMessageRow>,
        isParentRequestCurrent: () -> Boolean = { true }
    ) {
        val requestId = receiptRefreshGuard.begin()
        fun isLatestRequest() = receiptRefreshGuard.isLatest(requestId)

        val myUserId = currentUserId ?: return
        val messageIds = loadedMessages
            .filter { it.senderId == myUserId }
            .map { it.id }
            .distinct()

        if (messageIds.isEmpty()) {
            if (isLatestRequest() && isParentRequestCurrent()) messageReceipts.clear()
            return
        }

        try {
            val result = MessagingRepository.loadMessageReceipts(messageIds)
            if (result.success && isLatestRequest() && isParentRequestCurrent()) {
                messageReceipts.clear()
                result.data.orEmpty()
                    .filter { it.userId != myUserId }
                    .forEach { receipt ->
                        messageReceipts[receipt.messageId] = receipt
                    }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Receipt loading must never interrupt messaging.
        }
    }

    suspend fun refreshMessageReactions(messageId: String) {
        if (messageId.isBlank()) return
        val guard = messageReactionRefreshGuards.getOrPut(messageId) {
            NexoLatestRequestGuard()
        }
        val requestId = guard.begin()
        val result = MessagingRepository.loadMessageReactions(listOf(messageId))
        if (result.success && guard.isLatest(requestId)) {
            val rows = result.data.orEmpty().filter { it.messageId == messageId }
            if (rows.isEmpty()) {
                messageReactions.remove(messageId)
            } else {
                messageReactions[messageId] = rows
            }
        }
    }

    suspend fun loadConversation(
        refreshMode: NexoConversationRefreshMode = NexoConversationRefreshMode.MESSAGES_ONLY
    ) {
        conversationSettingsJob?.cancel()
        conversationSettingsJob = null
        val requestId = conversationRefreshGuard.begin()
        fun isLatestRequest() = conversationRefreshGuard.isLatest(requestId)

        // Supersede page and message-reaction reads from an earlier screen snapshot.
        olderMessagePageRequestGuard.begin()
        isLoadingOlderMessages = false
        messageReactionRefreshGuards.values.forEach { it.begin() }

        isLoading = messages.isEmpty()
        errorMessage = null

        try {
            val loadedUserId = MessagingRepository.currentUserId()
            if (!isLatestRequest()) return
            currentUserId = loadedUserId

            loadNexoConversationPageAlongsideSettings(
                loadPage = {
                    MessagingRepository.loadMessages(
                        conversationId = conversationId,
                        limit = 100,
                        offset = 0
                    )
                },
                loadSettings = {
                    if (refreshMode.includeConversationSettings) {
                        coroutineScope {
                            val memberRole = async {
                                if (isGroupConversation) {
                                    try {
                                        GroupRepository.currentMemberRole(conversationId)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        null
                                    }
                                } else null
                            }
                            val timer = async {
                                MessagingRepository.loadConversationDisappearingTimer(conversationId)
                            }
                            val muted = async {
                                MessagingRepository.loadMutedConversations()
                            }

                            val currentMemberRole = memberRole.await()
                            val timerResult = timer.await()
                            val mutedResult = muted.await()

                            if (isLatestRequest()) {
                                canPinGroupMessages =
                                    if (isGroupConversation) currentMemberRole == "admin" else true
                                canPublishChannel =
                                    !isBroadcastChannel || currentMemberRole == "admin"

                                if (timerResult.success) {
                                    disappearingTimerSeconds = timerResult.data ?: 0
                                    selectedDisappearingTimerSeconds = disappearingTimerSeconds
                                }
                                if (mutedResult.success) {
                                    isConversationMuted = mutedResult.data.orEmpty()
                                        .any { it.conversationId == conversationId }
                                }
                            }
                        }
                    }
                },
                isCurrentRequest = { isLatestRequest() },
                onSettingsJobChanged = { job, active ->
                    if (active) {
                        conversationSettingsJob = job
                    } else if (conversationSettingsJob === job) {
                        conversationSettingsJob = null
                    }
                },
                onPageLoaded = { result ->
                    if (!result.success) {
                        errorMessage = safeError(
                            result.error,
                            "Unable to load messages. Please try again."
                        )
                        if (isLatestRequest()) isLoading = false
                    } else {
                        val loadedMessages = result.data.orEmpty()
                        val messageIds = loadedMessages.map { it.id }
                        val activeMessageIds = messageIds.toSet()
                        messageReactionRefreshGuards.keys
                            .filterNot { it in activeMessageIds }
                            .forEach { staleId ->
                                messageReactionRefreshGuards.remove(staleId)?.begin()
                                messageReactions.remove(staleId)
                            }
                        val reactionRequestIds = messageIds.associateWith { messageId ->
                            messageReactionRefreshGuards.getOrPut(messageId) {
                                NexoLatestRequestGuard()
                            }.begin()
                        }

                        // Start independent metadata work only after the page is visible
                        // and the chat controls can be used. Read receipts still follow
                        // the bulk mark-read RPC inside their own task.
                        val metadataLoads = buildList<suspend () -> Unit> {
                            add {
                                val attachmentResult =
                                    MessagingRepository.loadMessageAttachments(messageIds)
                                if (isLatestRequest() && attachmentResult.success) {
                                    messageAttachments.clear()
                                    attachmentResult.data.orEmpty()
                                        .groupBy { it.messageId }
                                        .forEach { (messageId, rows) ->
                                            messageAttachments[messageId] = rows
                                        }
                                }
                            }
                            add {
                                val reactionResult =
                                    MessagingRepository.loadMessageReactions(messageIds)
                                if (isLatestRequest() && reactionResult.success) {
                                    val reactionsByMessage = reactionResult.data.orEmpty()
                                        .groupBy { it.messageId }
                                    messageIds.forEach { messageId ->
                                        val guard = messageReactionRefreshGuards[messageId]
                                        val reactionRequestId = reactionRequestIds[messageId]
                                        if (guard != null && reactionRequestId != null &&
                                            guard.isLatest(reactionRequestId)
                                        ) {
                                            val rows = reactionsByMessage[messageId].orEmpty()
                                            if (rows.isEmpty()) messageReactions.remove(messageId)
                                            else messageReactions[messageId] = rows
                                        }
                                    }
                                }
                            }
                            add {
                                // This RPC also clears manual-unread state and applies
                                // disappearing-message rules, so it must run for empty pages.
                                val receiptResult =
                                    MessagingRepository.markConversationRead(conversationId)
                                if (isLatestRequest()) {
                                    val myUserId = loadedUserId
                                    val incomingCount = loadedMessages.count {
                                        it.senderId != null && it.senderId != myUserId
                                    }
                                    if (receiptResult.success && receiptResult.data == true) {
                                        NexoDiagnostics.record(
                                            "conversation_receipts_bulk_marked",
                                            "incoming_message_count=" + incomingCount
                                        )
                                    } else {
                                        NexoDiagnostics.record(
                                            "conversation_receipts_bulk_mark_failed",
                                            "incoming_message_count=" + incomingCount +
                                                "; result_available=" + (receiptResult.data != null)
                                        )
                                    }
                                    refreshMessageReceipts(loadedMessages) { isLatestRequest() }
                                }
                            }
                            if (shouldLoadNexoConversationCollections(refreshMode, loadedMessages.size)) {
                                add {
                                    val starredResult =
                                        MessagingRepository.loadStarredMessages(limit = 100)
                                    if (isLatestRequest() && starredResult.success) {
                                        starredMessageIds = starredResult.data.orEmpty()
                                            .filter { it.conversationId == conversationId }
                                            .map { it.messageId }
                                            .toSet()
                                    }
                                }
                                add {
                                    val pinnedResult = MessagingRepository.loadPinnedMessages(
                                        conversationId = conversationId,
                                        limit = 100
                                    )
                                    if (isLatestRequest() && pinnedResult.success) {
                                        pinnedMessages = pinnedResult.data.orEmpty()
                                        pinnedMessageIds = pinnedMessages
                                            .map { it.messageId }
                                            .toSet()
                                    }
                                }
                            }
                        }

                        runNexoConversationMetadataAfterPageReady(
                            isCurrentRequest = { isLatestRequest() },
                            publishPage = {
                                olderMessagesLoadError = null
                                hasOlderMessages = loadedMessages.size == 100
                                pendingPrependCount = 0
                                if (loadedMessages.isEmpty()) {
                                    // These IDs are only consumed by message-row actions.
                                    starredMessageIds = emptySet()
                                    pinnedMessageIds = emptySet()
                                }
                                messages.clear()
                                messages.addAll(loadedMessages)
                            },
                            onPageReady = {
                                if (isLatestRequest()) isLoading = false
                            },
                            metadataLoads = metadataLoads
                        )
                    }
                }
            )

        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            if (isLatestRequest()) {
                errorMessage = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to load this conversation. Please try again."
            }
        } finally {
            if (isLatestRequest()) isLoading = false
        }
    }

    suspend fun loadOlderMessages() {
        if (isLoadingOlderMessages || !hasOlderMessages || messages.isEmpty()) return

        val requestId = olderMessagePageRequestGuard.begin()
        fun isCurrentPageRequest() = olderMessagePageRequestGuard.isLatest(requestId)

        isLoadingOlderMessages = true
        olderMessagesLoadError = null
        try {
            preservedFirstVisibleIndex = listState.firstVisibleItemIndex
            preservedFirstVisibleOffset = listState.firstVisibleItemScrollOffset

            val oldestMessage = messages.first()
            val result = MessagingRepository.loadMessages(
                conversationId = conversationId,
                limit = 100,
                beforeCreatedAt = oldestMessage.createdAt,
                beforeId = oldestMessage.id,
                offset = messages.size
            )
            if (!isCurrentPageRequest()) return
            if (!result.success) {
                olderMessagesLoadError = safeError(
                    result.error,
                    "Older messages could not be loaded. Please try again."
                )
                return
            }

            // The composite cursor is bound to the first message visible when
            // this request began. Discard the page if a newer refresh replaced it.
            if (messages.firstOrNull()?.id != oldestMessage.id) return

            val page = result.data.orEmpty()
            val olderMessages = uniqueNexoOlderMessages(messages.toList(), page)
            if (olderMessages.isEmpty()) {
                hasOlderMessages = false
                return
            }

            val ids = olderMessages.map { it.id }
            val myUserId = currentUserId
            val receiptMessageIds = if (myUserId.isNullOrBlank()) {
                emptyList()
            } else {
                olderMessages.filter { it.senderId == myUserId }.map { it.id }
            }

            // These are independent per-message reads. Run them together and
            // publish the page only after all have returned for the same cursor.
            val (attachmentResult, reactionResult, receiptResult) = coroutineScope {
                val attachments = async {
                    MessagingRepository.loadMessageAttachments(ids)
                }
                val reactions = async {
                    MessagingRepository.loadMessageReactions(ids)
                }
                val receipts = async {
                    MessagingRepository.loadMessageReceipts(receiptMessageIds)
                }
                Triple(attachments.await(), reactions.await(), receipts.await())
            }
            if (!isCurrentPageRequest()) return
            if (messages.firstOrNull()?.id != oldestMessage.id) return

            if (attachmentResult.success) {
                attachmentResult.data.orEmpty()
                    .groupBy { it.messageId }
                    .forEach { (messageId, rows) -> messageAttachments[messageId] = rows }
            }

            if (reactionResult.success) {
                val reactionsByMessage = reactionResult.data.orEmpty().groupBy { it.messageId }
                olderMessages.forEach { message ->
                    val rows = reactionsByMessage[message.id].orEmpty()
                    if (rows.isEmpty()) messageReactions.remove(message.id)
                    else messageReactions[message.id] = rows
                }
            }

            if (receiptResult.success && !myUserId.isNullOrBlank()) {
                receiptResult.data.orEmpty()
                    .filter { it.userId != myUserId }
                    .forEach { messageReceipts[it.messageId] = it }
            }

            // Publish the message rows after their metadata is ready, so the
            // list does not briefly render an incomplete older page.
            pendingPrependCount = olderMessages.size
            messages.addAll(0, olderMessages)
            hasOlderMessages = page.size == 100
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            if (isCurrentPageRequest()) {
                olderMessagesLoadError = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Older messages could not be loaded. Please try again."
            }
        } finally {
            if (isCurrentPageRequest()) isLoadingOlderMessages = false
        }
    }

    suspend fun jumpToReplyTarget(messageId: String) {
        val loadedIndex = nexoReplyTargetListIndex(messages, messageId, hasProfileIntro)
        if (loadedIndex != null) {
            listState.animateScrollToItem(loadedIndex)
            return
        }

        pendingReplyJumpId = messageId
        var pagesLoaded = 0
        while (
            nexoReplyTargetListIndex(messages, messageId, hasProfileIntro) == null &&
            hasOlderMessages &&
            pagesLoaded < NEXO_REPLY_JUMP_MAX_PAGES
        ) {
            val previousSize = messages.size
            loadOlderMessages()
            if (messages.size <= previousSize) break
            pagesLoaded++
        }

        if (nexoReplyTargetListIndex(messages, messageId, hasProfileIntro) == null) {
            pendingReplyJumpId = null
            errorMessage = olderMessagesLoadError
                ?: if (hasOlderMessages) {
                    "The original message is outside the searchable chat history."
                } else {
                    "The original message is no longer available."
                }
        }
    }

    fun uploadAttachmentUri(uri: Uri, fallbackName: String = "attachment") {
        if (isUploadingAttachment || isSending) return
        scope.launch {
            isUploadingAttachment = true
            errorMessage = null
            var tempUploadFile: File? = null
            try {
                val fileData = withContext(Dispatchers.IO) {
                    val copyContext = currentCoroutineContext()
                    copyContext.ensureActive()
                    val mimeType = context.contentResolver.getType(uri)
                        ?: throw IllegalArgumentException("Unsupported file type.")
                    val allowedTypes = setOf(
                        "image/jpeg", "image/png", "image/webp", "image/gif", "video/mp4",
                        "audio/mp4", "audio/aac", "audio/mpeg", "audio/ogg",
                        "audio/webm", "application/pdf"
                    )
                    require(mimeType in allowedTypes) { "This file type is not supported." }
                    val fileName = context.contentResolver.query(
                        uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
                    } ?: fallbackName
                    val temp = File.createTempFile("nexo_attachment_", ".upload", context.cacheDir)
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(temp).use { output ->
                                val buffer = ByteArray(8192)
                                var total = 0L
                                while (true) {
                                    copyContext.ensureActive()
                                    val count = input.read(buffer)
                                    copyContext.ensureActive()
                                    if (count < 0) break
                                    total += count
                                    require(total <= 50L * 1024L * 1024L) { "Attachments must be 50 MB or smaller." }
                                    output.write(buffer, 0, count)
                                }
                                require(total > 0L) { "The selected file is empty." }
                            }
                        } ?: throw IllegalArgumentException("The selected file could not be read.")
                        tempUploadFile = temp
                        Triple(fileName, mimeType, temp)
                    } catch (e: Exception) {
                        temp.delete()
                        throw e
                    }
                }
                currentCoroutineContext().ensureActive()
                val result = MessagingRepository.uploadAndSendAttachment(
                    conversationId = conversationId,
                    originalFileName = fileData.first,
                    mimeType = fileData.second,
                    file = fileData.third
                )
                if (result.success) loadConversation()
                else errorMessage = safeError(result.error, "Attachment could not be sent. Please try again.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = safeError(e.message, "Attachment could not be sent. Please try again.")
            } finally {
                withContext(NonCancellable + Dispatchers.IO) { tempUploadFile?.delete() }
                isUploadingAttachment = false
            }
        }
    }

    var cameraCaptureFile by remember(conversationId) { mutableStateOf<File?>(null) }
    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = cameraCaptureFile
        cameraCaptureFile = null
        if (success && file != null) {
            uploadAttachmentUri(
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
                "camera_${System.currentTimeMillis()}.jpg"
            )
        } else file?.delete()
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = File.createTempFile("nexo_camera_", ".jpg", context.cacheDir)
            cameraCaptureFile = file
            cameraCaptureLauncher.launch(
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            )
        } else {
            errorMessage = "Camera access is needed to take a photo."
        }
    }
    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) uploadAttachmentUri(uri) }

    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) uploadAttachmentUri(uri) }

    val albumMediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val album = selectedAlbum
        if (uri != null && album != null && !isUploadingAlbumItem) {
            scope.launch {
                isUploadingAlbumItem = true
                errorMessage = null
                var tempAlbumFile: File? = null
                try {
                    val data = withContext(Dispatchers.IO) {
                        val copyContext = currentCoroutineContext()
                        copyContext.ensureActive()
                        val mime = context.contentResolver.getType(uri)
                            ?: throw IllegalArgumentException("Unsupported media type.")
                        require(mime in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "video/mp4")) {
                            "Albums support JPEG, PNG, WebP, GIF and MP4 files."
                        }
                        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
                        } ?: "album_media"
                        val temp = File.createTempFile("nexo_album_", ".upload", context.cacheDir)
                        try {
                            context.contentResolver.openInputStream(uri)?.use { input ->
                                FileOutputStream(temp).use { output ->
                                    val buffer = ByteArray(8192)
                                    var total = 0L
                                    while (true) {
                                        copyContext.ensureActive()
                                        val count = input.read(buffer)
                                        copyContext.ensureActive()
                                        if (count < 0) break
                                        total += count
                                        require(total <= 50L * 1024L * 1024L) { "Album media must be 50 MB or smaller." }
                                        output.write(buffer, 0, count)
                                    }
                                    require(total > 0L) { "The selected file is empty." }
                                }
                            } ?: throw IllegalArgumentException("The selected file could not be read.")
                            tempAlbumFile = temp
                            Triple(name, mime, temp)
                        } catch (e: Exception) {
                            temp.delete()
                            throw e
                        }
                    }
                    currentCoroutineContext().ensureActive()
                    val result = MessagingRepository.uploadConversationAlbumItem(
                        conversationId, album.id, data.first, data.second, data.third
                    )
                    if (result.success) {
                        val refreshed = MessagingRepository.loadConversationAlbumItems(album.id)
                        if (refreshed.success) selectedAlbumItems = refreshed.data.orEmpty()
                        val albums = MessagingRepository.loadConversationAlbums(conversationId)
                        if (albums.success) conversationAlbums = albums.data.orEmpty()
                        statusMessage = "Media added to album."
                    } else errorMessage = safeError(result.error, "Media could not be added.")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    errorMessage = safeError(e.message, "Media could not be added.")
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) { tempAlbumFile?.delete() }
                    isUploadingAlbumItem = false
                }
            }
        }
    }

    fun loadConversationAlbums() {
        if (isLoadingAlbums) return
        scope.launch {
            isLoadingAlbums = true
            albumsLoadError = null
            try {
                val result = MessagingRepository.loadConversationAlbums(conversationId)
                if (result.success) {
                    conversationAlbums = result.data.orEmpty()
                } else {
                    albumsLoadError = safeError(result.error, "Albums could not be loaded.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                albumsLoadError = safeError(exception.message, "Albums could not be loaded.")
            } finally {
                isLoadingAlbums = false
            }
        }
    }

    fun loadConversationAlbumItems(album: NexoConversationAlbumRow) {
        if (isLoadingAlbumItems) return
        scope.launch {
            isLoadingAlbumItems = true
            albumItemsLoadError = null
            try {
                val result = MessagingRepository.loadConversationAlbumItems(album.id)
                if (result.success) {
                    selectedAlbumItems = result.data.orEmpty()
                } else {
                    albumItemsLoadError = safeError(result.error, "Album items could not be loaded.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                albumItemsLoadError = safeError(exception.message, "Album items could not be loaded.")
            } finally {
                isLoadingAlbumItems = false
            }
        }
    }

    fun openConversationAlbum(album: NexoConversationAlbumRow) {
        selectedAlbum = album
        showAlbumsDialog = false
        showAlbumItemsDialog = true
        loadConversationAlbumItems(album)
    }

    fun loadForwardDestinations() {
        if (isLoadingForwardDestinations) return
        scope.launch {
            isLoadingForwardDestinations = true
            forwardDestinationsLoadError = null
            try {
                val friendsResult = FriendsRepository.loadMyFriends(limit = 100)
                if (!friendsResult.success) {
                    forwardDestinationsLoadError = safeError(
                        friendsResult.error,
                        "Available conversations could not be loaded. Please try again."
                    )
                    return@launch
                }
                val conversationsResult = MessagingRepository.loadMyConversations(
                    friends = friendsResult.friends,
                    limit = 100
                )
                if (conversationsResult.success) {
                    forwardDestinations = conversationsResult.data.orEmpty()
                        .filter {
                            it.conversationType.equals("direct", ignoreCase = true) &&
                                it.conversationId != conversationId
                        }
                } else {
                    forwardDestinationsLoadError = safeError(
                        conversationsResult.error,
                        "Available conversations could not be loaded. Please try again."
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                forwardDestinationsLoadError = safeError(
                    exception.message,
                    "Available conversations could not be loaded. Please try again."
                )
            } finally {
                isLoadingForwardDestinations = false
            }
        }
    }

    fun startVoiceRecording() {
        if (isRecordingVoice || voiceRecordingFile != null) return
        val outputFile = File(context.cacheDir, "nexo_voice_${System.currentTimeMillis()}.m4a")
        var recorder: MediaRecorder? = null
        try {
            val activeRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder = activeRecorder
            activeRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            activeRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            activeRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            activeRecorder.setAudioSamplingRate(44100)
            activeRecorder.setAudioEncodingBitRate(96000)
            activeRecorder.setOutputFile(outputFile.absolutePath)
            activeRecorder.prepare()
            activeRecorder.start()
            voiceRecorder = activeRecorder
            voiceRecordingFile = outputFile
            voiceRecordingStartedAt = System.currentTimeMillis()
            voiceRecordingElapsedSeconds = 0
            isRecordingVoice = true
            errorMessage = null
        } catch (_: Exception) {
            try { recorder?.release() } catch (_: Exception) {}
            outputFile.delete()
            errorMessage = "Voice recording could not start. Check microphone permission and try again."
        }
    }

    fun stopVoiceRecording() {
        val recorder = voiceRecorder
        val file = voiceRecordingFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
            file?.delete()
            voiceRecordingFile = null
            errorMessage = "The recording was too short. Please try again."
        } finally {
            try { recorder?.release() } catch (_: Exception) {}
            voiceRecorder = null
            isRecordingVoice = false
        }
        if (voiceRecordingFile != null) {
            val elapsed = ((System.currentTimeMillis() - voiceRecordingStartedAt) / 1000L).toInt()
            if (file == null || !file.exists() || file.length() < 512L || elapsed < 1) {
                file?.delete()
                voiceRecordingFile = null
                voiceRecordingElapsedSeconds = 0
                if (errorMessage == null) errorMessage = "The recording was too short. Please try again."
            } else {
                voiceRecordingElapsedSeconds = elapsed
            }
        }
    }

    fun discardVoiceRecording() {
        if (isRecordingVoice) {
            try { voiceRecorder?.stop() } catch (_: Exception) {}
            try { voiceRecorder?.release() } catch (_: Exception) {}
            voiceRecorder = null
            isRecordingVoice = false
        }
        voiceRecordingFile?.delete()
        voiceRecordingFile = null
        voiceRecordingElapsedSeconds = 0
    }

    fun sendVoiceRecording() {
        val file = voiceRecordingFile ?: return
        if (isSendingVoice || isUploadingAttachment) return
        scope.launch {
            isSendingVoice = true
            isUploadingAttachment = true
            errorMessage = null
            try {
                require(file.exists() && file.length() in 1L..(50L * 1024L * 1024L)) {
                    "Voice messages must be 50 MB or smaller."
                }
                val result = MessagingRepository.uploadAndSendAttachment(
                    conversationId = conversationId,
                    originalFileName = "voice-message-${System.currentTimeMillis()}.m4a",
                    mimeType = "audio/mp4",
                    file = file
                )
                if (result.success) {
                    file.delete()
                    voiceRecordingFile = null
                    voiceRecordingElapsedSeconds = 0
                    loadConversation()
                } else {
                    errorMessage = safeError(result.error, "Voice message could not be sent. Please try again.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = safeError(e.message, "Voice message could not be sent. Please try again.")
            } finally {
                isUploadingAttachment = false
                isSendingVoice = false
            }
        }
    }

    var isSharingLocation by remember(conversationId) { mutableStateOf(false) }
    var showLocationTtlDialog by remember(conversationId) { mutableStateOf(false) }
    var selectedLocationTtlSeconds by remember(conversationId) { mutableStateOf(3600) }
    lateinit var shareCurrentLocation: () -> Unit

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            shareCurrentLocation()
        } else {
            errorMessage = "Location permission is needed to share your current location."
        }
    }

    shareCurrentLocation = {
        if (!isSharingLocation && !isBroadcastChannel) {
            val hasLocationPermission =
                context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (!hasLocationPermission) {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else {
                showLocationTtlDialog = true
            }
        }
    }

    fun shareLocationWithTtl(ttlSeconds: Int) {
        if (isSharingLocation || isBroadcastChannel) return
        showLocationTtlDialog = false
        scope.launch {
            isSharingLocation = true
            errorMessage = null
            try {
                val location = try {
                    nexoGetCurrentLocation(context)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: SecurityException) {
                    null
                }
                if (location == null) {
                    errorMessage = "Couldn't get a location fix. Turn on Location and try again, preferably outdoors."
                    return@launch
                }

                val result = MessagingRepository.sendLocation(
                    conversationId = conversationId,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = location.accuracy.takeIf { it > 0f }?.toDouble(),
                    ttlSeconds = ttlSeconds
                )
                if (result.success) {
                    val label = when (ttlSeconds) {
                        300 -> "5 minutes"
                        900 -> "15 minutes"
                        3600 -> "1 hour"
                        28800 -> "8 hours"
                        else -> "24 hours"
                    }
                    statusMessage = "Location shared for $label."
                    loadConversation()
                } else {
                    errorMessage = safeError(result.error, "Location couldn't be shared. Check your connection and try again.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                errorMessage = safeError(e.message, "Location couldn't be shared. Please try again.")
            } finally {
                isSharingLocation = false
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            errorMessage = "Microphone permission is needed to record a voice message."
        }
    }

    LaunchedEffect(isRecordingVoice, voiceRecordingStartedAt) {
        while (isRecordingVoice) {
            voiceRecordingElapsedSeconds =
                ((System.currentTimeMillis() - voiceRecordingStartedAt) / 1000L).toInt()
            if (voiceRecordingElapsedSeconds >= 300) {
                stopVoiceRecording()
                break
            }
            delay(1000)
        }
    }

    DisposableEffect(conversationId) {
        onDispose {
            try { voiceRecorder?.stop() } catch (_: Exception) {}
            try { voiceRecorder?.release() } catch (_: Exception) {}
            voiceRecordingFile?.delete()
        }
    }

    LaunchedEffect(conversationId) {
        loadConversation(NexoConversationRefreshMode.FULL)
        val themeResult = MessagingRepository.loadConversationChatTheme(conversationId)
        if (themeResult.success) chatTheme = themeResult.data ?: "default"
    }

    LaunchedEffect(conversationId) {
        var reconnectAttempt = 0
        val retryDelaysMs = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L)
        val everSubscribed = AtomicBoolean(false)

        while (true) {
            // Realtime can emit several row changes for one user action.
            // Conflated queues keep one pending refresh while the worker is busy.
            val messageRefreshRequests = Channel<Unit>(Channel.CONFLATED)
            val receiptRefreshRequests = Channel<Unit>(Channel.CONFLATED)
            val messageRefreshWorker = launch {
                collectNexoConflatedRefreshRequests(
                    requests = messageRefreshRequests,
                    quietPeriodMs = NEXO_REALTIME_REFRESH_QUIET_PERIOD_MS
                ) {
                    loadConversation()
                }
            }
            val receiptRefreshWorker = launch {
                collectNexoConflatedRefreshRequests(
                    requests = receiptRefreshRequests,
                    quietPeriodMs = NEXO_REALTIME_REFRESH_QUIET_PERIOD_MS
                ) {
                    refreshMessageReceipts(messages.toList())
                }
            }

            suspend fun reconcileConversationAfterReconnect() {
                NexoDiagnostics.record(
                    "conversation_realtime_rejoined",
                    "messages=true; receipts=true; refresh=queued"
                )
                messageRefreshRequests.trySend(Unit)
            }

            val realtimeActionId = NexoDiagnostics.beginAction(
                "Chat",
                "Subscribe conversation realtime",
                "attempt=${reconnectAttempt + 1}"
            )
            NexoDiagnostics.expect(
                realtimeActionId,
                "conversation_realtime_subscribed",
                15_000L
            )

            val realtimeClient = NexoSupabase.client
            val updatesChannel = realtimeClient.channel(
                "nexo:chat-updates:$conversationId"
            )
            val pollBroadcastChannel = realtimeClient.channel(
                "conversation-poll:$conversationId"
            ) {
                isPrivate = true
                broadcast {
                    receiveOwnBroadcasts = false
                }
            }
            val wasPreviouslySubscribed = everSubscribed.get()
            val disconnectedSignal = CompletableDeferred<Unit>()
            val messageChanges = updatesChannel.postgresChangeFlow<PostgresAction>(
                schema = "public"
            ) {
                table = "messages"
                filter("conversation_id", FilterOperator.EQ, conversationId)
            }
            val receiptChanges = updatesChannel.postgresChangeFlow<PostgresAction>(
                schema = "public"
            ) {
                table = "message_receipts"
            }
            val reactionChanges = updatesChannel.postgresChangeFlow<PostgresAction>(
                schema = "public"
            ) {
                table = "message_reactions"
            }
            // Subscribe to new/edited/deleted messages for this conversation.
            // Receipt changes refresh only receipt state, never the message list.
            // Reaction changes refresh only reaction metadata.
            val messageCollector = launch {
                messageChanges.collect {
                    NexoDiagnostics.record(
                        "message_realtime_change_received",
                        "table=messages; refresh=queued"
                    )
                    messageRefreshRequests.trySend(Unit)
                }
            }
            val receiptCollector = launch {
                receiptChanges.collect {
                    NexoDiagnostics.record(
                        "message_receipt_realtime_change_received",
                        "table=message_receipts; refresh=queued"
                    )
                    receiptRefreshRequests.trySend(Unit)
                }
            }
            val reactionCollector = launch {
                reactionChanges.collect {
                    val ids = messages.map { it.id }
                    if (ids.isNotEmpty()) {
                        val result = MessagingRepository.loadMessageReactions(ids)
                        if (result.success) {
                            val grouped = result.data.orEmpty().groupBy { it.messageId }
                            ids.forEach { messageId ->
                                val rows = grouped[messageId].orEmpty()
                                if (rows.isEmpty()) messageReactions.remove(messageId)
                                else messageReactions[messageId] = rows
                            }
                        }
                    }
                }
            }
            // Poll and location rows are message-scoped state. Re-fetching the
            // conversation keeps their UI consistent without exposing private
            // poll/location rows through a second client-side subscription path.
            // Poll votes and closure use a private conversation broadcast.
            // Raw vote rows are deliberately not exposed through Postgres Changes.
            val pollBroadcastChanges = pollBroadcastChannel.broadcastFlow<JsonObject>("messenger_poll_changed")
            val pollBroadcastCollector = launch {
                pollBroadcastChanges.collect {
                    pollRefreshNonce += 1
                    messageRefreshRequests.trySend(Unit)
                }
            }
            val locationBroadcastChanges =
                pollBroadcastChannel.broadcastFlow<JsonObject>("messenger_location_changed")
            val locationBroadcastCollector = launch {
                locationBroadcastChanges.collect {
                    messageRefreshRequests.trySend(Unit)
                }
            }
            var reconnectState = NexoRealtimeReconnectState()
            val pollBroadcastEverSubscribed = AtomicBoolean(false)
            val pollBroadcastStatusCollector = launch {
                pollBroadcastChannel.status.collect { status ->
                    val ready = status == RealtimeChannel.Status.SUBSCRIBED
                    if (ready) {
                        pollBroadcastEverSubscribed.set(true)
                    } else if (
                        shouldRestartNexoRealtimeChannel(
                            hasEverSubscribed = pollBroadcastEverSubscribed.get(),
                            isCurrentlySubscribed = ready
                        )
                    ) {
                        disconnectedSignal.complete(Unit)
                    }
                }
            }
            val channelStatusCollector = launch {
                updatesChannel.status.collect { channelStatus ->
                    val channelReady =
                        channelStatus == RealtimeChannel.Status.SUBSCRIBED
                    if (channelReady) everSubscribed.set(true)

                    val transition = reconnectState.onChannelSubscriptionChanged(
                        isSubscribed = channelReady
                    )
                    reconnectState = transition.state
                    if (
                        shouldRestartNexoRealtimeChannel(
                            hasEverSubscribed = everSubscribed.get(),
                            isCurrentlySubscribed = channelReady
                        )
                    ) {
                        // The existing bounded retry loop must also recover
                        // channels that disconnect after an initial successful JOIN.
                        disconnectedSignal.complete(Unit)
                    }
                    if (transition.shouldReconcile) {
                        reconcileConversationAfterReconnect()
                    }
                }
            }

            var shouldRetry = false
            try {
                pollBroadcastChannel.subscribe(blockUntilSubscribed = true)
                updatesChannel.subscribe(blockUntilSubscribed = true)
                everSubscribed.set(true)
                if (wasPreviouslySubscribed) {
                    // Recreated channels have a fresh status state machine.
                    // Reconcile server-backed data so changes during the gap
                    // are not lost even when the old channel never rejoined.
                    reconcileConversationAfterReconnect()
                }
                reconnectAttempt = 0
                NexoDiagnostics.received(
                    realtimeActionId,
                    "conversation_realtime_subscribed",
                    "messages=true; receipts=true"
                )
                NexoDiagnostics.actionResult(realtimeActionId, "subscribed")
                errorMessage = null
                disconnectedSignal.await()
                shouldRetry = true
                NexoDiagnostics.record(
                    "conversation_realtime_connection_lost",
                    "subscription_lost=true; reconnect_scheduled=true"
                )
            } catch (e: CancellationException) {
                NexoDiagnostics.cancelExpected(
                    realtimeActionId,
                    "conversation_realtime_subscribed",
                    "reason=conversation_scope_cancelled"
                )
                throw e
            } catch (e: Exception) {
                NexoDiagnostics.cancelExpected(
                    realtimeActionId,
                    "conversation_realtime_subscribed",
                    "reason=subscription_attempt_failed"
                )
                NexoDiagnostics.actionResult(
                    realtimeActionId,
                    "subscription_failed",
                    "attempt=${reconnectAttempt + 1}"
                )
                NexoDiagnostics.record(
                    "conversation_realtime_subscription_failed",
                    "Message and receipt live updates could not be subscribed.",
                    e
                )
                errorMessage = safeError(
                    e.message,
                    "Live message updates are reconnecting. Messages can still be refreshed manually."
                )
                shouldRetry = true
            } finally {
                channelStatusCollector.cancel()
                pollBroadcastStatusCollector.cancel()
                messageCollector.cancel()
                receiptCollector.cancel()
                reactionCollector.cancel()
                pollBroadcastCollector.cancel()
                locationBroadcastCollector.cancel()
                messageRefreshRequests.close()
                receiptRefreshRequests.close()
                messageRefreshWorker.cancel()
                receiptRefreshWorker.cancel()
                try {
                    realtimeClient.realtime.removeChannel(updatesChannel)
                    realtimeClient.realtime.removeChannel(pollBroadcastChannel)
                } catch (_: Exception) {
                    // Best-effort cleanup before the next attempt or when leaving.
                }
            }

            if (!shouldRetry) return@LaunchedEffect

            reconnectAttempt += 1
            val retryIndex = (reconnectAttempt - 1).coerceIn(0, retryDelaysMs.lastIndex)
            val retryDelayMs = retryDelaysMs[retryIndex]
            NexoDiagnostics.record(
                "conversation_realtime_reconnect_scheduled",
                "attempt=$reconnectAttempt; delay_ms=$retryDelayMs"
            )
            delay(retryDelayMs)
        }
    }

        LaunchedEffect(conversationId, isBroadcastChannel, typingIndicatorEnabled) {
        if (isBroadcastChannel || !typingIndicatorEnabled) {
            typingUsers.clear()
            return@LaunchedEffect
        }

        // Resolve the authenticated user directly instead of restarting this effect
        // when loadConversation() later updates its Compose state copy.
        val myUserId = MessagingRepository.currentUserId()
            ?: currentUserId
            ?: return@LaunchedEffect

        var reconnectAttempt = 0
        while (true) {
            val typingTraceId = NexoDiagnostics.beginAction(
                "Chat",
                "Subscribe typing realtime channel",
                "attempt=${reconnectAttempt + 1}"
            )
            NexoDiagnostics.expect(typingTraceId, "typing_channel_subscribed", 15000L)

            val realtimeClient = NexoSupabase.client
            val channel = realtimeClient.channel("conversation:$conversationId") {
                isPrivate = true
                broadcast {
                    receiveOwnBroadcasts = false
                }
            }
            val collector = launch {
                channel.broadcastFlow<NexoTypingPayload>("typing").collect { payload ->
                    if (payload.userId != myUserId) {
                        NexoDiagnostics.record("typing_event_received", "is_typing=${payload.isTyping}")
                        if (payload.isTyping) {
                            typingUsers[payload.userId] = System.currentTimeMillis()
                        } else {
                            typingUsers.remove(payload.userId)
                        }
                    }
                }
            }
            typingChannel = channel
            val hasBeenSubscribed = AtomicBoolean(false)
            val disconnectedSignal = CompletableDeferred<Unit>()
            val channelStatusCollector = launch {
                channel.status.collect { channelStatus ->
                    val channelReady = channelStatus == RealtimeChannel.Status.SUBSCRIBED
                    if (channelReady) {
                        hasBeenSubscribed.set(true)
                    } else if (
                        shouldReconnectNexoTypingChannel(
                            hasEverSubscribed = hasBeenSubscribed.get(),
                            isCurrentlySubscribed = channelReady
                        )
                    ) {
                        // Initial JOINING/CONNECTING states are expected. Only
                        // a loss after a successful subscription triggers retry.
                        disconnectedSignal.complete(Unit)
                    }

                    if (typingBroadcastState.channelReady != channelReady) {
                        typingBroadcastState = typingBroadcastState.onChannelReady(channelReady)
                        if (!channelReady) {
                            isTypingBroadcastActive = false
                            typingStopJob?.cancel()
                            typingStopJob = null
                            typingHeartbeatJob?.cancel()
                            typingHeartbeatJob = null
                        }
                    }
                }
            }

            var subscribed = false
            var shouldRetry = false
            try {
                channel.subscribe(blockUntilSubscribed = true)
                subscribed = true
                hasBeenSubscribed.set(true)
                reconnectAttempt = 0
                NexoDiagnostics.received(
                    typingTraceId,
                    "typing_channel_subscribed",
                    "subscription=active"
                )
                NexoDiagnostics.actionResult(typingTraceId, "subscribed")
                typingChannel = channel
                typingBroadcastState = typingBroadcastState.onChannelReady(true)

                // Do not wait forever after an initially successful JOIN:
                // a CLOSED/TIMED_OUT/CHANNEL_ERROR transition now tears down
                // this channel and enters the bounded reconnect loop.
                disconnectedSignal.await()
                shouldRetry = true
                NexoDiagnostics.record(
                    "typing_channel_connection_lost",
                    "subscription_lost=true; reconnect_scheduled=true"
                )
            } catch (e: CancellationException) {
                NexoDiagnostics.cancelExpected(
                    typingTraceId,
                    "typing_channel_subscribed",
                    "reason=subscription_scope_cancelled"
                )
                throw e
            } catch (error: Exception) {
                NexoDiagnostics.cancelExpected(
                    typingTraceId,
                    "typing_channel_subscribed",
                    "reason=subscription_attempt_failed"
                )
                NexoDiagnostics.actionResult(
                    typingTraceId,
                    "subscription_failed",
                    "attempt=${reconnectAttempt + 1}"
                )
                NexoDiagnostics.record(
                    "typing_channel_subscription_failed",
                    "Typing realtime subscription failed; a bounded retry will be attempted.",
                    error
                )
                typingUsers.clear()
                shouldRetry = true
            } finally {
                channelStatusCollector.cancel()
                typingStopJob?.cancel()
                typingHeartbeatJob?.cancel()
                typingHeartbeatJob = null
                if (subscribed && isTypingBroadcastActive) {
                    try {
                        channel.broadcast("typing", typingPayloadJson(myUserId, false))
                        NexoDiagnostics.record(
                            "typing_broadcast_sent",
                            "is_typing=false; reason=subscription_cleanup"
                        )
                    } catch (_: Exception) {
                        // The connection may already be closed.
                    }
                }
                collector.cancel()
                typingChannel = null
                typingBroadcastState = typingBroadcastState.onChannelReady(false)
                isTypingBroadcastActive = false
                typingUsers.clear()
                try {
                    realtimeClient.realtime.removeChannel(channel)
                } catch (_: Exception) {
                    // Best-effort cleanup before a new channel attempt or on exit.
                }
            }

            if (!shouldRetry) return@LaunchedEffect

            reconnectAttempt += 1
            val retryExponent = (reconnectAttempt - 1).coerceIn(0, 4)
            val retryDelayMs = (1000L shl retryExponent).coerceAtMost(15000L)
            NexoDiagnostics.record(
                "typing_reconnect_scheduled",
                "attempt=$reconnectAttempt; delay_ms=$retryDelayMs"
            )
            delay(retryDelayMs)
        }
    }

    // Broadcasts are intentionally ephemeral. Remove a sender's indicator
    // if their device disconnects before it can publish the final false event.
    LaunchedEffect(conversationId) {
        while (true) {
            delay(2500)
            val staleBefore = System.currentTimeMillis() - 6000
            typingUsers.entries
                .filter { it.value < staleBefore }
                .map { it.key }
                .forEach { typingUsers.remove(it) }
        }
    }

    fun publishTyping(isTyping: Boolean) {
        if (isBroadcastChannel || !typingIndicatorEnabled) return
        typingBroadcastState = typingBroadcastState.onDraftChanged(isTyping)
        val myUserId = currentUserId ?: MessagingRepository.currentUserId() ?: return
        val channel = typingChannel ?: return
        if (!typingBroadcastState.channelReady) return
        typingStopJob?.cancel()

        if (isTyping) {
            if (!isTypingBroadcastActive) {
                isTypingBroadcastActive = true
                scope.launch {
                    try {
                        channel.broadcast("typing", typingPayloadJson(myUserId, true))
                        NexoDiagnostics.record("typing_broadcast_sent", "is_typing=true; reason=start")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        NexoDiagnostics.record("typing_broadcast_failed", "is_typing=true; reason=start", error)
                        // Typing is best-effort and must not interrupt messaging.
                    }
                }
                // A single "typing=true" event expires on receivers after six
                // seconds. Send low-frequency heartbeats while this member is
                // continuously typing so long messages keep the indicator alive.
                typingHeartbeatJob = scope.launch {
                    while (isTypingBroadcastActive) {
                        delay(2_500)
                        if (!isTypingBroadcastActive) break
                        try {
                            channel.broadcast("typing", typingPayloadJson(myUserId, true))
                            NexoDiagnostics.record(
                                "typing_broadcast_sent",
                                "is_typing=true; reason=heartbeat"
                            )
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            NexoDiagnostics.record(
                                "typing_broadcast_failed",
                                "is_typing=true; reason=heartbeat",
                                error
                            )
                            // Retry on the next heartbeat; chat sending is independent.
                        }
                    }
                }
            }
            typingStopJob = scope.launch {
                delay(1800)
                isTypingBroadcastActive = false
                typingHeartbeatJob?.cancel()
                typingHeartbeatJob = null
                try {
                    channel.broadcast("typing", typingPayloadJson(myUserId, false))
                    NexoDiagnostics.record("typing_broadcast_sent", "is_typing=false")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    NexoDiagnostics.record("typing_broadcast_failed", "is_typing=false", error)
                    // Typing is best-effort and must not interrupt messaging.
                }
            }
        } else if (isTypingBroadcastActive) {
            isTypingBroadcastActive = false
            typingHeartbeatJob?.cancel()
            typingHeartbeatJob = null
            scope.launch {
                try {
                    channel.broadcast("typing", typingPayloadJson(myUserId, false))
                    NexoDiagnostics.record("typing_broadcast_sent", "is_typing=false")
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    NexoDiagnostics.record("typing_broadcast_failed", "is_typing=false", error)
                    // Typing is best-effort and must not interrupt messaging.
                }
            }
        }
    }

    fun sendPendingStickerMessage() {
            val stickerBody = pendingStickerBody ?: return
            if (isSending || isUploadingAttachment) return

            val key = resolveNexoDraftMessageSendKey(
                currentClientMessageId = pendingStickerClientMessageId,
                previousBody = pendingStickerClientMessageBody,
                nextBody = stickerBody,
                newClientMessageId = UUID.randomUUID().toString()
            )
            pendingStickerClientMessageId = key.clientMessageId
            pendingStickerClientMessageBody = key.body
            val clientMessageIdForSend = key.clientMessageId

            scope.launch {
                isSending = true
                stickerSendErrorMessage = null
                errorMessage = null
                try {
                    val wireStickerResult = prepareWireTextForDirectChat(
                        plaintext = stickerBody,
                        clientMessageId = clientMessageIdForSend
                    )
                    val wireSticker = wireStickerResult.getOrElse { err ->
                        stickerSendErrorMessage = err.message ?: "Sticker could not be encrypted for Secret Chat."
                        return@launch
                    }
                    val result = MessagingRepository.sendTextMessage(
                        conversationId = conversationId,
                        message = wireSticker,
                        clientMessageId = clientMessageIdForSend
                    )
                    if (result.success) {
                        publishTyping(false)
                        e2eeWireCache = e2eeWireCache - clientMessageIdForSend
                        pendingStickerBody = null
                        pendingStickerClientMessageBody = null
                        pendingStickerClientMessageId = UUID.randomUUID().toString()
                        stickerSendErrorMessage = null
                        loadConversation()
                    } else {
                        stickerSendErrorMessage = safeError(
                            result.error,
                            "Sticker could not be sent. Please try again."
                        )
                    }
                } catch (cancelled: CancellationException) {
                    stickerSendErrorMessage = "Sticker send was interrupted. Retry to confirm delivery."
                    throw cancelled
                } catch (_: Exception) {
                    stickerSendErrorMessage = "Sticker could not be sent. Please try again."
                } finally {
                    isSending = false
                }
            }
        }


    LaunchedEffect(
        conversationId,
        isBroadcastChannel,
        currentUserId,
        typingBroadcastState.shouldBroadcast
    ) {
        if (!isBroadcastChannel && typingBroadcastState.shouldBroadcast && typingChannel != null) {
            publishTyping(true)
        }
    }

    suspend fun loadConversationMedia() {
        if (isLoadingMediaGallery) return
        isLoadingMediaGallery = true
        mediaGalleryLoadError = null
        try {
            val allMessageIds = mutableListOf<String>()
            var page = MessagingRepository.loadMessages(conversationId, limit = 100, offset = 0)
            if (!page.success) {
                mediaGalleryLoadError = safeError(
                    page.error,
                    "Shared media could not be loaded. Please try again."
                )
                return
            }
            var batch = page.data.orEmpty()
            allMessageIds.addAll(batch.map { it.id })
            while (batch.size == 100) {
                val oldest = batch.first()
                if (oldest.createdAt.isNullOrBlank()) break
                page = MessagingRepository.loadMessages(
                    conversationId = conversationId,
                    limit = 100,
                    beforeCreatedAt = oldest.createdAt,
                    beforeId = oldest.id
                )
                if (!page.success) {
                    mediaGalleryLoadError = safeError(
                        page.error,
                        "Some older shared media could not be loaded."
                    )
                    break
                }
                batch = page.data.orEmpty()
                if (batch.isEmpty()) break
                allMessageIds.addAll(batch.map { it.id })
            }

            val loaded = mutableListOf<NexoMessageAttachmentRow>()
            allMessageIds.distinct().chunked(100).forEach { ids ->
                val result = MessagingRepository.loadMessageAttachments(ids)
                if (result.success) {
                    loaded.addAll(result.data.orEmpty())
                } else if (mediaGalleryLoadError == null) {
                    mediaGalleryLoadError = safeError(
                        result.error,
                        "Some shared media could not be loaded."
                    )
                }
            }
            val messageOrder = allMessageIds.withIndex().associate { it.value to it.index }
            galleryAttachments = loaded.distinctBy { it.id }
                .sortedBy { messageOrder[it.messageId] ?: Int.MAX_VALUE }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            mediaGalleryLoadError = safeError(
                exception.message,
                "Shared media could not be loaded. Please try again."
            )
        } finally {
            isLoadingMediaGallery = false
        }
    }

    fun updateConversationMute(durationSeconds: Long?) {
        scope.launch {
            isUpdatingMute = true
            errorMessage = null
            statusMessage = null
            try {
                val mutedUntil = when {
                    durationSeconds == null -> null
                    durationSeconds < 0L -> Instant.parse("9999-12-31T23:59:59Z").toString()
                    else -> Instant.now().plusSeconds(durationSeconds).toString()
                }
                val result = MessagingRepository.setConversationMuted(
                    conversationId = conversationId,
                    mutedUntil = mutedUntil
                )
                if (result.success && result.data == true) {
                    isConversationMuted = durationSeconds != null
                    statusMessage = when {
                        !isConversationMuted -> "Conversation notifications unmuted."
                        durationSeconds != null && durationSeconds < 0L -> "Notifications muted until you turn them back on."
                        else -> "Conversation notifications muted."
                    }
                } else {
                    errorMessage = safeError(
                        result.error,
                        "Notification settings could not be updated. Please try again."
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                errorMessage = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Notification settings could not be updated. Please try again."
            } finally {
                isUpdatingMute = false
                showConversationMenu = false
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            val replyTargetIndex = pendingReplyJumpId?.let { targetId ->
                nexoReplyTargetListIndex(messages, targetId, hasProfileIntro)
            }
            if (replyTargetIndex != null) {
                listState.animateScrollToItem(replyTargetIndex)
                pendingReplyJumpId = null
                pendingPrependCount = 0
            } else if (pendingPrependCount > 0) {
                val targetIndex = (preservedFirstVisibleIndex + pendingPrependCount)
                    .coerceIn(0, messages.lastIndex)
                listState.scrollToItem(targetIndex, preservedFirstVisibleOffset)
                pendingPrependCount = 0
            } else {
                listState.animateScrollToItem(messages.lastIndex + if (hasProfileIntro) 1 else 0)
            }
        }
    }

    val messengerTheme = resolveNexoMessengerTheme(chatTheme)
    val isDarkTheme = isSystemInDarkTheme()
    val ownBubbleBrush = messengerTheme.outgoingBrush()
    val ownBubbleColor = messengerTheme.accentColor
    val otherBubbleColor = if (isDarkTheme) messengerTheme.incomingDark else messengerTheme.incomingLight
    val chatCanvasColor = when {
        chatTheme == "default" -> MaterialTheme.colorScheme.background
        isDarkTheme -> messengerTheme.canvasDark
        else -> messengerTheme.canvasLight
    }
    val headerDisplayName = memberNickname.takeIf { it.isNotBlank() } ?: otherUserName
    val headerSubtitle = when {
        isBroadcastChannel -> if (canPublishChannel) "Broadcast channel · Publisher" else "Broadcast channel · Following"
        isGroupConversation -> "Group conversation"
        e2eeSession?.canEncryptOutgoing == true -> "End-to-end encrypted"
        e2eeSession?.state?.enabled == true -> "Secret Chat · waiting for peer key"
        otherUserOnline == true -> "Active now"
        otherUserLastActive != null -> "Active ${formatLastSeen(otherUserLastActive)}"
        otherUserOnline == false -> "Offline"
        else -> "Messenger"
    }
    val headerSubtitleColor = when {
        e2eeSession?.state?.enabled == true -> messengerTheme.accentColor
        otherUserOnline == true -> Color(0xFF31A24C)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(chatCanvasColor)
            .imePadding()
    ) {

        Box(modifier = Modifier.fillMaxWidth()) {
            NexoMessengerChatHeader(
                displayName = headerDisplayName,
                subtitle = headerSubtitle,
                subtitleColor = headerSubtitleColor,
                avatarUrl = if (isGroupConversation) null else otherMemberProfile?.profilePhotoUrl,
                isOnline = otherUserOnline == true,
                isGroupConversation = isGroupConversation,
                isBroadcastChannel = isBroadcastChannel,
                isE2eeActive = e2eeSession?.state?.enabled == true,
                accentColor = messengerTheme.accentColor,
                isBusy = isLoading || isUpdatingMute,
                isStartingCall = isStartingCall,
                onBack = onBack,
                onHeaderClick = { showChatInfoDialog = true },
                onAudioCall = { startCall("audio") },
                onVideoCall = { startCall("video") },
                onOpenChatInfo = { showChatInfoDialog = true },
                onToggleSearch = { isSearchVisible = !isSearchVisible }
            )

            Box(modifier = Modifier.align(Alignment.BottomEnd)) {
                DropdownMenu(
                    expanded = showConversationMenu,
                    onDismissRequest = { showConversationMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Pinned messages") },
                        onClick = {
                            showConversationMenu = false
                            showPinnedMessagesDialog = true
                            isLoadingPinnedMessages = true
                            pinnedMessagesLoadError = null
                            scope.launch {
                                val result = MessagingRepository.loadPinnedMessages(conversationId)
                                if (result.success) pinnedMessages = result.data.orEmpty()
                                else pinnedMessagesLoadError = safeError(result.error, "Pinned messages could not be loaded.")
                                isLoadingPinnedMessages = false
                            }
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("View media, files & links") },
                        onClick = {
                            showConversationMenu = false
                            showMediaGallery = true
                            mediaGalleryFilter = "All"
                            scope.launch { loadConversationMedia() }
                        }
                    )

                    if (!isBroadcastChannel) {
                        DropdownMenuItem(
                            text = { Text("Shared albums") },
                            onClick = {
                                showConversationMenu = false
                                showAlbumsDialog = true
                                loadConversationAlbums()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Notifications & sounds") },
                        onClick = {
                            showConversationMenu = false
                            showNotificationSettingsDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Read receipts") },
                        onClick = {
                            showConversationMenu = false
                            showReadReceiptDialog = true
                            isLoadingReadReceipts = true
                            readReceiptSettingsError = null
                            scope.launch {
                                val result = MessagingRepository.loadReadReceiptPreference()
                                if (result.success) {
                                    showReadReceipts = result.data ?: true
                                    selectedReadReceipts = showReadReceipts
                                } else {
                                    readReceiptSettingsError = safeError(
                                        result.error,
                                        "Read receipt settings could not be loaded."
                                    )
                                }
                                isLoadingReadReceipts = false
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Message permissions") },
                        onClick = {
                            showConversationMenu = false
                            showMessagingPermissionsDialog = true
                            isLoadingMessagingPrivacy = true
                            messagingPrivacyError = null
                            scope.launch {
                                val result = MessagingRepository.loadMessagingPrivacy()
                                if (result.success) {
                                    messagingPrivacy = result.data ?: "friends_only"
                                    selectedMessagingPrivacy = messagingPrivacy
                                } else {
                                    messagingPrivacyError = safeError(
                                        result.error,
                                        "Message permissions could not be loaded."
                                    )
                                }
                                isLoadingMessagingPrivacy = false
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("End-to-end encryption") },
                        onClick = {
                            showConversationMenu = false
                            showEncryptionInfoDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Nicknames & privacy") },
                        onClick = {
                            showConversationMenu = false
                            showMemberPreferencesDialog = true
                            isLoadingMemberPreferences = true
                            memberPreferencesError = null
                            scope.launch {
                                val result = MessagingRepository.loadConversationMemberPreferences(conversationId)
                                if (result.success) {
                                    val preferences = result.data
                                    memberNickname = preferences?.nickname.orEmpty()
                                    typingIndicatorEnabled = preferences?.typingIndicatorEnabled ?: true
                                    autoSavePhotosEnabled = preferences?.autoSavePhotos ?: false
                                } else {
                                    memberPreferencesError = safeError(
                                        result.error,
                                        "Conversation preferences could not be loaded."
                                    )
                                }
                                isLoadingMemberPreferences = false
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Customize") },
                        onClick = {
                            selectedChatTheme = chatTheme
                            showChatThemeDialog = true
                            showConversationMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Open chat head") },
                        onClick = {
                            showConversationMenu = false
                            statusMessage = "Floating chat heads are not enabled in this Android build. This conversation remains available in NEXO Messenger."
                        }
                    )
                    if (!isGroupConversation && !isBroadcastChannel && !otherUserId.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("Share contact") },
                            onClick = {
                                showConversationMenu = false
                                val contactText = buildString {
                                    append("NEXO contact: ")
                                    append(otherUserName)
                                    otherMemberProfile?.username?.takeIf { it.isNotBlank() }?.let {
                                        append("\n@")
                                        append(it)
                                    }
                                }
                                try {
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, contactText)
                                            },
                                            "Share NEXO contact"
                                        )
                                    )
                                } catch (_: Exception) {
                                    errorMessage = "No app is available to share this contact."
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Create group chat with $otherUserName") },
                            onClick = {
                                showConversationMenu = false
                                createGroupTitle = "Group with $otherUserName"
                                createGroupError = null
                                showCreateGroupDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Report person") },
                            onClick = {
                                showConversationMenu = false
                                reportReason = "other"
                                reportDetails = ""
                                showConversationReportDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Block person") },
                            onClick = {
                                showConversationMenu = false
                                scope.launch {
                                    val blocked = ProfileRepository.blockUser(otherUserId)
                                    if (blocked) {
                                        statusMessage = "Person blocked."
                                        onBack()
                                    } else errorMessage = "This person could not be blocked. Please try again."
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Restrict person") },
                            onClick = {
                                showConversationMenu = false
                                scope.launch {
                                    val restricted = ProfileRepository.restrictUser(otherUserId)
                                    if (restricted) statusMessage = "Person restricted."
                                    else errorMessage = "This person could not be restricted. Please try again."
                                }
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete conversation") },
                        onClick = {
                            showConversationMenu = false
                            showDeleteConversationDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Mark as unread") },
                        onClick = {
                            showConversationMenu = false
                            scope.launch {
                                val result = MessagingRepository.markConversationUnread(conversationId)
                                if (result.success && result.data == true) {
                                    statusMessage = "Conversation marked as unread."
                                    onBack()
                                } else {
                                    errorMessage = safeError(
                                        result.error,
                                        "Conversation could not be marked as unread."
                                    )
                                }
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Archive conversation") },
                        onClick = {
                            showConversationMenu = false
                            scope.launch {
                                val result = MessagingRepository.setConversationArchived(
                                    conversationId = conversationId,
                                    archived = true
                                )
                                if (result.success && result.data == true) {
                                    statusMessage = "Conversation archived."
                                    onBack()
                                } else {
                                    errorMessage = safeError(
                                        result.error,
                                        "Conversation could not be archived."
                                    )
                                }
                            }
                        }
                    )
                    if (!isBroadcastChannel && (!isGroupConversation || canPinGroupMessages)) {
                        DropdownMenuItem(
                            text = { Text("Disappearing messages") },
                            onClick = {
                                selectedDisappearingTimerSeconds = disappearingTimerSeconds
                                showDisappearingTimerDialog = true
                                showConversationMenu = false
                            },
                            enabled = !isUpdatingDisappearingTimer
                        )
                    }
                    if (isConversationMuted) {
                        DropdownMenuItem(
                            text = { Text("Unmute notifications") },
                            onClick = { updateConversationMute(null) },
                            enabled = !isUpdatingMute
                        )
                    } else {
                        DropdownMenuItem(
                            text = { Text("Mute for 15 minutes") },
                            onClick = { updateConversationMute(15L * 60L) },
                            enabled = !isUpdatingMute
                        )
                        DropdownMenuItem(
                            text = { Text("Mute for 1 hour") },
                            onClick = { updateConversationMute(60L * 60L) },
                            enabled = !isUpdatingMute
                        )
                        DropdownMenuItem(
                            text = { Text("Mute for 8 hours") },
                            onClick = { updateConversationMute(8L * 60L * 60L) },
                            enabled = !isUpdatingMute
                        )
                        DropdownMenuItem(
                            text = { Text("Mute for 24 hours") },
                            onClick = { updateConversationMute(24L * 60L * 60L) },
                            enabled = !isUpdatingMute
                        )
                        DropdownMenuItem(
                            text = { Text("Mute until unmuted") },
                            onClick = { updateConversationMute(-1L) },
                            enabled = !isUpdatingMute
                        )
                    }
                }
            }
        }

        if (!isBroadcastChannel && disappearingTimerSeconds > 0) {
            NexoMessengerVanishBanner(
                disappearingTimerSeconds = disappearingTimerSeconds,
                onTurnOff = {
                    if (!isUpdatingDisappearingTimer) {
                        scope.launch {
                            isUpdatingDisappearingTimer = true
                            val result = MessagingRepository.setConversationDisappearingTimer(conversationId, 0)
                            if (result.success && result.data == true) {
                                disappearingTimerSeconds = 0
                                selectedDisappearingTimerSeconds = 0
                                statusMessage = "Vanish Mode turned off for new messages."
                            } else {
                                errorMessage = safeError(result.error, "Vanish Mode could not be updated.")
                            }
                            isUpdatingDisappearingTimer = false
                        }
                    }
                }
            )
        }

        if (isSearchVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = NexoSpacing.sm, vertical = NexoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NexoOutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Search messages") },
                    enabled = !isSearching
                )
                NexoIconActionButton(
                    image = Icons.Default.Search,
                    contentDescription = "Run message search",
                    onClick = {
                        scope.launch {
                            isSearching = true
                            errorMessage = null
                            val result = MessagingRepository.searchMessages(
                                conversationId = conversationId,
                                query = searchQuery,
                                limit = 50
                            )
                            if (result.success) {
                                searchResults = result.data.orEmpty()
                                if (searchResults.isEmpty()) {
                                    errorMessage = "No matching messages found."
                                }
                            } else {
                                errorMessage = "Message search failed. Please try again."
                            }
                            isSearching = false
                        }
                    },
                    enabled = searchQuery.trim().length >= 2 && !isSearching,
                    loading = isSearching,
                    loadingDescription = "Searching messages"
                )
                NexoIconActionButton(
                    image = Icons.Default.Close,
                    contentDescription = "Close search",
                    onClick = {
                        isSearchVisible = false
                        searchQuery = ""
                        searchResults = emptyList()
                    }
                )
            }

            if (searchResults.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    items(searchResults, key = { it.messageId }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(NexoRadii.small),
                            onClick = {
                                val index = messages.indexOfFirst { it.id == item.messageId }
                                if (index >= 0) {
                                    scope.launch {
                                        listState.animateScrollToItem(index + if (hasProfileIntro) 1 else 0)
                                    }
                                } else {
                                    errorMessage = "Message found, but it is outside the messages currently loaded. Refresh or load older messages to view it."
                                }
                            }
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(
                                    resolveDisplayBody(item.messageBody),
                                    maxLines = 2,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    formatMessageTime(item.messageCreatedAt),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        if (pinnedMessages.isNotEmpty()) {
            val pinnedPreview = pinnedMessages.first()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.xs)
                    .clip(RoundedCornerShape(NexoRadii.medium))
                    .clickable {
                        val targetIndex = messages.indexOfFirst { it.id == pinnedPreview.messageId }
                        if (targetIndex >= 0) {
                            scope.launch {
                                listState.animateScrollToItem(targetIndex + if (hasProfileIntro) 1 else 0)
                            }
                        } else {
                            statusMessage = "Pinned message is not in the loaded part of this conversation yet."
                        }
                    },
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(NexoSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pinned message", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            pinnedPreview.messageBody.takeIf { it.isNotBlank() }?.let { resolveDisplayBody(it) } ?: "Attachment",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text("Jump", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        NexoDivider()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoading && messages.isEmpty() -> {
                    NexoLoadingState(
                        message = "Loading messages…",
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                messages.isEmpty() && errorMessage == null -> {
                    Text(
                        "No messages yet. Start the conversation!",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(NexoSpacing.xl),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    val bubblePositions by remember(messages) {
                        derivedStateOf {
                            computeNexoMessageBubblePositions(
                                messages.map { msg ->
                                    NexoBubbleGroupingInput(
                                        id = msg.id,
                                        senderId = msg.senderId,
                                        createdAt = msg.createdAt.orEmpty(),
                                        isDeleted = msg.deletedAt != null,
                                        isSystem = msg.messageType == "system"
                                    )
                                }
                            )
                        }
                    }
                    val latestSeenOutgoingMessageId by remember(messages, messageReceipts, currentUserId) {
                        derivedStateOf {
                            val readIds = messageReceipts.entries
                                .filter { it.value.readAt != null }
                                .map { it.key }
                                .toSet()
                            findLatestSeenOutgoingMessageId(
                                messages = messages.map { msg ->
                                    NexoBubbleGroupingInput(
                                        id = msg.id,
                                        senderId = msg.senderId,
                                        createdAt = msg.createdAt.orEmpty(),
                                        isDeleted = msg.deletedAt != null,
                                        isSystem = msg.messageType == "system"
                                    )
                                },
                                currentUserId = currentUserId,
                                readMessageIds = readIds
                            )
                        }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        NexoChatHistoryPaginationStatus(
                            olderMessagesLoadError = olderMessagesLoadError,
                            hasOlderMessages = hasOlderMessages,
                            isLoadingOlderMessages = isLoadingOlderMessages,
                            onLoadOlder = { scope.launch { loadOlderMessages() } },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = NexoSpacing.md)
                        )
                        LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            horizontal = 14.dp,
                            vertical = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!isGroupConversation && !isBroadcastChannel && !otherUserId.isNullOrBlank()) {
                            item(key = "nexo_profile_intro") {
                                val profile = otherMemberProfile
                                val profileName = memberNickname.takeIf { it.isNotBlank() }
                                    ?: listOfNotNull(profile?.firstName, profile?.lastName)
                                        .joinToString(" ").ifBlank { otherUserName }
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = NexoSpacing.sm),
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(NexoRadii.large),
                                    tonalElevation = 1.dp
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(NexoSpacing.lg),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                                    ) {
                                        if (!profile?.profilePhotoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = profile.profilePhotoUrl,
                                                contentDescription = "$profileName profile photo",
                                                modifier = Modifier.size(88.dp).clip(RoundedCornerShape(44.dp)),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.size(88.dp)
                                                    .clip(RoundedCornerShape(44.dp))
                                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    profileName.take(1).uppercase(),
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                        Text(profileName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        profile?.username?.takeIf { it.isNotBlank() }?.let {
                                            Text("@$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Text(
                                            buildString {
                                                append(if (profile?.isFriend == true) "Friends on NEXO" else "NEXO member")
                                                if (profile?.canViewProfileDetails == true && !profile.city.isNullOrBlank()) {
                                                    append(" · ")
                                                    append(profile.city)
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        NexoTextButton(
                                            onClick = { onOpenProfile(otherUserId) },
                                            enabled = !isLoadingOtherMemberProfile
                                        ) { Text("Profile") }
                                    }
                                }
                            }
                        }

                        items(
                            items = messages,
                            key = { it.id }
                        ) { message ->

                            val isMine =
                                message.senderId == currentUserId
                            val bubblePosition = bubblePositions[message.id] ?: NexoBubblePosition.SINGLE
                            val topTurnSpacing = if (
                                bubblePosition == NexoBubblePosition.SINGLE ||
                                bubblePosition == NexoBubblePosition.TOP
                            ) 6.dp else 0.dp

                            val sharedPostId = message.sharedPostId.takeIf {
                                message.messageType == "post_share"
                            }
                            var sharedPostPreview by remember(message.id) { mutableStateOf<NexoPost?>(null) }
                            var sharedPostLoaded by remember(message.id) { mutableStateOf(false) }
                            LaunchedEffect(sharedPostId) {
                                if (sharedPostId != null) {
                                    val result = PostsRepository.loadNotificationPost(sharedPostId)
                                    sharedPostPreview = result.getOrNull()
                                }
                                sharedPostLoaded = true
                            }

                            val messagePosition = messages.indexOfFirst { it.id == message.id }
                            val previousSenderId = messages.getOrNull(messagePosition - 1)?.senderId
                            val nextSenderId = messages.getOrNull(messagePosition + 1)?.senderId
                            val showGroupSenderLabel = isGroupConversation && !isMine && previousSenderId != message.senderId
                            val showGroupSenderAvatar = isGroupConversation && !isMine && nextSenderId != message.senderId
                            val senderProfile = message.senderId?.let { groupMemberProfiles[it] }
                            val senderDisplayName = listOfNotNull(senderProfile?.firstName, senderProfile?.lastName)
                                .joinToString(" ").ifBlank { senderProfile?.username ?: "Group member" }

                            val receipt =
                                if (isMine) {
                                    messageReceipts[message.id]
                                } else {
                                    null
                                }

                            val receiptTextColor =
                                when {
                                    receipt?.readAt != null ->
                                        NexoColors.ChatReadReceipt

                                    receipt?.deliveredAt != null ->
                                        NexoColors.ChatOutgoingText

                                    else ->
                                        NexoColors.ChatOutgoingText
                                }

                            val receiptSymbol =
                                when {
                                    receipt?.deliveredAt != null -> "✓✓"
                                    else -> "✓"
                                }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = topTurnSpacing)
                            ) {
                            NexoSwipeToReplyContainer(
                                enabled = !isBroadcastChannel || canPublishChannel,
                                onReplyTriggered = {
                                    replyingToMessage = message
                                    editingMessage = null
                                    selectedActionMessage = null
                                    selectedReactionMessage = null
                                    selectedReactionAnchor = messageReactionAnchors[message.id]
                                }
                            ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) {
                                    Arrangement.End
                                } else {
                                    Arrangement.Start
                                }
                            ) {
                                if (!isMine && isGroupConversation) {
                                    if (showGroupSenderAvatar) {
                                        AsyncImage(
                                            model = senderProfile?.profilePhotoUrl,
                                            contentDescription = senderDisplayName,
                                            modifier = Modifier.size(26.dp).clip(CircleShape)
                                        )
                                    } else {
                                        Spacer(Modifier.size(26.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }
                                Column(
                                    modifier = Modifier
                                        .onGloballyPositioned { coordinates ->
                                            val position = coordinates.positionInWindow()
                                            val estimatedPickerWidth = with(density) { 360.dp.roundToPx() }
                                            val estimatedPickerHeight = with(density) { 96.dp.roundToPx() }
                                            val centerX = position.x.toInt() + coordinates.size.width / 2
                                            val x = (centerX - estimatedPickerWidth / 2)
                                                .coerceIn(8, (screenWidthPx - estimatedPickerWidth - 8).coerceAtLeast(8))
                                            val belowY = position.y.toInt() + coordinates.size.height + with(density) { 8.dp.roundToPx() }
                                            val aboveY = position.y.toInt() - estimatedPickerHeight - with(density) { 8.dp.roundToPx() }
                                            messageReactionAnchors[message.id] = IntOffset(
                                                x = x,
                                                y = if (belowY + estimatedPickerHeight < screenHeightPx - 16) belowY else aboveY.coerceAtLeast(16)
                                            )
                                        }
                                        .combinedClickable(
                                            interactionSource = null,
                                            indication = null,
                                            onClickLabel = "Dismiss message actions",
                                            onLongClickLabel = "Open message actions",
                                            onClick = { selectedActionMessage = null },
                                            onDoubleClick = {
                                                selectedActionMessage = null
                                                if (message.deletedAt == null) {
                                                    val quickEmoji = resolveDoubleTapReactionEmoji(quickReactionEmoji)
                                                    scope.launch {
                                                        val result = MessagingRepository.addReaction(message.id, quickEmoji)
                                                        if (result.success) {
                                                            refreshMessageReactions(message.id)
                                                        } else {
                                                            selectedReactionMessage = message
                                                            selectedReactionAnchor = messageReactionAnchors[message.id]
                                                        }
                                                    }
                                                }
                                            },
                                            onLongClick = { selectedActionMessage = message }
                                        )
                                        .widthIn(max = 300.dp)
                                        .let { baseModifier ->
                                            val bubbleShape = nexoMessageBubbleShape(isMine, bubblePosition)
                                            if (isMine) {
                                                baseModifier.background(brush = ownBubbleBrush, shape = bubbleShape)
                                            } else {
                                                baseModifier.background(color = otherBubbleColor, shape = bubbleShape)
                                            }
                                        }
                                        .padding(
                                            horizontal = 14.dp,
                                            vertical = 10.dp
                                        )
                                ) {
                                    if (showGroupSenderLabel) {
                                        Text(
                                            senderDisplayName,
                                            color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                    message.replyToMessageId?.let { replyId ->
                                        val original = messages.firstOrNull { it.id == replyId }
                                        val replyLabel = when {
                                            original == null -> "Earlier message"
                                            original.deletedAt != null -> "Message deleted"
                                            original.body.isNullOrBlank() -> "Attachment"
                                            else -> resolveDisplayBody(original.body)
                                        }
                                        Text(
                                            "↪ Replying to: " + replyLabel,
                                            modifier = Modifier.clickable {
                                                scope.launch { jumpToReplyTarget(replyId) }
                                            },
                                            color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.primary,
                                            style = MaterialTheme.typography.labelSmall.copy(lineHeight = 18.sp),
                                            maxLines = 2
                                        )
                                    }

                                    if (message.deletedAt != null) {
                                        Text(
                                            "Message deleted",
                                            color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                        )
                                    } else if (message.messageType == "post_share") {
                                        NexoSurfaceCard(
                                            modifier = Modifier.fillMaxWidth().clickable(
                                                enabled = sharedPostPreview != null && !sharedPostId.isNullOrBlank(),
                                                onClickLabel = "Open shared post",
                                                role = Role.Button
                                            ) {
                                                sharedPostId?.let(onOpenPost)
                                            },
                                            containerColor = if (isMine) Color.White.copy(alpha = 0.12f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                Text(
                                                    "Shared a NEXO post",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary
                                                )
                                                when {
                                                    sharedPostPreview != null -> {
                                                        Text(
                                                            sharedPostPreview?.authorName?.ifBlank { "NEXO member" } ?: "NEXO member",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            sharedPostPreview?.content.orEmpty().ifBlank { "Photo or video post" },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 4
                                                        )
                                                        if (sharedPostPreview?.sharedPostId != null) {
                                                            Text(
                                                                "Originally by ${sharedPostPreview?.sharedAuthorName?.ifBlank { "NEXO member" } ?: "NEXO member"}",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                sharedPostPreview?.sharedContent.orEmpty().ifBlank { "Photo or video post" },
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 3
                                                            )
                                                        }
                                                        Text(
                                                            "Tap to open post",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    sharedPostLoaded -> Text(
                                                        "This post is no longer available to you.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                                                        NexoInlineProgressIndicator(
                                                            description = "Checking post availability",
                                                            size = 14.dp
                                                        )
                                                        Spacer(Modifier.width(8.dp))
                                                        Text(
                                                            "Checking post availability…",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else if (message.messageType == "location") {
                                        NexoLocationMessageContainer(
                                            messageId = message.id,
                                            isMine = isMine,
                                            onStatus = { statusMessage = it }
                                        )
                                    } else if (message.messageType == "poll") {
                                        NexoPollMessageCard(
                                            messageId = message.id,
                                            isMine = isMine,
                                            canClose = isMine || (isGroupConversation && canPinGroupMessages),
                                            refreshKey = pollRefreshNonce,
                                            onStatus = { statusMessage = it }
                                        )
                                    } else if (!message.body.isNullOrBlank()) {
                                        val isEncryptedEnvelope = NexoE2eeCrypto.isEncryptedEnvelope(message.body)
                                        val messageBody = resolveDisplayBody(message.body)
                                        Text(
                                            messageBody,
                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = if (messageBody in NEXO_STICKERS) {
                                                MaterialTheme.typography.displaySmall
                                            } else {
                                                MaterialTheme.typography.bodyLarge.copy(lineHeight = 28.sp)
                                            }
                                        )
                                        if (isEncryptedEnvelope || message.editedAt != null) {
                                            Text(
                                                listOfNotNull(
                                                    if (isEncryptedEnvelope) "🔒 E2EE" else null,
                                                    if (message.editedAt != null) "Edited" else null
                                                ).joinToString(" · "),
                                                color = if (isMine) NexoColors.ChatOutgoingText else MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }

                                    if (message.deletedAt == null && selectedActionMessage?.id == message.id) {
                                        val isEncryptedEnvelope = NexoE2eeCrypto.isEncryptedEnvelope(message.body)
                                        val canDecryptBody = !isEncryptedEnvelope || (e2eeSession?.canDecrypt(message.body) == true)
                                        DropdownMenu(
                                            expanded = true,
                                            onDismissRequest = { selectedActionMessage = null },
                                            modifier = Modifier.widthIn(max = 320.dp),
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 8.dp,
                                            shadowElevation = 10.dp
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                                    .padding(horizontal = NexoSpacing.xxs, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                            if (!isBroadcastChannel || canPublishChannel) {
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        replyingToMessage = message
                                                        editingMessage = null
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) { Text("Reply", style = MaterialTheme.typography.labelSmall) }
                                            }

                                            if (message.messageType == "text" && !message.body.isNullOrBlank() && canDecryptBody) {
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                                                        clipboard?.setPrimaryClip(
                                                            android.content.ClipData.newPlainText("NEXO message", resolveDisplayBody(message.body))
                                                        )
                                                        statusMessage = "Message copied."
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) { Text("Copy", style = MaterialTheme.typography.labelSmall) }
                                            }

                                            NexoTextButton(
                                                onClick = {
                                                    selectedActionMessage = null
                                                    messageDetailsTarget = message
                                                },
                                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                            ) { Text("Details", style = MaterialTheme.typography.labelSmall) }

                                            if (message.messageType == "text" && !message.body.isNullOrBlank() && !isEncryptedEnvelope) {
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        translationTargetLanguage = "bn"
                                                        translationResult = null
                                                        translationError = null
                                                        isTranslating = false
                                                        translateMessageTarget = message
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) { Text("Translate", style = MaterialTheme.typography.labelSmall) }
                                            }

                                            NexoTextButton(
                                                onClick = {
                                                    selectedActionMessage = null
                                                    selectedReactionMessage = message
                                                    selectedReactionAnchor = messageReactionAnchors[message.id]
                                                },
                                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                            ) { Text("React", style = MaterialTheme.typography.labelSmall) }

                                            if (!isMine && message.senderId != null) {
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        reportingMessage = message
                                                        reportReason = ""
                                                        reportDetails = ""
                                                        errorMessage = null
                                                        statusMessage = null
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) { Text("Report", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
                                            }

                                            if (!isEncryptedEnvelope && (message.messageType == "text" || messageAttachments[message.id].orEmpty().isNotEmpty())) {
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        forwardingMessage = message
                                                        forwardDestinations = emptyList()
                                                        forwardDestinationsLoadError = null
                                                        isForwarding = false
                                                        statusMessage = null
                                                        loadForwardDestinations()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) { Text("Forward", style = MaterialTheme.typography.labelSmall) }
                                            }

                                            if (isMine && message.messageType == "text" && canDecryptBody) {
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        editingMessage = message
                                                        replyingToMessage = null
                                                        messageDraft = resolveDisplayBody(message.body)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) { Text("Edit", style = MaterialTheme.typography.labelSmall) }
                                            }

                                            NexoTextButton(
                                                onClick = {
                                                    selectedActionMessage = null
                                                    deletingMessage = message
                                                },
                                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                            ) { Text("Delete", style = MaterialTheme.typography.labelSmall) }

                                            if (!isGroupConversation || canPinGroupMessages) {
                                                val isPinned = pinnedMessageIds.contains(message.id)
                                                NexoTextButton(
                                                    onClick = {
                                                        selectedActionMessage = null
                                                        scope.launch {
                                                            val result = if (isPinned) {
                                                                MessagingRepository.unpinMessage(message.id)
                                                            } else {
                                                                MessagingRepository.pinMessage(message.id)
                                                            }
                                                            if (result.success) {
                                                                pinnedMessageIds = if (isPinned) {
                                                                    pinnedMessageIds - message.id
                                                                } else {
                                                                    pinnedMessageIds + message.id
                                                                }
                                                                val refreshedPins = MessagingRepository.loadPinnedMessages(
                                                                    conversationId = conversationId,
                                                                    limit = 100
                                                                )
                                                                if (refreshedPins.success) {
                                                                    pinnedMessages = refreshedPins.data.orEmpty()
                                                                }
                                                            } else {
                                                                errorMessage = "Message pin could not be updated. Please try again."
                                                            }
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                                ) {
                                                    Text(
                                                        if (isPinned) "Unpin" else "Pin",
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }

                                            val isStarred = starredMessageIds.contains(message.id)
                                            NexoTextButton(
                                                onClick = {
                                                    selectedActionMessage = null
                                                    scope.launch {
                                                        val result = if (isStarred) {
                                                            MessagingRepository.unstarMessage(message.id)
                                                        } else {
                                                            MessagingRepository.starMessage(message.id)
                                                        }
                                                        if (result.success) {
                                                            starredMessageIds = if (isStarred) {
                                                                starredMessageIds - message.id
                                                            } else {
                                                                starredMessageIds + message.id
                                                            }
                                                        } else {
                                                            errorMessage = "Starred message could not be updated. Please try again."
                                                        }
                                                    }
                                                },
                                                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
                                            ) {
                                                Text(
                                                    if (isStarred) "★ Unstar" else "☆ Star",
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                        }
                                    }

                                    Spacer(Modifier.height(NexoSpacing.xxs))

                                    if (message.deletedAt == null) {
                                        messageAttachments[message.id].orEmpty().forEach { attachment ->
                                            if (attachment.mimeType.orEmpty().startsWith("image/")) {
                                                MessageImageAttachment(
                                                    attachment = attachment,
                                                    imageLoader = gifImageLoader
                                                )
                                            } else if (attachment.mimeType.orEmpty().startsWith("audio/")) {
                                                VoiceMessageAttachment(
                                                    attachment = attachment,
                                                    isMine = isMine
                                                )
                                            } else if (attachment.mimeType.orEmpty().startsWith("video/")) {
                                                MessageVideoAttachment(attachment = attachment)
                                            } else {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        "📎 " + (attachment.fileName ?: "Attachment"),
                                                        modifier = Modifier.weight(1f),
                                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                    NexoTextButton(
                                                        onClick = {
                                                            scope.launch {
                                                                val signed = MessagingRepository.getAttachmentSignedUrl(attachment)
                                                                if (signed.success && !signed.data.isNullOrBlank()) {
                                                                    try {
                                                                        context.startActivity(
                                                                            Intent(Intent.ACTION_VIEW).apply {
                                                                                setDataAndType(
                                                                                    Uri.parse(signed.data),
                                                                                    attachment.mimeType ?: "*/*"
                                                                                )
                                                                            }
                                                                        )
                                                                    } catch (_: Exception) {
                                                                        errorMessage = "No app is available to open this attachment."
                                                                    }
                                                                } else {
                                                                    errorMessage = "Attachment could not be opened. Please try again."
                                                                }
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                    ) {
                                                        Text("Open", color = if (isMine) Color.White else MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val reactionsForMessage = messageReactions[message.id].orEmpty()
                                    if (message.deletedAt == null && reactionsForMessage.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .offset(y = (-6).dp)
                                                .padding(horizontal = 4.dp),
                                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            reactionsForMessage
                                                .groupBy { it.reaction }
                                                .forEach { (reaction, reactionRows) ->
                                                    NexoTextButton(
                                                        onClick = {
                                                            scope.launch {
                                                                val alreadyReacted = reactionRows.any {
                                                                    it.userId == currentUserId
                                                                }
                                                                val result = if (alreadyReacted) {
                                                                    MessagingRepository.removeReaction(message.id, reaction)
                                                                } else {
                                                                    MessagingRepository.addReaction(message.id, reaction)
                                                                }
                                                                if (result.success) refreshMessageReactions(message.id)
                                                                else errorMessage = "Reaction could not be updated. Please try again."
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)
                                                    ) {
                                                        Text("$reaction ${reactionRows.size}")
                                                    }
                                                }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.End,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            formatMessageTime(message.createdAt),
                                            color = if (isMine) {
                                                NexoColors.ChatOutgoingText
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            style = MaterialTheme.typography.labelSmall
                                        )

                                        if (isMine) {
                                            Spacer(Modifier.width(5.dp))

                                            Text(
                                                receiptSymbol,
                                                color = receiptTextColor,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                            }
                            if (isMine && message.id == latestSeenOutgoingMessageId) {
                                val seenDisplayName = if (isGroupConversation) {
                                    "Seen"
                                } else {
                                    memberNickname.takeIf { it.isNotBlank() } ?: otherUserName
                                }
                                NexoSeenAvatarIndicator(
                                    avatarUrl = if (isGroupConversation) null else otherMemberProfile?.profilePhotoUrl,
                                    displayName = seenDisplayName
                                )
                            }
                            }
                        }
                    }
                    }
                }
            }
        }

        if (showJumpToLatest) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.xxs),
                horizontalArrangement = Arrangement.End
            ) {
                NexoTextButton(
                    onClick = {
                        scope.launch {
                            if (messages.isNotEmpty()) {
                                listState.animateScrollToItem(messages.lastIndex + if (hasProfileIntro) 1 else 0)
                            }
                        }
                    }
                ) {
                    Text("↓ Newest messages")
                }
            }
        }

        if (statusMessage != null) {
            Text(
                text = statusMessage!!,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (errorMessage != null) {
            Text(
                text = nexoUserMessage(errorMessage),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(
                    horizontal = 14.dp,
                    vertical = 6.dp
                ),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (replyingToMessage != null || editingMessage != null) {
            val contextMessage = editingMessage ?: replyingToMessage
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (editingMessage != null) "Editing message" else "Replying to message",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        contextMessage?.body?.takeIf { it.isNotBlank() }?.let { resolveDisplayBody(it) } ?: "Attachment",
                        maxLines = 1,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                NexoTextButton(onClick = {
                    replyingToMessage = null
                    editingMessage = null
                    messageDraft = ""
                }) { Text("Cancel") }
            }
        }

        NexoDivider()

        if (typingUsers.isNotEmpty()) {
            val typingCount = typingUsers.size
            val typingLabel = if (isGroupConversation) {
                if (typingCount == 1) "1 member is typing…"
                else "$typingCount members are typing…"
            } else {
                "${memberNickname.takeIf { it.isNotBlank() } ?: otherUserName} is typing…"
            }
            NexoMessengerTypingBubble(label = typingLabel)
        }

        if ((!isBroadcastChannel || canPublishChannel) && isRecordingVoice) {
            Text(
                "Recording voice message · ${formatVoiceDuration(voiceRecordingElapsedSeconds)}",
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 18.dp, end = 18.dp, top = NexoSpacing.xxs),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelMedium
            )
        }

        if ((!isBroadcastChannel || canPublishChannel) && voiceRecordingFile != null && !isRecordingVoice) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = NexoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f).padding(start = NexoSpacing.xs)) {
                    Text("Voice message ready", style = MaterialTheme.typography.bodyMedium)
                    Text(formatVoiceDuration(voiceRecordingElapsedSeconds), style = MaterialTheme.typography.labelSmall)
                }
                NexoIconActionButton(
                    image = Icons.Default.Delete,
                    contentDescription = "Discard voice message",
                    onClick = { discardVoiceRecording() },
                    enabled = !isSendingVoice
                )
                NexoIconActionButton(
                    image = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send voice message",
                    onClick = { sendVoiceRecording() },
                    enabled = !isSendingVoice && !isUploadingAttachment,
                    loading = isSendingVoice,
                    loadingDescription = "Sending voice message",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        fun sendDraftMessage() {
            val textToSend = messageDraft.trim()
            if (textToSend.isEmpty() || isSending || isUploadingAttachment) return

            val editingId = editingMessage?.id
            val replyToId = replyingToMessage?.id
            val isIdempotentTextSend = editingId == null && replyToId == null
            if (isIdempotentTextSend) {
                val key = resolveNexoDraftMessageSendKey(
                    currentClientMessageId = draftClientMessageId,
                    previousBody = draftClientMessageBody,
                    nextBody = textToSend,
                    newClientMessageId = UUID.randomUUID().toString()
                )
                draftClientMessageId = key.clientMessageId
                draftClientMessageBody = key.body
            }
            val clientMessageIdForSend = draftClientMessageId

            scope.launch {
                isSending = true
                errorMessage = null
                if (isIdempotentTextSend) textSendErrorMessage = null

                try {
                    val forceEncryptExisting = editingId != null &&
                        NexoE2eeCrypto.isEncryptedEnvelope(editingMessage?.body)
                    val wireResult = prepareWireTextForDirectChat(
                        plaintext = textToSend,
                        clientMessageId = if (isIdempotentTextSend) clientMessageIdForSend else null,
                        forceEncryptExistingE2ee = forceEncryptExisting
                    )
                    val wireText = wireResult.getOrElse { err ->
                        val waitingError = err.message ?: "Secret Chat encryption could not be verified."
                        if (isIdempotentTextSend) textSendErrorMessage = waitingError
                        else errorMessage = waitingError
                        return@launch
                    }
                    val result = when {
                        editingId != null -> MessagingRepository.editTextMessage(
                            editingId,
                            wireText
                        )
                        replyToId != null -> MessagingRepository.replyTextMessage(
                            conversationId,
                            replyToId,
                            wireText
                        )
                        else -> MessagingRepository.sendTextMessage(
                            conversationId = conversationId,
                            message = wireText,
                            clientMessageId = clientMessageIdForSend
                        )
                    }

                    if (result.success) {
                        publishTyping(false)
                        if (isIdempotentTextSend) {
                            e2eeWireCache = e2eeWireCache - clientMessageIdForSend
                        }
                        messageDraft = ""
                        draftClientMessageId = UUID.randomUUID().toString()
                        draftClientMessageBody = null
                        textSendErrorMessage = null
                        editingMessage = null
                        replyingToMessage = null
                        loadConversation()
                    } else {
                        val failure = safeError(
                            result.error,
                            "Message could not be sent. Please try again."
                        )
                        if (isIdempotentTextSend) {
                            textSendErrorMessage = failure
                        } else {
                            errorMessage = failure
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    val failure = "Message could not be sent. Please try again."
                    if (isIdempotentTextSend) {
                        textSendErrorMessage = failure
                    } else {
                        errorMessage = failure
                    }
                } finally {
                    isSending = false
                }
            }
        }


        if (
            textSendErrorMessage != null &&
            messageDraft.isNotBlank() &&
            editingMessage == null &&
            replyingToMessage == null &&
            (!isBroadcastChannel || canPublishChannel)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = NexoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    textSendErrorMessage.orEmpty(),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                NexoTextButton(
                    onClick = { sendDraftMessage() },
                    enabled = !isSending && !isUploadingAttachment
                ) {
                    Text("Retry")
                }
            }
        }

        if (
            stickerSendErrorMessage != null &&
            pendingStickerBody != null &&
            (!isBroadcastChannel || canPublishChannel)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = NexoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stickerSendErrorMessage.orEmpty(),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                NexoTextButton(
                    onClick = { sendPendingStickerMessage() },
                    enabled = !isSending && !isUploadingAttachment
                ) {
                    Text("Retry sticker")
                }
            }
        }

        if (isBroadcastChannel && !canPublishChannel) {
            Surface(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    "Only channel publishers can post. You can read and react to channel updates.",
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = NexoSpacing.md),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .navigationBarsPadding()
                .padding(
                    horizontal = 10.dp,
                    vertical = 8.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val collapseLeftTools = messageDraft.isNotBlank() && !composerToolsExpanded && !isRecordingVoice
            if (collapseLeftTools) {
                NexoIconActionButton(
                    image = Icons.Default.ChevronRight,
                    contentDescription = "Show composer actions",
                    onClick = { composerToolsExpanded = true },
                    tint = messengerTheme.accentColor
                )
            } else {
            NexoIconActionButton(
                image = Icons.Default.CameraAlt,
                contentDescription = "Take photo",
                onClick = {
                    if (!isUploadingAttachment && !isSending && !isRecordingVoice) {
                        if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            val file = File.createTempFile("nexo_camera_", ".jpg", context.cacheDir)
                            cameraCaptureFile = file
                            cameraCaptureLauncher.launch(
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            )
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                },
                enabled = !isUploadingAttachment && !isSending && !isRecordingVoice,
                tint = messengerTheme.accentColor
            )

            NexoIconActionButton(
                image = Icons.Default.PhotoLibrary,
                contentDescription = "Choose photos or videos",
                onClick = {
                    if (!isUploadingAttachment && !isSending && !isRecordingVoice) {
                        galleryPicker.launch(arrayOf("image/*", "video/mp4"))
                    }
                },
                enabled = !isUploadingAttachment && !isSending && !isRecordingVoice,
                tint = messengerTheme.accentColor
            )

            NexoIconActionButton(
                image = Icons.Default.AttachFile,
                contentDescription = "Attach file",
                onClick = {
                    if (!isUploadingAttachment && !isSending) {
                        attachmentPicker.launch(
                            arrayOf(
                                "image/jpeg", "image/png", "image/webp", "image/gif", "video/mp4",
                                "audio/mp4", "audio/aac", "audio/mpeg", "audio/ogg",
                                "audio/webm", "application/pdf"
                            )
                        )
                    }
                },
                enabled = !isUploadingAttachment && !isSending,
                loading = isUploadingAttachment,
                loadingDescription = "Uploading attachment",
                tint = messengerTheme.accentColor
            )

            if (!isBroadcastChannel) {
                NexoIconActionButton(
                    image = Icons.Default.LocationOn,
                    contentDescription = "Share current location",
                    onClick = { shareCurrentLocation() },
                    enabled = !isUploadingAttachment && !isSending && !isRecordingVoice && !isSharingLocation,
                    loading = isSharingLocation,
                    loadingDescription = "Sharing location",
                    tint = messengerTheme.accentColor
                )
            }

            if (isGroupConversation && !isBroadcastChannel) {
                NexoIconActionButton(
                    image = Icons.Default.MoreHoriz,
                    contentDescription = "Create poll",
                    onClick = {
                        if (!isUploadingAttachment && !isSending && !isRecordingVoice) {
                            showPollComposer = true
                        }
                    },
                    enabled = !isUploadingAttachment && !isSending && !isRecordingVoice,
                    tint = messengerTheme.accentColor
                )
            }

            NexoIconActionButton(
                image = if (isRecordingVoice) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isRecordingVoice) "Stop voice recording" else "Record voice message",
                onClick = {
                    if (isRecordingVoice) {
                        stopVoiceRecording()
                    } else if (
                        messageDraft.isBlank() &&
                        voiceRecordingFile == null &&
                        !isUploadingAttachment &&
                        !isSending
                    ) {
                        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startVoiceRecording()
                        } else {
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                enabled = isRecordingVoice || (
                    messageDraft.isBlank() &&
                    voiceRecordingFile == null &&
                    !isUploadingAttachment &&
                    !isSending
                ),
                tint = if (isRecordingVoice) MaterialTheme.colorScheme.error else messengerTheme.accentColor
            )

            NexoStickerPickerAction(
                onClick = { showStickerPicker = true },
                enabled = !isSending && !isUploadingAttachment && !isRecordingVoice &&
                    voiceRecordingFile == null && editingMessage == null && replyingToMessage == null
            )
            }

            NexoOutlinedTextField(
                value = messageDraft,
                onValueChange = {
                    if (it.length <= 10000) {
                        if (draftClientMessageBody != null && it.trim() != draftClientMessageBody) {
                            textSendErrorMessage = null
                        }
                        if (it.isNotBlank() && messageDraft.isBlank()) {
                            composerToolsExpanded = false
                        }
                        messageDraft = it
                        publishTyping(it.isNotBlank())
                    }
                },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        when {
                            editingMessage != null -> "Edit your message..."
                            replyingToMessage != null -> "Write a reply..."
                            else -> "Message"
                        }
                    )
                },
                enabled = !isSending && !isUploadingAttachment && !isRecordingVoice && voiceRecordingFile == null,
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                )
            )

            Spacer(Modifier.width(6.dp))

            if (messageDraft.isBlank() && !isSending) {
                IconButton(
                    onClick = {
                        messageDraft = quickReactionEmoji
                        sendDraftMessage()
                    },
                    enabled = !isUploadingAttachment && !isRecordingVoice && voiceRecordingFile == null
                ) {
                    Text(
                        text = quickReactionEmoji,
                        fontSize = 22.sp,
                        modifier = Modifier.semantics {
                            contentDescription = if (quickReactionEmoji == "👍") {
                                "Send quick like"
                            } else {
                                "Send quick reaction $quickReactionEmoji"
                            }
                        }
                    )
                }
            } else {
                NexoIconActionButton(
                    image = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send message",
                    onClick = { sendDraftMessage() },
                    enabled = !isSending && !isUploadingAttachment && !isRecordingVoice && voiceRecordingFile == null,
                    loading = isSending,
                    loadingDescription = "Sending message",
                    tint = messengerTheme.accentColor
                )
            }
        }
    }

        if (showLocationTtlDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!isSharingLocation) showLocationTtlDialog = false },
            title = { Text("Share current location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose how long your location should remain available to this conversation.")
                    listOf(
                        300 to "5 minutes",
                        900 to "15 minutes",
                        3600 to "1 hour",
                        28800 to "8 hours",
                        86400 to "24 hours"
                    ).forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selectedLocationTtlSeconds == option.first,
                                    enabled = !isSharingLocation,
                                    role = Role.RadioButton,
                                    onClick = { selectedLocationTtlSeconds = option.first }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedLocationTtlSeconds == option.first,
                                onClick = null,
                                enabled = !isSharingLocation
                            )
                            Text(option.second)
                        }
                    }
                    Text(
                        "Android may provide approximate or precise coordinates depending on the permission granted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                NexoPrimaryButton(
                    text = if (isSharingLocation) "Sharing…" else "Share location",
                    enabled = !isSharingLocation,
                    onClick = { shareLocationWithTtl(selectedLocationTtlSeconds) }
                )
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isSharingLocation,
                    onClick = { showLocationTtlDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showPollComposer) {
        NexoPollComposerDialog(
            onDismiss = { showPollComposer = false },
            onCreate = { question, options, multiple ->
                val result = MessagingRepository.createPoll(
                    conversationId = conversationId,
                    question = question,
                    options = options,
                    allowsMultiple = multiple
                )
                if (result.success) {
                    showPollComposer = false
                    loadConversation()
                }
                result
            }
        )
    }

    if (showStickerPicker) {
        val filteredStickers = filterNexoStickers(
            query = stickerSearchQuery,
            selectedPack = selectedStickerPack
        )

        NexoAlertDialog(
            onDismissRequest = { if (!isSending) showStickerPicker = false },
            title = { Text("Stickers") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    NexoOutlinedTextField(
                        value = stickerSearchQuery,
                        onValueChange = { stickerSearchQuery = it.take(40) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = !isSending,
                        label = { Text("Search stickers") }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NEXO_STICKER_PACK_NAMES.forEach { pack ->
                            NexoStickerPackAction(
                                pack = pack,
                                selected = selectedStickerPack == pack,
                                enabled = !isSending,
                                onClick = { selectedStickerPack = pack }
                            )
                        }
                    }
                    if (filteredStickers.isEmpty()) {
                        Text(
                            "No stickers match your search.",
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        filteredStickers.chunked(4).forEach { stickerRow ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                stickerRow.forEach { sticker ->
                                    NexoTextButton(
                                        modifier = Modifier.semantics {
                                            contentDescription = "Send ${sticker.name} sticker"
                                        },
                                        onClick = {
                                            pendingStickerBody = sticker.emoji
                                            showStickerPicker = false
                                            stickerSearchQuery = ""
                                            selectedStickerPack = "All"
                                            stickerSendErrorMessage = null
                                            sendPendingStickerMessage()
                                        },
                                        enabled = !isSending && stickerSendErrorMessage == null,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            sticker.emoji,
                                            style = MaterialTheme.typography.headlineMedium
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
                    onClick = {
                        showStickerPicker = false
                        stickerSearchQuery = ""
                        selectedStickerPack = "All"
                    },
                    enabled = !isSending
                ) {
                    Text("Close")
                }
            }
        )
    }

    if (showAlbumsDialog) {
        NexoAlertDialog(
            onDismissRequest = { showAlbumsDialog = false },
            title = { Text("Shared albums") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    NexoOutlinedTextField(
                        value = albumTitleDraft,
                        onValueChange = { albumTitleDraft = it.take(80) },
                        label = { Text("New album name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(NexoSpacing.xs))
                    NexoPrimaryButton(
                        text = "Create album",
                        onClick = {
                            scope.launch {
                                isCreatingAlbum = true
                                val result = MessagingRepository.createConversationAlbum(conversationId, albumTitleDraft)
                                if (result.success) {
                                    albumTitleDraft = ""
                                    loadConversationAlbums()
                                    statusMessage = "Album created."
                                } else errorMessage = safeError(result.error, "Album could not be created.")
                                isCreatingAlbum = false
                            }
                        },
                        enabled = albumTitleDraft.isNotBlank() && !isCreatingAlbum,
                        loading = isCreatingAlbum
                    )
                    NexoDivider(Modifier.padding(vertical = NexoSpacing.xs))
                    when {
                        isLoadingAlbums -> NexoLoadingState(
                            message = "Loading shared albums…",
                            modifier = Modifier.height(90.dp)
                        )
                        albumsLoadError != null -> NexoErrorState(
                            message = albumsLoadError ?: "Albums could not be loaded.",
                            onRetry = { loadConversationAlbums() }
                        )
                        conversationAlbums.isEmpty() -> Text(
                            "No albums yet. Create one to share photos and videos with this conversation.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                            items(conversationAlbums, key = { it.id }) { album ->
                                ListItem(
                                    headlineContent = { Text(album.title) },
                                    supportingContent = { Text("${album.itemCount} items") },
                                    modifier = Modifier.clickable(
                                        onClickLabel = "Open album ${album.title}",
                                        role = Role.Button
                                    ) { openConversationAlbum(album) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = { NexoTextButton(onClick = { showAlbumsDialog = false }) { Text("Done") } }
        )
    }

    if (showAlbumItemsDialog && selectedAlbum != null) {
        val album = selectedAlbum!!
        NexoAlertDialog(
            onDismissRequest = { showAlbumItemsDialog = false },
            title = { Text(album.title) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Shared with active members of this conversation. Each file is limited to 50 MB.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(NexoSpacing.xs))
                    when {
                        isLoadingAlbumItems -> NexoLoadingState(
                            message = "Loading album media…",
                            modifier = Modifier.height(100.dp)
                        )
                        albumItemsLoadError != null -> NexoErrorState(
                            message = albumItemsLoadError ?: "Album items could not be loaded.",
                            onRetry = { selectedAlbum?.let(::loadConversationAlbumItems) }
                        )
                        selectedAlbumItems.isEmpty() -> Text("This album is empty.")
                        else -> LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                            items(selectedAlbumItems, key = { it.id }) { item ->
                                if (item.mimeType.startsWith("video/")) {
                                    ConversationAlbumVideoAttachment(item = item)
                                } else {
                                    ListItem(
                                        headlineContent = { Text(item.fileName, maxLines = 1) },
                                        supportingContent = { Text("${item.mimeType} · ${android.text.format.Formatter.formatShortFileSize(context, item.fileSizeBytes)}") },
                                        trailingContent = {
                                            NexoTextButton(onClick = {
                                                scope.launch {
                                                    val signed = MessagingRepository.getConversationAlbumItemSignedUrl(item)
                                                    if (signed.success && !signed.data.isNullOrBlank()) {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                                                                setDataAndType(Uri.parse(signed.data), item.mimeType)
                                                            })
                                                        } catch (_: Exception) { errorMessage = "No app is available to open this media." }
                                                    } else errorMessage = "Album media could not be opened."
                                                }
                                            }) { Text("Open") }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    NexoPrimaryButton(
                        text = "Add photos or videos",
                        onClick = { albumMediaPicker.launch(arrayOf("image/*", "video/mp4")) },
                        enabled = !isUploadingAlbumItem,
                        loading = isUploadingAlbumItem,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = { NexoTextButton(onClick = { showAlbumItemsDialog = false }) { Text("Close") } }
        )
    }

    if (showNotificationSettingsDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!isUpdatingMute) showNotificationSettingsDialog = false
            },
            title = { Text("Notifications & sounds") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    Text(
                        if (isConversationMuted) {
                            "Notifications for this conversation are currently muted."
                        } else {
                            "Choose how long to mute notifications for this conversation. Other conversations remain unaffected."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isConversationMuted) {
                        NexoTextButton(
                            enabled = !isUpdatingMute,
                            onClick = {
                                showNotificationSettingsDialog = false
                                updateConversationMute(null)
                            }
                        ) { Text("Turn notifications back on") }
                    } else {
                        listOf(
                            "Mute for 15 minutes" to (15L * 60L),
                            "Mute for 1 hour" to (60L * 60L),
                            "Mute for 8 hours" to (8L * 60L * 60L),
                            "Mute for 24 hours" to (24L * 60L * 60L),
                            "Mute until unmuted" to -1L
                        ).forEach { (label, seconds) ->
                            NexoTextButton(
                                enabled = !isUpdatingMute,
                                onClick = {
                                    showNotificationSettingsDialog = false
                                    updateConversationMute(seconds)
                                }
                            ) { Text(label) }
                        }
                    }
                    if (isUpdatingMute) {
                        NexoLoadingState(
                            message = "Updating notifications…",
                            modifier = Modifier.height(56.dp)
                        )
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isUpdatingMute,
                    onClick = { showNotificationSettingsDialog = false }
                ) { Text("Close") }
            }
        )
    }

    messageDetailsTarget?.let { target ->
        val receipt = messageReceipts[target.id]
        NexoAlertDialog(
            onDismissRequest = { messageDetailsTarget = null },
            title = { Text("Message details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    Text("Sent: ${formatMessageTime(target.createdAt).ifBlank { "Unavailable" }}")
                    target.editedAt?.let { Text("Edited: ${formatMessageTime(it).ifBlank { "Unavailable" }}") }
                    if (target.senderId == currentUserId) {
                        Text("Delivered: ${formatMessageTime(receipt?.deliveredAt).ifBlank { "Not confirmed" }}")
                        Text("Seen: ${formatMessageTime(receipt?.readAt).ifBlank { "Not seen" }}")
                    } else {
                        Text("Delivery details are visible to the sender.")
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { messageDetailsTarget = null }) { Text("Close") }
            }
        )
    }

    translateMessageTarget?.let { target ->
        NexoAlertDialog(
            onDismissRequest = { if (!isTranslating) translateMessageTarget = null },
            title = { Text("Translate message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    Text(target.body.orEmpty(), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp))
                    Text("Translate to", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        listOf("bn" to "বাংলা", "en" to "English", "hi" to "हिन्दी", "es" to "Español", "fr" to "Français")
                            .forEach { (code, label) ->
                                FilterChip(
                                    selected = translationTargetLanguage == code,
                                    onClick = { translationTargetLanguage = code; translationResult = null; translationError = null },
                                    label = { Text(label) },
                                    enabled = !isTranslating
                                )
                            }
                    }
                    NexoPrimaryButton(
                        text = if (isTranslating) "Translating…" else "Translate",
                        onClick = {
                            if (!isTranslating) {
                                scope.launch {
                                    isTranslating = true
                                    translationError = null
                                    translationResult = null
                                    val result = MessagingRepository.translateMessage(target.id, translationTargetLanguage)
                                    if (result.success) translationResult = result.data
                                    else translationError = result.error ?: "Translation could not be completed."
                                    isTranslating = false
                                }
                            }
                        },
                        enabled = !isTranslating
                    )
                    if (isTranslating) {
                        NexoLoadingState(message = "Translating message…", modifier = Modifier.fillMaxWidth().height(56.dp))
                    }
                    translationError?.let { NexoInlineError(it, modifier = Modifier.fillMaxWidth()) }
                    translationResult?.let { translated ->
                        NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                translated,
                                modifier = Modifier.padding(NexoSpacing.md),
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    translationResult?.let { translated ->
                        NexoTextButton(onClick = {
                            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("NEXO translation", translated))
                            statusMessage = "Translation copied."
                        }) { Text("Copy translation") }
                    }
                    NexoTextButton(onClick = { if (!isTranslating) translateMessageTarget = null }) { Text("Close") }
                }
            },
            dismissButton = {
                NexoTextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("NEXO message", target.body.orEmpty()))
                    statusMessage = "Original message copied."
                }) { Text("Copy original") }
            }
        )
    }

    if (showE2eeDialog && !isGroupConversation && !isBroadcastChannel) {
        NexoE2eeSecretChatDialog(
            peerName = memberNickname.takeIf { it.isNotBlank() } ?: otherUserName,
            session = e2eeSession,
            working = e2eeWorking,
            errorMessage = e2eeError,
            onToggleEnabled = { nextEnabled ->
                if (e2eeWorking) return@NexoE2eeSecretChatDialog
                scope.launch {
                    e2eeWorking = true
                    e2eeError = null
                    try {
                        E2eeRepository.setConversationEnabled(conversationId, nextEnabled)
                            .onSuccess { confirmed ->
                                val uid = currentUserId ?: MessagingRepository.currentUserId()
                                if (!uid.isNullOrBlank()) {
                                    E2eeRepository.loadConversationSession(context, conversationId, uid)
                                        .onSuccess { e2eeSession = it }
                                } else {
                                    e2eeSession = e2eeSession?.let { cur ->
                                        cur.copy(state = cur.state.copy(enabled = confirmed))
                                    }
                                }
                                statusMessage = if (confirmed) {
                                    "Secret Chat encryption enabled."
                                } else {
                                    "Secret Chat encryption turned off."
                                }
                            }
                            .onFailure { err ->
                                e2eeError = err.message ?: "Could not update Secret Chat mode."
                            }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } finally {
                        e2eeWorking = false
                    }
                }
            },
            onDismiss = {
                showE2eeDialog = false
                e2eeError = null
            }
        )
    }

    if (showConversationReportDialog && !otherUserId.isNullOrBlank()) {
        val reportReasons = listOf(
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
            onDismissRequest = { if (!isSubmittingReport) showConversationReportDialog = false },
            title = { Text("Report person") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    Text("Choose a reason. Reports are reviewed by NEXO moderation.")
                    reportReasons.forEach { (value, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable(
                                enabled = !isSubmittingReport,
                                role = Role.RadioButton
                            ) { reportReason = value },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = reportReason == value,
                                onClick = { reportReason = value },
                                enabled = !isSubmittingReport
                            )
                            Text(label)
                        }
                    }
                    NexoOutlinedTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it.take(2000) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Additional details (optional)") }
                    )
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isSubmittingReport && reportReason.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isSubmittingReport = true
                            val result = MessagingRepository.submitMessageReport(
                                reason = reportReason,
                                details = reportDetails,
                                messageId = null,
                                reportedUserId = otherUserId
                            )
                            if (result.success && !result.data.isNullOrBlank()) {
                                statusMessage = "Report submitted. Thank you for helping keep NEXO safe."
                                showConversationReportDialog = false
                            } else {
                                errorMessage = safeError(result.error, "Report could not be submitted.")
                            }
                            isSubmittingReport = false
                        }
                    }
                ) { Text(if (isSubmittingReport) "Submitting…" else "Submit report") }
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isSubmittingReport,
                    onClick = { showConversationReportDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConversationDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!isDeletingConversation) showDeleteConversationDialog = false },
            title = { Text("Delete conversation?") },
            text = {
                Text("This removes the conversation from your inbox only. Other participants keep their messages and conversation history.")
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isDeletingConversation,
                    onClick = {
                        scope.launch {
                            isDeletingConversation = true
                            val result = MessagingRepository.deleteConversationForMe(conversationId)
                            if (result.success && result.data == true) {
                                statusMessage = "Conversation deleted from your inbox."
                                showDeleteConversationDialog = false
                                onBack()
                            } else {
                                errorMessage = safeError(result.error, "Conversation could not be deleted.")
                            }
                            isDeletingConversation = false
                        }
                    }
                ) { Text(if (isDeletingConversation) "Deleting…" else "Delete for me") }
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isDeletingConversation,
                    onClick = { showDeleteConversationDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showMemberPreferencesDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!isSavingMemberPreferences) showMemberPreferencesDialog = false
            },
            title = { Text("Nicknames & privacy") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    Text(
                        "Set a name for this contact in your inbox. Privacy options apply to this conversation on your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NexoOutlinedTextField(
                        value = memberNickname,
                        onValueChange = { memberNickname = it.take(40) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Nickname (optional)") }
                    )
                    Text("Typing indicator", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                        FilterChip(selected = typingIndicatorEnabled, onClick = { typingIndicatorEnabled = true }, label = { Text("On") }, enabled = !isSavingMemberPreferences)
                        FilterChip(selected = !typingIndicatorEnabled, onClick = { typingIndicatorEnabled = false }, label = { Text("Off") }, enabled = !isSavingMemberPreferences)
                    }
                    Text("Auto-save photos", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                        FilterChip(selected = autoSavePhotosEnabled, onClick = { autoSavePhotosEnabled = true }, label = { Text("On") }, enabled = !isSavingMemberPreferences)
                        FilterChip(selected = !autoSavePhotosEnabled, onClick = { autoSavePhotosEnabled = false }, label = { Text("Off") }, enabled = !isSavingMemberPreferences)
                    }
                    if (isLoadingMemberPreferences) NexoLoadingState(message = "Loading conversation preferences…", modifier = Modifier.height(72.dp))
                    memberPreferencesError?.let { NexoInlineError(it, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isLoadingMemberPreferences && !isSavingMemberPreferences && memberPreferencesError == null,
                    onClick = {
                        scope.launch {
                            isSavingMemberPreferences = true
                            val result = MessagingRepository.updateConversationMemberPreferences(
                                conversationId, memberNickname, typingIndicatorEnabled, autoSavePhotosEnabled
                            )
                            if (result.success && result.data == true) {
                                statusMessage = "Conversation preferences saved."
                                showMemberPreferencesDialog = false
                            } else memberPreferencesError = safeError(result.error, "Conversation preferences could not be saved.")
                            isSavingMemberPreferences = false
                        }
                    }
                ) { Text(if (isSavingMemberPreferences) "Saving…" else "Save") }
            },
            dismissButton = {
                NexoTextButton(enabled = !isSavingMemberPreferences, onClick = { showMemberPreferencesDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showReadReceiptDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!isUpdatingReadReceipts) showReadReceiptDialog = false
            },
            title = { Text("Read receipts") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    Text(
                        "When enabled, people you message can see when you've read their messages. This setting applies to your account across conversations.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        isLoadingReadReceipts -> NexoLoadingState(
                            message = "Loading privacy setting…",
                            modifier = Modifier.height(76.dp)
                        )
                        readReceiptSettingsError != null -> NexoErrorState(
                            message = readReceiptSettingsError ?: "Read receipt settings could not be loaded.",
                            onRetry = {
                                scope.launch {
                                    isLoadingReadReceipts = true
                                    readReceiptSettingsError = null
                                    val result = MessagingRepository.loadReadReceiptPreference()
                                    if (result.success) {
                                        showReadReceipts = result.data ?: true
                                        selectedReadReceipts = showReadReceipts
                                    } else {
                                        readReceiptSettingsError = safeError(
                                            result.error,
                                            "Read receipt settings could not be loaded."
                                        )
                                    }
                                    isLoadingReadReceipts = false
                                }
                            }
                        )
                        else -> Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedReadReceipts,
                                onClick = { selectedReadReceipts = true },
                                label = { Text("On") },
                                enabled = !isUpdatingReadReceipts
                            )
                            FilterChip(
                                selected = !selectedReadReceipts,
                                onClick = { selectedReadReceipts = false },
                                label = { Text("Off") },
                                enabled = !isUpdatingReadReceipts
                            )
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isLoadingReadReceipts &&
                        readReceiptSettingsError == null &&
                        !isUpdatingReadReceipts,
                    onClick = {
                        scope.launch {
                            isUpdatingReadReceipts = true
                            val result = MessagingRepository.updateReadReceiptPreference(selectedReadReceipts)
                            if (result.success && result.data == true) {
                                showReadReceipts = selectedReadReceipts
                                statusMessage = if (showReadReceipts) {
                                    "Read receipts turned on."
                                } else {
                                    "Read receipts turned off."
                                }
                                showReadReceiptDialog = false
                            } else {
                                readReceiptSettingsError = safeError(
                                    result.error,
                                    "Read receipt settings could not be updated."
                                )
                            }
                            isUpdatingReadReceipts = false
                        }
                    }
                ) {
                    Text(if (isUpdatingReadReceipts) "Saving…" else "Save")
                }
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isUpdatingReadReceipts,
                    onClick = { showReadReceiptDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showMessagingPermissionsDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!isUpdatingMessagingPrivacy) showMessagingPermissionsDialog = false
            },
            title = { Text("Message permissions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    Text(
                        "Choose who can start a new conversation with you. This is an account-wide privacy setting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        isLoadingMessagingPrivacy -> NexoLoadingState(
                            message = "Loading message permissions…",
                            modifier = Modifier.height(72.dp)
                        )
                        messagingPrivacyError != null -> NexoErrorState(
                            message = messagingPrivacyError ?: "Message permissions could not be loaded.",
                            onRetry = {
                                scope.launch {
                                    isLoadingMessagingPrivacy = true
                                    messagingPrivacyError = null
                                    val result = MessagingRepository.loadMessagingPrivacy()
                                    if (result.success) {
                                        messagingPrivacy = result.data ?: "friends_only"
                                        selectedMessagingPrivacy = messagingPrivacy
                                    } else {
                                        messagingPrivacyError = safeError(
                                            result.error,
                                            "Message permissions could not be loaded."
                                        )
                                    }
                                    isLoadingMessagingPrivacy = false
                                }
                            }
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
                                        .clickable(enabled = !isUpdatingMessagingPrivacy) {
                                            selectedMessagingPrivacy = value
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedMessagingPrivacy == value,
                                        onClick = { selectedMessagingPrivacy = value },
                                        enabled = !isUpdatingMessagingPrivacy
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
                    enabled = !isLoadingMessagingPrivacy &&
                        messagingPrivacyError == null &&
                        !isUpdatingMessagingPrivacy,
                    onClick = {
                        scope.launch {
                            isUpdatingMessagingPrivacy = true
                            val result = MessagingRepository.updateMessagingPrivacy(selectedMessagingPrivacy)
                            if (result.success && result.data == true) {
                                messagingPrivacy = selectedMessagingPrivacy
                                statusMessage = "Message permissions updated."
                                showMessagingPermissionsDialog = false
                            } else {
                                messagingPrivacyError = safeError(
                                    result.error,
                                    "Message permissions could not be updated."
                                )
                            }
                            isUpdatingMessagingPrivacy = false
                        }
                    }
                ) { Text(if (isUpdatingMessagingPrivacy) "Saving…" else "Save") }
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isUpdatingMessagingPrivacy,
                    onClick = { showMessagingPermissionsDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showCreateGroupDialog && !otherUserId.isNullOrBlank()) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!isCreatingGroup) showCreateGroupDialog = false
            },
            title = { Text("Create group chat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)) {
                    Text("Create a new group and send $otherUserName an invitation.")
                    NexoOutlinedTextField(
                        value = createGroupTitle,
                        onValueChange = { createGroupTitle = it.take(100) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Group name") }
                    )
                    createGroupError?.let { NexoInlineError(it, modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isCreatingGroup && createGroupTitle.isNotBlank(),
                    onClick = {
                        scope.launch {
                            isCreatingGroup = true
                            createGroupError = null
                            try {
                                val groupId = GroupRepository.createGroup(createGroupTitle.trim(), null)
                                var invitationSent = true
                                try {
                                    GroupRepository.inviteMember(groupId, otherUserId)
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    invitationSent = false
                                }
                                showCreateGroupDialog = false
                                onOpenGroupConversation(groupId, createGroupTitle.trim())
                                statusMessage = if (invitationSent) {
                                    "Group created and invitation sent to $otherUserName."
                                } else {
                                    "Group created, but the invitation could not be sent. You can invite this person from group settings."
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                createGroupError = safeError(error.message, "Group could not be created. Please try again.")
                            } finally {
                                isCreatingGroup = false
                            }
                        }
                    }
                ) { Text(if (isCreatingGroup) "Creating…" else "Create group") }
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isCreatingGroup,
                    onClick = { showCreateGroupDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    if (showEncryptionInfoDialog) {
        val isDirectChat = !isGroupConversation && !isBroadcastChannel
        val isE2eeActive = e2eeSession?.canEncryptOutgoing == true
        NexoAlertDialog(
            onDismissRequest = { showEncryptionInfoDialog = false },
            title = { Text("Message encryption") },
            text = {
                Text(
                    when {
                        isDirectChat && isE2eeActive ->
                            "Secret Chat mode is active for this conversation. New messages are end-to-end encrypted on your device using P-256 ECDH + AES-256-GCM before leaving your phone. You can verify your 60-digit Safety Number with $otherUserName at any time."
                        isDirectChat ->
                            "NEXO protects all connections with transport encryption (HTTPS/TLS). You can enable optional End-to-End Encrypted Secret Chat mode and verify your 60-digit Safety Number for this 1:1 conversation."
                        else ->
                            "NEXO protects group and channel connections with transport encryption (HTTPS/TLS). End-to-end encrypted Secret Chat mode is currently available for 1:1 direct conversations."
                    }
                )
            },
            confirmButton = {
                if (isDirectChat) {
                    NexoTextButton(onClick = {
                        showEncryptionInfoDialog = false
                        e2eeError = null
                        showE2eeDialog = true
                        scope.launch { refreshE2eeSession(force = true) }
                    }) { Text("Secret Chat settings") }
                } else {
                    NexoTextButton(onClick = { showEncryptionInfoDialog = false }) { Text("Close") }
                }
            },
            dismissButton = if (isDirectChat) {
                {
                    NexoTextButton(onClick = { showEncryptionInfoDialog = false }) { Text("Close") }
                }
            } else {
                null
            }
        )
    }

    if (showPinnedMessagesDialog) {
        NexoAlertDialog(
            onDismissRequest = { showPinnedMessagesDialog = false },
            title = { Text("Pinned messages") },
            text = {
                when {
                    isLoadingPinnedMessages -> NexoLoadingState(
                        message = "Loading pinned messages…",
                        modifier = Modifier.height(100.dp)
                    )
                    pinnedMessagesLoadError != null -> NexoErrorState(
                        message = pinnedMessagesLoadError ?: "Pinned messages could not be loaded.",
                        onRetry = {
                            scope.launch {
                                isLoadingPinnedMessages = true
                                val result = MessagingRepository.loadPinnedMessages(conversationId)
                                if (result.success) {
                                    pinnedMessages = result.data.orEmpty()
                                    pinnedMessagesLoadError = null
                                } else {
                                    pinnedMessagesLoadError = safeError(result.error, "Pinned messages could not be loaded.")
                                }
                                isLoadingPinnedMessages = false
                            }
                        }
                    )
                    pinnedMessages.isEmpty() -> Text(
                        "No pinned messages in this conversation.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> LazyColumn(
                        modifier = Modifier.heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        items(pinnedMessages, key = { it.messageId }) { pinned ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        pinned.messageBody.takeIf { it.isNotBlank() }?.let { resolveDisplayBody(it) } ?: "Attachment or system message",
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                supportingContent = {
                                    Text(pinned.messageCreatedAt)
                                },
                                modifier = Modifier.clickable {
                                    val index = messages.indexOfFirst { it.id == pinned.messageId }
                                    if (index >= 0) {
                                        scope.launch { listState.animateScrollToItem(index + if (hasProfileIntro) 1 else 0) }
                                    }
                                    showPinnedMessagesDialog = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showPinnedMessagesDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showMediaGallery) {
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
        val visibleLinks = if (mediaGalleryFilter == "Links") {
            messages.asSequence()
                .filter { it.deletedAt == null && !it.body.isNullOrBlank() }
                .flatMap { message ->
                    val decoded = resolveDisplayBody(message.body)
                    Regex("https?://[^\\s<>]+", RegexOption.IGNORE_CASE)
                        .findAll(decoded)
                        .map { match -> Triple(message, decoded, match.value.trimEnd('.', ',', ')', ']', '!', '?')) }
                }
                .distinctBy { it.third }
                .toList()
        } else emptyList()
        NexoAlertDialog(
            onDismissRequest = { showMediaGallery = false },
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
                                onClick = { mediaGalleryFilter = filter },
                                label = { Text(filter) }
                            )
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                    when {
                        isLoadingMediaGallery -> NexoLoadingState(
                            message = "Loading shared media…",
                            modifier = Modifier.height(160.dp)
                        )
                        mediaGalleryLoadError != null && galleryAttachments.isEmpty() -> NexoErrorState(
                            message = mediaGalleryLoadError ?: "Shared media could not be loaded.",
                            onRetry = { scope.launch { loadConversationMedia() } },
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
                                            errorMessage = "This link could not be opened."
                                        }
                                    }
                                )
                            }
                        }
                        visibleMedia.isEmpty() && (mediaGalleryFilter != "Links" || visibleLinks.isEmpty()) -> Column(modifier = Modifier.fillMaxWidth()) {
                            if (mediaGalleryLoadError != null) {
                                NexoErrorState(
                                    message = mediaGalleryLoadError ?: "Some shared media could not be loaded.",
                                    onRetry = { scope.launch { loadConversationMedia() } }
                                )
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
                            if (mediaGalleryLoadError != null) {
                                NexoErrorState(
                                    message = mediaGalleryLoadError ?: "Some shared media could not be loaded.",
                                    onRetry = { scope.launch { loadConversationMedia() } }
                                )
                            }
                            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                                items(visibleMedia, key = { it.id }) { attachment ->
                                    MessageGalleryItem(
                                        attachment = attachment,
                                        imageLoader = gifImageLoader,
                                        onOpen = {
                                            scope.launch {
                                                val signed = MessagingRepository.getAttachmentSignedUrl(attachment)
                                                if (signed.success && !signed.data.isNullOrBlank()) {
                                                    try {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                                                            setDataAndType(Uri.parse(signed.data), attachment.mimeType ?: "*/*")
                                                        })
                                                    } catch (_: Exception) {
                                                        errorMessage = "No app is available to open this attachment."
                                                    }
                                                } else {
                                                    errorMessage = "Attachment could not be opened. Please try again."
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showMediaGallery = false }) { Text("Close") }
            }
        )
    }

    reportingMessage?.let { sourceMessage ->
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
            onDismissRequest = { if (!isSubmittingReport) reportingMessage = null },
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
                                    enabled = !isSubmittingReport,
                                    role = Role.RadioButton,
                                    onClick = { reportReason = value }
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = reportReason == value,
                                onClick = null,
                                enabled = !isSubmittingReport
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.height(NexoSpacing.xs))
                    NexoOutlinedTextField(
                        value = reportDetails,
                        onValueChange = { if (it.length <= 2000) reportDetails = it },
                        label = { Text("Additional details (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4,
                        enabled = !isSubmittingReport,
                        supportingText = { Text("${reportDetails.length}/2000") }
                    )
                }
            },
            confirmButton = {
                NexoTextButton(
                    onClick = {
                        if (reportReason.isNotBlank() && !isSubmittingReport) {
                            scope.launch {
                                isSubmittingReport = true
                                errorMessage = null
                                statusMessage = null
                                try {
                                    val result = MessagingRepository.submitMessageReport(
                                        reason = reportReason,
                                        details = reportDetails.trim().takeIf { it.isNotEmpty() },
                                        messageId = sourceMessage.id,
                                        reportedUserId = sourceMessage.senderId
                                    )
                                    if (result.success) {
                                        reportingMessage = null
                                        statusMessage = "Report submitted. Thank you for helping keep NEXO safe."
                                    } else {
                                        errorMessage = safeError(result.error, "Report could not be submitted. Please try again.")
                                    }
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    errorMessage = "Report could not be submitted. Please try again."
                                } finally {
                                    isSubmittingReport = false
                                }
                            }
                        }
                    },
                    enabled = reportReason.isNotBlank() && !isSubmittingReport
                ) {
                    if (isSubmittingReport) NexoInlineProgressIndicator(
                        description = "Submitting message report",
                        size = 18.dp
                    )
                    else Text("Submit report")
                }
            },
            dismissButton = {
                NexoTextButton(
                    onClick = { reportingMessage = null },
                    enabled = !isSubmittingReport
                ) { Text("Cancel") }
            }
        )
    }

    forwardingMessage?.let { sourceMessage ->
        NexoAlertDialog(
            onDismissRequest = {
                if (!isForwarding) forwardingMessage = null
            },
            title = { Text("Forward message") },
            text = {
                Column {
                    Text(
                        if (!sourceMessage.body.isNullOrBlank()) {
                            resolveDisplayBody(sourceMessage.body)
                        } else {
                            val count = messageAttachments[sourceMessage.id].orEmpty().size
                            if (count == 1) "Attachment" else count.toString() + " attachments"
                        },
                        maxLines = 3,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(NexoSpacing.sm))
                    when {
                        isLoadingForwardDestinations -> NexoLoadingState(
                            message = "Loading conversations…",
                            modifier = Modifier.height(90.dp)
                        )
                        forwardDestinationsLoadError != null -> NexoErrorState(
                            message = forwardDestinationsLoadError ?: "Available conversations could not be loaded.",
                            onRetry = { loadForwardDestinations() }
                        )
                        forwardDestinations.isEmpty() -> {
                            Text(
                                "No other direct conversations are available to forward this message to.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .heightIn(max = 340.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                forwardDestinations.forEach { destination ->
                                    NexoTextButton(
                                        onClick = {
                                            if (!isForwarding) {
                                                scope.launch {
                                                    isForwarding = true
                                                    errorMessage = null
                                                    statusMessage = null
                                                    try {
                                                        val result = MessagingRepository.forwardMessageContent(
                                                            sourceMessage = sourceMessage,
                                                            destinationConversationId = destination.conversationId
                                                        )
                                                        if (result.success) {
                                                            forwardingMessage = null
                                                            statusMessage = if ((result.data ?: 0) > 1) {
                                                                "Message and ${(result.data ?: 1) - 1} attachment(s) forwarded to ${destination.otherUserName}."
                                                            } else {
                                                                "Message forwarded to ${destination.otherUserName}."
                                                            }
                                                        } else {
                                                            errorMessage = safeError(
                                                                result.error,
                                                                "Message could not be forwarded. Please try again."
                                                            )
                                                        }
                                                    } catch (cancelled: CancellationException) {
                                                        throw cancelled
                                                    } catch (_: Exception) {
                                                        errorMessage = "Message could not be forwarded. Please try again."
                                                    } finally {
                                                        isForwarding = false
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !isForwarding,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            destination.otherUserName.ifBlank { "Direct conversation" },
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Start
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
                    onClick = { forwardingMessage = null },
                    enabled = !isForwarding
                ) { Text("Close") }
            }
        )
    }


    if (showDisappearingTimerDialog) {
        NexoAlertDialog(
            onDismissRequest = {
                if (!isUpdatingDisappearingTimer) showDisappearingTimerDialog = false
            },
            title = { Text("Disappearing messages") },
            text = {
                Column {
                    Text(
                        "The countdown starts when the first recipient reads a message. " +
                            "Changing this setting applies to messages that have not yet been read."
                    )
                    Spacer(Modifier.height(10.dp))
                    listOf(
                        0 to "Off",
                        86400 to "24 hours",
                        604800 to "7 days",
                        7776000 to "90 days"
                    ).forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selectedDisappearingTimerSeconds == option.first,
                                    enabled = !isUpdatingDisappearingTimer,
                                    role = Role.RadioButton,
                                    onClick = { selectedDisappearingTimerSeconds = option.first }
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedDisappearingTimerSeconds == option.first,
                                onClick = null,
                                enabled = !isUpdatingDisappearingTimer
                            )
                            Text(option.second)
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !isUpdatingDisappearingTimer,
                    onClick = {
                        scope.launch {
                            isUpdatingDisappearingTimer = true
                            val result = MessagingRepository.setConversationDisappearingTimer(
                                conversationId,
                                selectedDisappearingTimerSeconds
                            )
                            if (result.success && result.data == true) {
                                disappearingTimerSeconds = selectedDisappearingTimerSeconds
                                statusMessage = when (disappearingTimerSeconds) {
                                    0 -> "Disappearing messages turned off for new messages."
                                    86400 -> "New messages will disappear after 24 hours."
                                    604800 -> "New messages will disappear after 7 days."
                                    else -> "New messages will disappear after 90 days."
                                }
                                showDisappearingTimerDialog = false
                            } else {
                                errorMessage = safeError(
                                    result.error,
                                    "Disappearing-message setting could not be updated."
                                )
                            }
                            isUpdatingDisappearingTimer = false
                        }
                    }
                ) {
                    if (isUpdatingDisappearingTimer) {
                        NexoInlineProgressIndicator(
                            description = "Saving disappearing-message timer",
                            size = 16.dp
                        )
                    } else {
                        Text("Save")
                    }
                }
            },
            dismissButton = {
                NexoTextButton(
                    enabled = !isUpdatingDisappearingTimer,
                    onClick = { showDisappearingTimerDialog = false }
                ) { Text("Cancel") }
            }
        )
    }

    deletingMessage?.let { target ->
        NexoAlertDialog(
            onDismissRequest = { deletingMessage = null },
            title = { Text("Delete message?") },
            text = { Text("Choose whether to remove this message only from your view or for everyone.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    NexoTextButton(onClick = {
                        deletingMessage = null
                        scope.launch {
                            val result = MessagingRepository.deleteMessage(target.id, "me")
                            if (result.success) loadConversation()
                            else errorMessage = "Message could not be deleted. Please try again."
                        }
                    }) { Text("Delete for me") }
                    if (target.senderId == currentUserId) {
                        NexoTextButton(onClick = {
                            deletingMessage = null
                            scope.launch {
                                val result = MessagingRepository.deleteMessage(target.id, "everyone")
                                if (result.success) loadConversation()
                                else errorMessage = "Message could not be deleted for everyone."
                            }
                        }) { Text("Delete for everyone") }
                    }
                    NexoTextButton(onClick = { deletingMessage = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showChatThemeDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!isUpdatingChatTheme) showChatThemeDialog = false },
            title = { Text("Chat theme") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    Text(
                        "Pick a Messenger gradient theme for this chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NEXO_MESSENGER_THEMES.forEach { spec ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(NexoRadii.medium),
                            color = if (selectedChatTheme == spec.key) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(
                                        selected = selectedChatTheme == spec.key,
                                        enabled = !isUpdatingChatTheme,
                                        role = Role.RadioButton,
                                        onClick = { selectedChatTheme = spec.key }
                                    )
                                    .padding(horizontal = 10.dp, vertical = NexoSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(spec.outgoingBrush())
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(spec.label, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                RadioButton(
                                    selected = selectedChatTheme == spec.key,
                                    onClick = null,
                                    enabled = !isUpdatingChatTheme
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(enabled = !isUpdatingChatTheme, onClick = {
                    scope.launch {
                        isUpdatingChatTheme = true
                        val result = MessagingRepository.setConversationChatTheme(conversationId, selectedChatTheme)
                        if (result.success && result.data == true) {
                            chatTheme = selectedChatTheme
                            statusMessage = "Chat theme updated on your account."
                            showChatThemeDialog = false
                        } else errorMessage = safeError(result.error, "Chat theme could not be updated.")
                        isUpdatingChatTheme = false
                    }
                }) {
                    if (isUpdatingChatTheme) NexoInlineProgressIndicator(
                        description = "Updating chat theme",
                        size = 16.dp
                    ) else Text("Apply")
                }
            },
            dismissButton = { NexoTextButton(enabled = !isUpdatingChatTheme, onClick = { showChatThemeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showChatInfoDialog) {
        NexoMessengerChatInfoDialog(
            displayName = headerDisplayName,
            subtitle = headerSubtitle,
            avatarUrl = if (isGroupConversation) null else otherMemberProfile?.profilePhotoUrl,
            isGroupConversation = isGroupConversation,
            isBroadcastChannel = isBroadcastChannel,
            isMuted = isConversationMuted,
            isE2eeActive = e2eeSession?.state?.enabled == true,
            isVanishModeOn = disappearingTimerSeconds > 0,
            currentTheme = messengerTheme,
            quickEmoji = quickReactionEmoji,
            onDismiss = { showChatInfoDialog = false },
            onOpenProfile = if (!isGroupConversation && !isBroadcastChannel && !otherUserId.isNullOrBlank()) {
                { onOpenProfile(otherUserId) }
            } else null,
            onToggleMute = { updateConversationMute(if (isConversationMuted) null else -1L) },
            onOpenSearch = { isSearchVisible = true },
            onOpenMediaGallery = {
                showMediaGallery = true
                mediaGalleryFilter = "All"
                scope.launch { loadConversationMedia() }
            },
            onOpenThemePicker = {
                selectedChatTheme = chatTheme
                showChatThemeDialog = true
            },
            onOpenQuickEmojiPicker = { showQuickEmojiDialog = true },
            onOpenNicknames = {
                showMemberPreferencesDialog = true
                isLoadingMemberPreferences = true
                memberPreferencesError = null
                scope.launch {
                    val result = MessagingRepository.loadConversationMemberPreferences(conversationId)
                    if (result.success) {
                        val preferences = result.data
                        memberNickname = preferences?.nickname.orEmpty()
                        typingIndicatorEnabled = preferences?.typingIndicatorEnabled ?: true
                        autoSavePhotosEnabled = preferences?.autoSavePhotos ?: false
                    } else {
                        memberPreferencesError = safeError(result.error, "Conversation preferences could not be loaded.")
                    }
                    isLoadingMemberPreferences = false
                }
            },
            onOpenE2ee = if (!isGroupConversation && !isBroadcastChannel) {
                {
                    e2eeError = null
                    showE2eeDialog = true
                    val uid = currentUserId ?: MessagingRepository.currentUserId()
                    if (!uid.isNullOrBlank()) {
                        scope.launch {
                            E2eeRepository.loadConversationSession(context, conversationId, uid)
                                .onSuccess { e2eeSession = it }
                        }
                    }
                }
            } else null,
            onToggleVanishMode = {
                if (!isUpdatingDisappearingTimer) {
                    val targetSeconds = if (disappearingTimerSeconds > 0) 0 else 86400
                    scope.launch {
                        isUpdatingDisappearingTimer = true
                        val result = MessagingRepository.setConversationDisappearingTimer(conversationId, targetSeconds)
                        if (result.success && result.data == true) {
                            disappearingTimerSeconds = targetSeconds
                            selectedDisappearingTimerSeconds = targetSeconds
                            statusMessage = if (targetSeconds > 0) {
                                "Vanish Mode turned on (new messages disappear after 24h)."
                            } else {
                                "Vanish Mode turned off."
                            }
                        } else {
                            errorMessage = safeError(result.error, "Vanish Mode could not be updated.")
                        }
                        isUpdatingDisappearingTimer = false
                    }
                }
            },
            onOpenDisappearingTimer = {
                selectedDisappearingTimerSeconds = disappearingTimerSeconds
                showDisappearingTimerDialog = true
            },
            onOpenPinnedMessages = {
                showPinnedMessagesDialog = true
                isLoadingPinnedMessages = true
                pinnedMessagesLoadError = null
                scope.launch {
                    val result = MessagingRepository.loadPinnedMessages(conversationId)
                    if (result.success) pinnedMessages = result.data.orEmpty()
                    else pinnedMessagesLoadError = safeError(result.error, "Pinned messages could not be loaded.")
                    isLoadingPinnedMessages = false
                }
            },
            onOpenStarredMessages = {
                val count = starredMessageIds.size
                statusMessage = if (count > 0) {
                    "$count starred message${if (count == 1) "" else "s"} in this chat (marked with ★)."
                } else {
                    "No starred messages yet. Long-press any message to star it."
                }
            },
            onOpenSharedAlbum = {
                showAlbumsDialog = true
                loadConversationAlbums()
            },
            onOpenGroupManagement = if (isGroupConversation && !isBroadcastChannel) {
                { showConversationMenu = true }
            } else null,
            onOpenMoreOptions = { showConversationMenu = true }
        )
    }

    if (showQuickEmojiDialog) {
        NexoQuickEmojiPickerDialog(
            selectedEmoji = quickReactionEmoji,
            onSelect = { chosen ->
                quickReactionEmoji = NexoMessengerQuickEmojiStore.setQuickEmoji(
                    quickEmojiContext,
                    activeAccountSlotId,
                    conversationId,
                    chosen
                )
                statusMessage = "Quick reaction updated to $quickReactionEmoji."
                showQuickEmojiDialog = false
            },
            onDismiss = { showQuickEmojiDialog = false }
        )
    }

    selectedReactionMessage?.let { selectedMessage ->
        NexoReactionPicker(
            visible = true,
            selectedReaction = null,
            anchorOffset = selectedReactionAnchor,
            onDismiss = {
                selectedReactionMessage = null
                selectedReactionAnchor = null
            },
            onSelect = { reaction ->
                selectedReactionMessage = null
                selectedReactionAnchor = null
                scope.launch {
                    val reactionValue = NexoCommentReactions.find(reaction)?.emoji ?: reaction
                    val result = MessagingRepository.addReaction(
                        selectedMessage.id,
                        reactionValue
                    )
                    if (result.success) {
                        refreshMessageReactions(selectedMessage.id)
                    } else {
                        errorMessage = "Reaction could not be added. Please try again."
                    }
                }
            }
        )
    }
    if (incomingCall != null) {
        val call = incomingCall!!
        NexoAlertDialog(
            onDismissRequest = { },
            title = { Text(if (call.callType == "video") "Incoming video call" else "Incoming audio call") },
            text = {
                Text(
                    if (isGroupConversation) "Your group is inviting you to join a call."
                    else "$otherUserName is calling you."
                )
            },
            confirmButton = {
                NexoPrimaryButton(
                    text = "Accept",
                    onClick = {
                        requestCallAccess(
                            action = "join",
                            type = call.callType,
                            callId = call.id
                        )
                    }
                )
            },
            dismissButton = {
                NexoTextButton(
                    onClick = {
                        incomingCall = null
                        scope.launch { CallRepository.declineCall(call.id) }
                    }
                ) { Text("Decline") }
            }
        )
    }
}
