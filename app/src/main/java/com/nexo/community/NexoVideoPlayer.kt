package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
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
    onError: (PlaybackException) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val shouldPlayState by rememberUpdatedState(shouldPlay)
    val onFirstFrameState by rememberUpdatedState(onFirstFrame)
    val onErrorState by rememberUpdatedState(onError)

    val player = remember(url) {
        ExoPlayer.Builder(context)
            .build()
            .apply {
                repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                volume = if (muted) 0f else 1f
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                playWhenReady = shouldPlay
            }
    }

    var firstFrameRendered by remember(url) { mutableStateOf(false) }
    var playbackFailed by remember(url) { mutableStateOf(false) }
    var playing by remember(url) { mutableStateOf(false) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var durationMs by remember(url) { mutableLongStateOf(0L) }

    DisposableEffect(player, lifecycleOwner) {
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
                onErrorState(error)
            }
        }
        player.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> player.pause()
                Lifecycle.Event.ON_RESUME -> {
                    if (shouldPlayState && !playbackFailed) player.play()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, shouldPlay) {
        if (!playbackFailed) {
            if (shouldPlay) player.play() else player.pause()
        }
    }

    LaunchedEffect(player, muted) {
        player.volume = if (muted) 0f else 1f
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
        // TextureView is intentional here: it composes within the Compose layer
        // instead of relying on a legacy VideoView/SurfaceView overlay window.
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

        if (showControls && !playbackFailed) {
            if (!firstFrameRendered && !shouldPlay) {
                IconButton(
                    onClick = {
                        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                        player.play()
                    },
                    modifier = Modifier.align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.52f), androidx.compose.foundation.shape.CircleShape)
                ) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "Play video preview",
                        tint = Color.White,
                        modifier = Modifier.size(42.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        if (player.isPlaying) {
                            player.pause()
                        } else {
                            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                            player.play()
                        }
                    },
                    modifier = Modifier.align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.52f), androidx.compose.foundation.shape.CircleShape)
                ) {
                    Icon(
                        if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playing) "Pause video" else "Play video",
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
                            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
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
}

internal fun formatNexoVideoTime(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
