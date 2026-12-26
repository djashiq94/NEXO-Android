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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    modifier: Modifier = Modifier,
    pageSize: Int = 60,
    loadMediaPage: suspend (String, Int, Int) -> Result<List<NexoPostAttachment>> = { userId, limit, offset ->
        PostsRepository.loadMemberMedia(userId, limit, offset)
    }
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var media by remember(memberUserId) { mutableStateOf(emptyList<NexoPostAttachment>()) }
    var nextMediaOffset by remember(memberUserId) { mutableStateOf(0) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isLoadingMore by remember(memberUserId) { mutableStateOf(false) }
    var hasMore by remember(memberUserId) { mutableStateOf(true) }
    var loadErrorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var loadMoreError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var mediaOpenError by remember(memberUserId) { mutableStateOf<String?>(null) }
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
            loadErrorMessage = null
            loadMoreError = null
            mediaOpenError = null
        } else {
            isLoadingMore = true
            loadMoreError = null
        }

        try {
            val offset = if (refresh) 0 else nextMediaOffset
            val result = loadMediaPage(memberUserId, pageSize, offset)
            if (result.isSuccess) {
                val serverPage = result.getOrDefault(emptyList())
                media = appendUniqueNexoItemsByKey(
                    existing = if (refresh) emptyList() else media,
                    incoming = serverPage
                ) { it.attachmentId }
                nextMediaOffset = advanceNexoPageOffset(offset, serverPage.size)
                hasMore = serverPage.size == pageSize
                if (refresh) loadErrorMessage = null else loadMoreError = null
            } else {
                val message = result.exceptionOrNull()?.message ?: "Media could not be loaded."
                if (refresh) loadErrorMessage = message else loadMoreError = message
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "Media could not be loaded. Please try again."
            if (refresh) loadErrorMessage = message else loadMoreError = message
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
            mediaOpenError = "This media is temporarily unavailable."
            return
        }
        if (item.mediaType !in setOf("image", "video")) {
            mediaOpenError = "This media type is not supported."
            return
        }
        mediaOpenError = null
        selectedMedia = item
    }

    selectedMedia?.let { selected ->
        NexoMediaViewer(media = selected, onDismiss = { selectedMedia = null })
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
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
                NexoLoadingState(message = "Loading media…")
            }
        } else if (visibleMedia.isEmpty() && loadErrorMessage == null) {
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

        loadErrorMessage?.let { message ->
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                NexoErrorState(
                    message = message,
                    onRetry = {
                        if (!isLoading && !isLoadingMore) {
                            scope.launch { loadMedia(refresh = true) }
                        }
                    },
                    modifier = Modifier.padding(NexoSpacing.sm)
                )
            }
        }

        mediaOpenError?.let { message ->
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                NexoErrorState(
                    message = message,
                    onRetry = {
                        mediaOpenError = null
                        if (!isLoading && !isLoadingMore) {
                            scope.launch { loadMedia(refresh = true) }
                        }
                    },
                    modifier = Modifier.padding(NexoSpacing.sm)
                )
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
                            .semantics {
                                contentDescription = if (item.mediaType == "video") "Play video" else "Open photo"
                            }
                            .clickable(
                                onClickLabel = if (item.mediaType == "video") "Play video" else "Open photo",
                                role = Role.Button,
                                onClick = { openMedia(item) }
                            )
                    ) {
                        if (item.mediaType == "image" && !item.signedUrl.isNullOrBlank()) {
                            SubcomposeAsyncImage(
                                model = item.signedUrl,
                                contentDescription = "Photo: ${item.fileName}",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                loading = {
                                    NexoMediaLoadingPlaceholder(
                                        modifier = Modifier.fillMaxSize(),
                                        description = "Loading profile photo"
                                    )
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
                        } else if (item.mediaType == "video" && !item.signedUrl.isNullOrBlank()) {
                            NexoVideoPoster(
                                source = item.signedUrl.orEmpty(),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                description = "Video: ${item.fileName}"
                            )
                        } else {
                            Icon(
                                Icons.Default.PlayCircleOutline,
                                contentDescription = when (item.mediaType) {
                                    "image" -> "Photo preview unavailable"
                                    "video" -> "Video preview unavailable"
                                    else -> "Media preview unavailable"
                                },
                                modifier = Modifier.align(Alignment.Center).size(40.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.mediaType == "video" && !item.signedUrl.isNullOrBlank()) {
                            Icon(
                                Icons.Default.PlayCircleOutline,
                                contentDescription = "Video",
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp),
                                tint = Color.White
                            )
                        }
                    }
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f).aspectRatio(1f))
                }
            }
        }

        if (loadMoreError != null && media.isNotEmpty()) {
            NexoSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                NexoErrorState(
                    message = loadMoreError.orEmpty(),
                    onRetry = {
                        if (!isLoading && !isLoadingMore) {
                            scope.launch { loadMedia(refresh = false) }
                        }
                    },
                    modifier = Modifier.padding(NexoSpacing.sm)
                )
            }
        } else if (hasMore && media.isNotEmpty()) {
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
