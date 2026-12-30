package com.nexo.community

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

private const val NEXO_VIDEO_THUMBNAIL_MAX_EDGE = 720
private const val NEXO_VIDEO_THUMBNAIL_CACHE_SIZE_BYTES = 12 * 1024 * 1024
private const val NEXO_VIDEO_THUMBNAIL_FALLBACK_MAX_SOURCE_EDGE = 1920

internal fun shouldAttemptNexoVideoThumbnailFallback(
    width: Int?,
    height: Int?,
    maxSourceEdge: Int = NEXO_VIDEO_THUMBNAIL_FALLBACK_MAX_SOURCE_EDGE
): Boolean = width != null && height != null && width > 0 && height > 0 &&
    maxSourceEdge > 0 && maxOf(width, height) <= maxSourceEdge

/** Diagnostic values are mapped to fixed allowlists; raw caller metadata is never copied. */
internal fun buildNexoVideoDiagnosticDetail(
    phase: String,
    source: String,
    errorType: String
): String {
    val safePhase = phase.takeIf {
        it == "retriever_create" ||
            it == "frame_extract" ||
            it == "player_create" ||
            it == "player_prepare" ||
            it == "player_release"
    } ?: "unknown"

    val sourceScheme = Regex("""^([A-Za-z][A-Za-z0-9+.-]{0,15}):""")
        .find(source)
        ?.groupValues
        ?.getOrNull(1)
        ?.lowercase()
        ?.takeIf {
            it == "https" ||
                it == "http" ||
                it == "content" ||
                it == "file" ||
                it == "android.resource"
        }
        ?: "unknown"

    val simpleErrorType = errorType.substringAfterLast('.')
    val safeErrorType = simpleErrorType.takeIf {
        it == "IOException" ||
            it == "IllegalStateException" ||
            it == "IllegalArgumentException" ||
            it == "SecurityException" ||
            it == "RuntimeException"
    } ?: "OtherException"

    return "phase=$safePhase; source_scheme=$sourceScheme; error_type=$safeErrorType"
}

private val nexoVideoThumbnailFailureLock = Any()
private val nexoVideoThumbnailFailureKeys = LinkedHashSet<String>()

private fun recordNexoVideoThumbnailFailure(phase: String, source: String, error: Exception) {
    val detail = buildNexoVideoDiagnosticDetail(phase, source, error.javaClass.simpleName)
    val firstOccurrence = synchronized(nexoVideoThumbnailFailureLock) {
        if (!nexoVideoThumbnailFailureKeys.add(detail)) {
            false
        } else {
            while (nexoVideoThumbnailFailureKeys.size > 32) {
                nexoVideoThumbnailFailureKeys.remove(nexoVideoThumbnailFailureKeys.first())
            }
            true
        }
    }
    if (firstOccurrence) {
        // Poster failure is a breadcrumb only, not a separate Crashlytics issue per media tile.
        NexoDiagnostics.record("video_thumbnail_unavailable", detail)
    }
}

// Profile pages can compose many poster tiles at once. Keep decoded frames in a
// small shared cache and serialize native extraction so each tile cannot create
// another concurrent MediaMetadataRetriever decoder.
private val nexoVideoThumbnailCache =
    object : LruCache<String, Bitmap>(NEXO_VIDEO_THUMBNAIL_CACHE_SIZE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            value.byteCount.coerceAtLeast(1)
    }

private val nexoVideoThumbnailDecodeSemaphore = Semaphore(permits = 1)

/** Drop account-private decoded media when the active account changes. */
internal fun clearNexoVideoThumbnailCache() {
    nexoVideoThumbnailCache.evictAll()
}

/**
 * Extracts a lightweight local poster from a content URI or private signed URL.
 * Retrieval runs off the UI thread, one decoder at a time, and reuses cached frames.
 * Playback remains available when a device or remote server cannot supply a thumbnail.
 */
