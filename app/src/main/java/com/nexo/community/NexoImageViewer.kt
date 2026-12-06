package com.nexo.community

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

/**
 * Unified immersive viewer for audience-authorized post media.
 * Signed URLs are supplied by the existing privacy-filtered repository/RPC.
 * Images stay in-app and videos use Android's native player and controls.
 */
@Composable
fun NexoMediaViewer(
    media: NexoPostAttachment,
    onDismiss: () -> Unit
) {
    val mediaUrl = media.signedUrl?.takeIf { it.isNotBlank() }
    var videoView by remember(media.attachmentId) { mutableStateOf<VideoView?>(null) }
    var videoReady by remember(media.attachmentId) { mutableStateOf(false) }
    var videoError by remember(media.attachmentId) { mutableStateOf(false) }
    var videoAttempt by remember(media.attachmentId) { mutableStateOf(0) }
    var imageError by remember(media.attachmentId) { mutableStateOf(false) }
    var imageLoading by remember(media.attachmentId) { mutableStateOf(true) }
    var imageAttempt by remember(media.attachmentId) { mutableStateOf(0) }
    var imageScale by remember(media.attachmentId, imageAttempt) { mutableFloatStateOf(1f) }
    var imageOffset by remember(media.attachmentId, imageAttempt) { mutableStateOf(Offset.Zero) }
    val imageTransformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (imageScale * zoomChange).coerceIn(1f, 5f)
        imageScale = nextScale
        imageOffset = if (nextScale <= 1f) Offset.Zero else imageOffset + panChange
    }

    DisposableEffect(media.attachmentId, videoAttempt) {
        onDispose {
            videoView?.stopPlayback()
            videoView = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black)
        ) {
            when {
                mediaUrl == null -> ViewerMessage(
                    message = "This media is temporarily unavailable.",
                    actionLabel = null,
                    onAction = null,
                    modifier = Modifier.align(Alignment.Center)
                )

                media.mediaType == "image" -> {
                    key(imageAttempt) {
                        AsyncImage(
                            model = mediaUrl,
                            contentDescription = media.fileName,
                            modifier = Modifier.fillMaxSize()
                                .graphicsLayer {
                                    scaleX = imageScale
                                    scaleY = imageScale
                                    val maxPanX = size.width * (imageScale - 1f) / 2f
                                    val maxPanY = size.height * (imageScale - 1f) / 2f
                                    translationX = imageOffset.x.coerceIn(-maxPanX, maxPanX)
                                    translationY = imageOffset.y.coerceIn(-maxPanY, maxPanY)
                                }
                                .transformable(imageTransformState),
                            contentScale = ContentScale.Fit,
                            onLoading = {
                                imageLoading = true
                                imageError = false
                            },
                            onSuccess = { imageLoading = false },
                            onError = {
                                imageLoading = false
                                imageError = true
                            }
                        )
                    }
                    if (imageLoading && !imageError) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center).semantics {
                                contentDescription = "Loading image"
                                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                            },
                            color = Color.White
                        )
                    }
                    if (imageError) {
                        ViewerMessage(
                            message = "This image couldn't be loaded. Check your connection and try again.",
                            actionLabel = "Try again",
                            onAction = {
                                imageError = false
                                imageLoading = true
                                imageAttempt += 1
                            },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                media.mediaType == "video" -> {
                    key(videoAttempt) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { context ->
                                VideoView(context).apply {
                                    setBackgroundColor(android.graphics.Color.BLACK)
                                    val controls = MediaController(context)
                                    controls.setAnchorView(this)
                                    setMediaController(controls)
                                    setVideoURI(Uri.parse(mediaUrl))
                                    setOnPreparedListener { player ->
                                        player.isLooping = false
                                        videoError = false
                                        videoReady = true
                                        start()
                                    }
                                    setOnErrorListener { _, _, _ ->
                                        videoReady = true
                                        videoError = true
                                        true
                                    }
                                    videoView = this
                                }
                            },
                            update = { }
                        )
                    }
                    if (!videoReady && !videoError) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center).semantics {
                                contentDescription = "Loading video"
                                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                            },
                            color = Color.White
                        )
                    }
                    if (videoError) {
                        ViewerMessage(
                            message = "This video couldn't be played. Check your connection and try again.",
                            actionLabel = "Try again",
                            onAction = {
                                videoView?.stopPlayback()
                                videoView = null
                                videoReady = false
                                videoError = false
                                videoAttempt += 1
                            },
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }

                else -> ViewerMessage(
                    message = "This media type is not supported.",
                    actionLabel = null,
                    onAction = null,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(NexoSpacing.sm)
                    .background(Color.Black.copy(alpha = 0.6f), MaterialTheme.shapes.extraLarge)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close media viewer",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun ViewerMessage(
    message: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(NexoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        Text(message, color = Color.White)
        if (actionLabel != null && onAction != null) {
            NexoPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}
