package com.nexo.community

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
    val mediaUrl = media.signedUrl?.takeIf { it.isNotBlank() } ?: return
    var videoView by remember(media.attachmentId) { mutableStateOf<VideoView?>(null) }
    var videoReady by remember(media.attachmentId) { mutableStateOf(false) }

    DisposableEffect(media.attachmentId) {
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
            when (media.mediaType) {
                "image" -> AsyncImage(
                    model = mediaUrl,
                    contentDescription = media.fileName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )

                "video" -> {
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
                                    videoReady = true
                                    start()
                                }
                                setOnErrorListener { _, _, _ ->
                                    videoReady = true
                                    true
                                }
                                videoView = this
                            }
                        },
                        update = { }
                    )
                    if (!videoReady) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = Color.White
                        )
                    }
                }

                else -> Text(
                    "This media type is not supported.",
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd)
                    .padding(12.dp)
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