internal suspend fun loadNexoVideoThumbnail(
    context: Context,
    source: String
): Bitmap? {
    if (source.isBlank()) return null

    val owningAccountSlotId = NexoSupabase.activeAccountSlotId()
    val cacheKey = "$owningAccountSlotId|$source"

    nexoVideoThumbnailCache.get(cacheKey)
        ?.takeUnless { it.isRecycled }
        ?.let { return it }

    return nexoVideoThumbnailDecodeSemaphore.withPermit {
        // Another visible tile may have decoded this same URL while this caller
        // was waiting for the single native-decoder permit.
        nexoVideoThumbnailCache.get(cacheKey)
            ?.takeUnless { it.isRecycled }
            ?.let { return@withPermit it }

        val frame = withContext(Dispatchers.IO) {
            val retriever = try {
                MediaMetadataRetriever()
            } catch (error: Exception) {
                recordNexoVideoThumbnailFailure("retriever_create", source, error)
                return@withContext null
            }

            try {
                currentCoroutineContext().ensureActive()
                val uri = Uri.parse(source)
                when (uri.scheme?.lowercase()) {
                    "content", "android.resource", "file" -> retriever.setDataSource(context, uri)
                    "http", "https" -> retriever.setDataSource(source, emptyMap())
                    else -> return@withContext null
                }
                currentCoroutineContext().ensureActive()

                val sourceWidth = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH
                )?.toIntOrNull()
                val sourceHeight = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT
                )?.toIntOrNull()
                val scaledFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    // Some vendor retrievers return null or throw for scaled extraction
                    // even when ordinary frame extraction is supported.
                    try {
                        retriever.getScaledFrameAtTime(
                            -1L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            NEXO_VIDEO_THUMBNAIL_MAX_EDGE,
                            NEXO_VIDEO_THUMBNAIL_MAX_EDGE
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // A vendor decoder failure may still permit the bounded
                        // full-frame fallback below. Do not swallow cancellation
                        // or fatal VM errors with runCatching/Throwable handling.
                        null
                    }
                } else {
                    null
                }
                val extracted = scaledFrame ?: if (
                    shouldAttemptNexoVideoThumbnailFallback(sourceWidth, sourceHeight)
                ) {
                    // Bound full-resolution fallback decoding to 1080p-class sources to
                    // avoid allocating an unbounded 4K/8K bitmap on older/vendor codecs.
                    retriever.getFrameAtTime(
                        -1L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )?.let(::scaleNexoVideoThumbnail)
                } else {
                    null
                }
                currentCoroutineContext().ensureActive()
                extracted
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                recordNexoVideoThumbnailFailure("frame_extract", source, error)
                null
            } finally {
                runCatching { retriever.release() }
            }
        }

        if (
            frame != null &&
            !frame.isRecycled &&
            NexoSupabase.activeAccountSlotId() == owningAccountSlotId
        ) {
            // Do not allow a decode started under a previous account to repopulate
            // the shared cache after an account switch.
            nexoVideoThumbnailCache.put(cacheKey, frame)
        }
        frame
    }
}

internal fun isNexoVideoPosterVisibleInViewport(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    viewportWidth: Float,
    viewportHeight: Float
): Boolean = viewportWidth > 0f && viewportHeight > 0f &&
    right > 0f && bottom > 0f &&
    left < viewportWidth && top < viewportHeight

internal data class NexoVideoThumbnailSize(
    val width: Int,
    val height: Int
)

internal fun calculateNexoVideoThumbnailSize(
    width: Int,
    height: Int,
    maxEdge: Int = NEXO_VIDEO_THUMBNAIL_MAX_EDGE
): NexoVideoThumbnailSize {
    require(width > 0 && height > 0) { "Video dimensions must be positive." }
    require(maxEdge > 0) { "Thumbnail edge limit must be positive." }
    val longest = maxOf(width, height)
    if (longest <= maxEdge) return NexoVideoThumbnailSize(width, height)
    val ratio = maxEdge.toFloat() / longest
    return NexoVideoThumbnailSize(
        width = (width * ratio).toInt().coerceAtLeast(1),
        height = (height * ratio).toInt().coerceAtLeast(1)
    )
}

private fun scaleNexoVideoThumbnail(source: Bitmap): Bitmap {
    val size = calculateNexoVideoThumbnailSize(source.width, source.height)
    if (size.width == source.width && size.height == source.height) return source
    val scaled = Bitmap.createScaledBitmap(source, size.width, size.height, true)
    if (scaled !== source) source.recycle()
    return scaled
}

