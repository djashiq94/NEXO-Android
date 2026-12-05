package com.nexo.community

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Media gallery for a member's visible post attachments. The RPC applies the
 * profile audience and each post's audience before private media is signed.
 */
@Composable
fun NexoProfileMediaGallery(
    memberUserId: String,
    isOwnProfile: Boolean,
    mediaTypeFilter: String = "all",
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var media by remember(memberUserId) { mutableStateOf(emptyList<NexoPostAttachment>()) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isLoadingMore by remember(memberUserId) { mutableStateOf(false) }
    var hasMore by remember(memberUserId) { mutableStateOf(true) }
    var errorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var retryRefresh by remember(memberUserId) { mutableStateOf(true) }
    var selectedMedia by remember(memberUserId) { mutableStateOf<NexoPostAttachment?>(null) }

    val visibleMedia = remember(media, mediaTypeFilter) {
        when (mediaTypeFilter) {
            "image" -> media.filter { it.mediaType == "image" }
            "video" -> media.filter { it.mediaType == "video" }
            else -> media
        }
    }
    val galleryTitle = when (mediaTypeFilter) {
        "image" -> "Photos"
        "video" -> "Videos"
        else -> "Photos & videos"
    }

    suspend fun loadMedia(refresh: Boolean) {
        if (!refresh && (isLoading || isLoadingMore || !hasMore)) return
        if (refresh) {
            isLoading = true
            isLoadingMore = false
            errorMessage = null
        } else {
            isLoadingMore = true
            errorMessage = null
        }

        retryRefresh = refresh
        try {
            val result = PostsRepository.loadMemberMedia(
                memberUserId = memberUserId,
                limit = 60,
                offset = if (refresh) 0 else media.size
            )
            if (result.isSuccess) {
                val page = result.getOrDefault(emptyList())
                media = if (refresh) page else (media + page).distinctBy { it.attachmentId }
                hasMore = page.size == 60
                errorMessage = null
            } else {
                errorMessage = result.exceptionOrNull()?.message ?: "Media could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errorMessage = error.message?.takeIf { it.isNotBlank() }
                ?: "Media could not be loaded. Please try again."
        } finally {
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(memberUserId) {
        loadMedia(refresh = true)
    }

    fun openMedia(item: NexoPostAttachment) {
        if (item.signedUrl.isNullOrBlank()) {
            errorMessage = "This media is temporarily unavailable."
            return
        }
        if (item.mediaType !in setOf("image", "video")) {
            errorMessage = "This media type is not supported."
            return
        }
        selectedMedia = item
    }

    selectedMedia?.let { selected ->
        NexoMediaViewer(media = selected, onDismiss = { selectedMedia = null })
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    galleryTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isOwnProfile) "Media shared in your posts" else "Media shared in visible posts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            NexoOutlinedActionButton(
                text = "Refresh",
                onClick = { scope.launch { loadMedia(refresh = true) } },
                enabled = !isLoading && !isLoadingMore,
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
            )
        }

        if (isLoading && media.isEmpty()) {
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(12.dp))
                    Text("Loading media…")
                }
            }
        } else if (visibleMedia.isEmpty() && errorMessage == null) {
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        when (mediaTypeFilter) {
                            "image" -> "No photos yet"
                            "video" -> "No videos yet"
                            else -> "No photos or videos yet"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (hasMore && media.isNotEmpty()) {
                            "Load more media to find older ${if (mediaTypeFilter == "video") "videos" else "photos"}."
                        } else {
                            "Media shared in posts visible to this account will appear here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        errorMessage?.let { message ->
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(message, color = MaterialTheme.colorScheme.error)
                    NexoOutlinedActionButton(
                        text = "Try again",
                        onClick = { scope.launch { loadMedia(refresh = retryRefresh) } },
                        enabled = !isLoading && !isLoadingMore
                    )
                }
            }
        }

        visibleMedia.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                rowItems.forEach { item ->
                    Box(
                        modifier = Modifier.weight(1f).aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { openMedia(item) }
                    ) {
                        if (item.mediaType == "image" && !item.signedUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = item.signedUrl,
                                contentDescription = "Photo: ${item.fileName}",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                loading = {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp
                                        )
                                    }
                                },
                                error = {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "Image unavailable",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            )
                        } else {
                            Icon(
                                Icons.Default.PlayCircleOutline,
                                contentDescription = "Play video",
                                modifier = Modifier.align(Alignment.Center).size(40.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.mediaType == "video") {
                            Icon(
                                Icons.Default.PlayCircleOutline,
                                contentDescription = "Video",
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }

        if (hasMore && media.isNotEmpty()) {
            NexoPrimaryButton(
                text = if (isLoadingMore) "Loading…" else "Load more media",
                onClick = { scope.launch { loadMedia(refresh = false) } },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading && !isLoadingMore,
                loading = isLoadingMore
            )
        }
    }
}