@Composable
internal fun NexoVideoPoster(
    source: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    description: String = "Video preview",
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val accountSlotId = NexoSupabase.activeAccountSlotId()
    var thumbnail by remember(source, accountSlotId) { mutableStateOf<Bitmap?>(null) }
    var loading by remember(source, accountSlotId) { mutableStateOf(true) }
    var isVisibleInViewport by remember { mutableStateOf(false) }

    LaunchedEffect(source, accountSlotId, isVisibleInViewport) {
        if (!isVisibleInViewport) {
            // Eager profile layouts keep off-screen composables alive. Drop their
            // local Bitmap reference so only the bounded shared cache retains it.
            thumbnail = null
            loading = false
            return@LaunchedEffect
        }

        loading = true
        try {
            thumbnail = loadNexoVideoThumbnail(context, source)
        } finally {
            loading = false
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                // The profile screen is hosted inside a vertically scrolling
                // parent. Its non-lazy gallery composes off-screen rows too, so
                // only decode a poster while its tile intersects the app viewport.
                val bounds = coordinates.boundsInRoot()
                val viewportWidth = view.width.toFloat()
                val viewportHeight = view.height.toFloat()
                val visible = isNexoVideoPosterVisibleInViewport(
                    left = bounds.left,
                    top = bounds.top,
                    right = bounds.right,
                    bottom = bounds.bottom,
                    viewportWidth = viewportWidth,
                    viewportHeight = viewportHeight
                )
                if (isVisibleInViewport != visible) {
                    isVisibleInViewport = visible
                }
            }
            .clip(RoundedCornerShape(NexoRadii.medium))
            .background(Color(0xFF111827))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        onClickLabel = "Play $description",
                        role = Role.Button,
                        onClick = onClick
                    ).semantics { contentDescription = description }
                } else {
                    Modifier.semantics { contentDescription = description }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        thumbnail?.let { bitmap ->
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = description,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
        } ?: run {
            if (loading) {
                NexoMediaLoadingPlaceholder(
                    modifier = Modifier.fillMaxSize(),
                    description = "Loading $description thumbnail",
                    containerColor = Color(0xFF111827),
                    indicatorColor = Color.White,
                    shape = RoundedCornerShape(NexoRadii.medium)
                )
            }
        }

        Box(
            modifier = Modifier.size(58.dp)
                .background(Color.Black.copy(alpha = 0.58f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(42.dp)
            )
        }
    }
}

/** Displays a real frame thumbnail first, then starts the shared in-app player on tap. */
@Composable
internal fun NexoInlineVideoPreview(
    source: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    description: String = "Video preview"
) {
    var showPlayer by remember(source) { mutableStateOf(false) }
    var retryCount by remember(source) { mutableStateOf(0) }
    var playbackError by remember(source) { mutableStateOf(false) }

    if (!showPlayer) {
        NexoVideoPoster(
            source = source,
            modifier = modifier,
            contentScale = contentScale,
            description = description,
            onClick = {
                playbackError = false
                showPlayer = true
            }
        )
    } else {
        Box(modifier.clip(RoundedCornerShape(NexoRadii.medium)).background(Color.Black)) {
            androidx.compose.runtime.key(retryCount) {
                NexoVideoPlayer(
                    url = source,
                    modifier = Modifier.fillMaxSize(),
                    shouldPlay = true,
                    repeat = false,
                    muted = false,
                    showControls = true,
                    contentScale = contentScale,
                    onFirstFrame = { playbackError = false },
                    onError = { playbackError = true }
                )
            }

            if (playbackError) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(NexoSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NexoInlineError("This video couldn't be played. Check the connection and retry.")
                    TextButtonRetryVideo(onClick = {
                        playbackError = false
                        retryCount++
                    })
                }
            }

            NexoIconActionButton(
                image = Icons.Default.Close,
                contentDescription = "Close video preview",
                onClick = {
                    showPlayer = false
                    playbackError = false
                },
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(NexoSpacing.xxs)
                    .background(Color.Black.copy(alpha = 0.58f), CircleShape),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun TextButtonRetryVideo(onClick: () -> Unit) {
    NexoTextButton(onClick = onClick) { Text("Retry video") }
}

@Composable
internal fun NexoVideoPlayer(
    url: String,
    modifier: Modifier = Modifier,
    shouldPlay: Boolean = true,
    repeat: Boolean = false,
    muted: Boolean = false,
    showControls: Boolean = false,
    contentScale: ContentScale = ContentScale.Fit,
    onFirstFrame: () -> Unit = {},
    onError: () -> Unit = {}
) {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val shouldPlayState by rememberUpdatedState(shouldPlay)
    val onFirstFrameState by rememberUpdatedState(onFirstFrame)
    val onErrorState by rememberUpdatedState(onError)
    var userPaused by remember(url) { mutableStateOf(false) }
    val userPausedState by rememberUpdatedState(userPaused)
    var playerGeneration by remember(url) { mutableIntStateOf(0) }
    var firstFrameRendered by remember(url, playerGeneration) { mutableStateOf(false) }
    var playbackFailed by remember(url, playerGeneration) { mutableStateOf(false) }
    var preparationFailed by remember(url, playerGeneration) { mutableStateOf(false) }
    val playbackFailedState by rememberUpdatedState(playbackFailed)

    // A device may temporarily lack a usable decoder or media resource.
    // Convert construction failure into a retryable player state, not a screen crash.
    val player = remember(url, playerGeneration) {
        try {
            ExoPlayer.Builder(context).build()
        } catch (error: Exception) {
            NexoDiagnostics.record(
                "video_player_initialization_failed",
                buildNexoVideoDiagnosticDetail("player_create", url, error.javaClass.simpleName),
                error
            )
            null
        }
    }

    LaunchedEffect(player, playerGeneration) {
        if (player == null) onErrorState()
    }

    if (player == null) {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.padding(NexoSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NexoInlineError("Video playback could not be initialized.")
                TextButtonRetryVideo(onClick = { playerGeneration++ })
            }
        }
        return
    }

    var playing by remember(url, playerGeneration) { mutableStateOf(false) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var durationMs by remember(url) { mutableLongStateOf(0L) }

    DisposableEffect(player, lifecycleOwner, url) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
                playbackFailed = false
                onFirstFrameState()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                playbackFailed = true
                playing = false
                NexoDiagnostics.record(
                    "video_player_error",
                    "error_code=${error.errorCode}; error_name=${error.errorCodeName.take(64)}; " +
                        "cause_type=${error.cause?.javaClass?.simpleName ?: "none"}",
                    error
                )
                onErrorState()
            }
        }
        player.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> player.pause()
                Lifecycle.Event.ON_RESUME -> {
                    if (shouldPlayState && !userPausedState && !playbackFailedState) player.play()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        try {
            player.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            player.volume = if (muted) 0f else 1f
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = shouldPlay
        } catch (error: Exception) {
            preparationFailed = true
            playbackFailed = true
            onErrorState()
            NexoDiagnostics.record(
                "video_player_prepare_failed",
                buildNexoVideoDiagnosticDetail("player_prepare", url, error.javaClass.simpleName),
                error
            )
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            try {
                player.release()
            } catch (error: Exception) {
                NexoDiagnostics.record(
                    "video_player_release_failed",
                    buildNexoVideoDiagnosticDetail("player_release", url, error.javaClass.simpleName),
                    error
                )
            }
        }
    }

    LaunchedEffect(player, shouldPlay, userPaused, playbackFailed) {
        if (!playbackFailed && shouldPlay && !userPaused) {
            player.play()
        } else {
            player.pause()
        }
    }

    LaunchedEffect(player, muted) {
        player.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(player, repeat) {
        player.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.takeIf { it > 0L } ?: 0L
            playing = player.isPlaying
            delay(250)
        }
    }

    Box(modifier.background(Color.Black)) {
        ContentFrame(
            player = player,
            modifier = Modifier.fillMaxSize(),
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            contentScale = contentScale,
            keepContentOnReset = true,
            shutter = {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (!firstFrameRendered && !playbackFailed && shouldPlay) {
                        NexoInlineProgressIndicator(
                            description = "Preparing video",
                            size = 34.dp
                        )
                    }
                }
            }
        )

        if (preparationFailed) {
            Column(
                modifier = Modifier.align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.82f), RoundedCornerShape(NexoRadii.medium))
                    .padding(NexoSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NexoInlineError("This video couldn't be prepared.")
                TextButtonRetryVideo(onClick = { playerGeneration++ })
            }
        }

        if (showControls && !playbackFailed) {
            IconButton(
                onClick = {
                    when {
                        player.playbackState == Player.STATE_ENDED -> {
                            userPaused = false
                            player.seekTo(0L)
                            player.play()
                        }
                        player.isPlaying || (player.playWhenReady && !userPaused) -> {
                            userPaused = true
                            player.pause()
                        }
                        else -> {
                            userPaused = false
                            player.play()
                        }
                    }
                },
                modifier = Modifier.align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.52f), CircleShape)
            ) {
                Icon(
                    if (playing || (player.playWhenReady && !userPaused)) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing || (player.playWhenReady && !userPaused)) "Pause video" else "Play video",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }
            if (durationMs > 0L) {
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = NexoSpacing.sm, vertical = NexoSpacing.xxs)
                ) {
                    Slider(
                        value = positionMs.coerceIn(0L, durationMs).toFloat(),
                        onValueChange = { positionMs = it.toLong() },
                        onValueChangeFinished = {
                            player.seekTo(positionMs.coerceIn(0L, durationMs))
                        },
                        valueRange = 0f..durationMs.toFloat()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            formatNexoVideoTime(positionMs),
                            color = Color.White,
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            formatNexoVideoTime(durationMs),
                            color = Color.White,
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

internal fun formatNexoVideoTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
