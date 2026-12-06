package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NexoProfileFeaturedSection(
    memberUserId: String,
    isOwnProfile: Boolean,
    modifier: Modifier = Modifier,
    loadFeaturedItems: suspend (String) -> Result<List<NexoFeaturedContent>> = { id ->
        ProfileFeaturedRepository.loadFeatured(id)
    },
    loadCandidateItems: suspend () -> Result<List<NexoFeaturedContent>> = {
        ProfileFeaturedRepository.loadCandidates()
    },
    addFeaturedItem: suspend (String, String) -> Result<Boolean> = { itemType, sourceId ->
        ProfileFeaturedRepository.add(itemType, sourceId)
    },
    removeFeaturedItem: suspend (String) -> Result<Boolean> = { featuredId ->
        ProfileFeaturedRepository.remove(featuredId)
    },
    reorderFeaturedItems: suspend (List<String>) -> Result<Boolean> = { featuredIds ->
        ProfileFeaturedRepository.reorder(featuredIds)
    }
) {
    val scope = rememberCoroutineScope()
    var featuredItems by remember(memberUserId) { mutableStateOf(emptyList<NexoFeaturedContent>()) }
    var candidates by remember(memberUserId) { mutableStateOf(emptyList<NexoFeaturedContent>()) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isManaging by remember(memberUserId) { mutableStateOf(false) }
    var isLoadingCandidates by remember(memberUserId) { mutableStateOf(false) }
    var candidateLoadError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var featuredLoadError by remember(memberUserId) { mutableStateOf<String?>(null) }
    var actionErrorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var isActionWorking by remember(memberUserId) { mutableStateOf(false) }
    var selectedMedia by remember(memberUserId) { mutableStateOf<NexoPostAttachment?>(null) }
    var selectedPost by remember(memberUserId) { mutableStateOf<NexoFeaturedContent?>(null) }

    suspend fun refreshFeatured() {
        isLoading = true
        try {
            val result = loadFeaturedItems(memberUserId)
            if (result.isSuccess) {
                featuredItems = result.getOrDefault(emptyList())
                featuredLoadError = null
            } else {
                featuredLoadError = result.exceptionOrNull()?.message
                    ?: "Featured items could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            featuredLoadError = error.message?.takeIf { it.isNotBlank() }
                ?: "Featured items could not be loaded."
        } finally {
            isLoading = false
        }
    }

    suspend fun refreshCandidates() {
        if (isLoadingCandidates) return
        isLoadingCandidates = true
        candidateLoadError = null
        try {
            val result = loadCandidateItems()
            if (result.isSuccess) {
                candidates = result.getOrDefault(emptyList())
            } else {
                candidateLoadError = result.exceptionOrNull()?.message
                    ?.takeIf { it.isNotBlank() }
                    ?: "Featured choices could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            candidateLoadError = error.message?.takeIf { it.isNotBlank() }
                ?: "Featured choices could not be loaded."
        } finally {
            isLoadingCandidates = false
        }
    }

    suspend fun performFeaturedMutation(
        fallbackMessage: String,
        action: suspend () -> Result<Boolean>,
        onSuccess: suspend () -> Unit
    ) {
        if (isActionWorking) return
        isActionWorking = true
        actionErrorMessage = null
        try {
            val result = action()
            if (result.isSuccess && result.getOrDefault(false)) {
                onSuccess()
            } else {
                actionErrorMessage = result.exceptionOrNull()?.message ?: fallbackMessage
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            actionErrorMessage = error.message?.takeIf { it.isNotBlank() } ?: fallbackMessage
        } finally {
            isActionWorking = false
        }
    }

    LaunchedEffect(memberUserId) { refreshFeatured() }

    selectedMedia?.let { media ->
        NexoMediaViewer(media = media, onDismiss = { selectedMedia = null })
    }

    selectedPost?.let { post ->
        AlertDialog(
            onDismissRequest = { selectedPost = null },
            title = { Text("Featured post") },
            text = { Text(post.summary.orEmpty().ifBlank { "This post has no text." }) },
            confirmButton = {
                NexoTextButton(onClick = { selectedPost = null }) { Text("Close") }
            }
        )
    }

    if (!isOwnProfile && featuredItems.isEmpty() && !isLoading && featuredLoadError == null) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Featured", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (isOwnProfile) "Your selected posts, photos and albums."
                    else "A few highlights selected by this member.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isOwnProfile) {
                NexoTextButton(
                    enabled = !isLoading && !isActionWorking && !isLoadingCandidates,
                    onClick = {
                        isManaging = true
                        actionErrorMessage = null
                        scope.launch { refreshCandidates() }
                    }
                ) { Text("Edit") }
            }
        }

        if (isLoading && featuredItems.isEmpty()) {
            NexoLoadingState(message = "Loading featured items…")
        } else if (featuredItems.isEmpty() && !isLoading && featuredLoadError == null) {
            NexoSurfaceCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(NexoSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No featured items yet", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Choose up to six of your own posts, photos or albums to highlight here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isOwnProfile) {
                        NexoOutlinedActionButton(
                            text = "Add featured items",
                            enabled = !isLoading && !isActionWorking && !isLoadingCandidates,
                            onClick = {
                                isManaging = true
                                actionErrorMessage = null
                                scope.launch { refreshCandidates() }
                            }
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                featuredItems.forEach { item ->
                    NexoSurfaceCard(
                        modifier = Modifier.width(164.dp).height(198.dp).clickable(
                            onClickLabel = "Open featured ${item.title}",
                            role = Role.Button
                        ) {
                            when (item.itemType) {
                                "photo", "album" -> selectedMedia = item.asViewerMedia()
                                "post" -> selectedPost = item
                            }
                        },
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Column(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.fillMaxWidth().height(112.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!item.mediaUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.mediaUrl,
                                        contentDescription = item.fileName ?: item.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(34.dp))
                                }
                            }
                            Column(
                                Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)
                            ) {
                                Text(
                                    when (item.itemType) {
                                        "album" -> "Album"
                                        "photo" -> "Photo"
                                        else -> "Post"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    item.title.ifBlank { "Featured item" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text(
                                    item.summary.orEmpty().ifBlank { "Tap to view" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }
        }

        featuredLoadError?.let { message ->
            NexoErrorState(
                message = message,
                onRetry = {
                    if (!isLoading && !isActionWorking) {
                        scope.launch { refreshFeatured() }
                    }
                }
            )
        }
        actionErrorMessage?.takeIf { !isManaging }?.let { message ->
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (isManaging) {
        AlertDialog(
            onDismissRequest = { if (!isActionWorking) isManaging = false },
            title = { Text("Manage Featured") },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    Text("Featured now (${featuredItems.size}/6)", fontWeight = FontWeight.SemiBold)
                    if (featuredItems.isEmpty()) {
                        Text("Nothing featured yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    featuredItems.forEachIndexed { index, item ->
                        NexoSurfaceCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth().padding(9.dp), verticalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)) {
                                Text(
                                    "${item.itemType.replaceFirstChar { it.uppercase() }} · ${item.title}",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)) {
                                    NexoTextButton(
                                        enabled = index > 0 && !isActionWorking,
                                        onClick = {
                                            scope.launch {
                                                val ordered = featuredItems.toMutableList()
                                                val moved = ordered.removeAt(index)
                                                ordered.add(index - 1, moved)
                                                val ids = ordered.mapNotNull { it.featuredId }
                                                performFeaturedMutation(
                                                    fallbackMessage = "Featured order could not be changed.",
                                                    action = { reorderFeaturedItems(ids) },
                                                    onSuccess = {
                                                        featuredItems = ordered.mapIndexed { i, value ->
                                                            value.copy(sortOrder = i)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    ) { Text("Move up") }
                                    NexoTextButton(
                                        enabled = index < featuredItems.lastIndex && !isActionWorking,
                                        onClick = {
                                            scope.launch {
                                                val ordered = featuredItems.toMutableList()
                                                val moved = ordered.removeAt(index)
                                                ordered.add(index + 1, moved)
                                                val ids = ordered.mapNotNull { it.featuredId }
                                                performFeaturedMutation(
                                                    fallbackMessage = "Featured order could not be changed.",
                                                    action = { ProfileFeaturedRepository.reorder(ids) },
                                                    onSuccess = {
                                                        featuredItems = ordered.mapIndexed { i, value ->
                                                            value.copy(sortOrder = i)
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    ) { Text("Move down") }
                                    NexoTextButton(enabled = !isActionWorking, onClick = {
                                        scope.launch {
                                            val id = item.featuredId
                                            if (id != null) {
                                                performFeaturedMutation(
                                                    fallbackMessage = "Featured item could not be removed.",
                                                    action = { removeFeaturedItem(id) },
                                                    onSuccess = {
                                                        refreshFeatured()
                                                        refreshCandidates()
                                                    }
                                                )
                                            }
                                        }
                                    }) { Text("Remove") }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Add from your content", fontWeight = FontWeight.SemiBold)
                    when {
                        isLoadingCandidates -> NexoLoadingState(
                            message = "Loading eligible content…",
                            modifier = Modifier.height(72.dp)
                        )
                        candidateLoadError != null -> NexoErrorState(
                            message = candidateLoadError ?: "Featured choices could not be loaded.",
                            onRetry = { scope.launch { refreshCandidates() } }
                        )
                        candidates.isEmpty() -> {
                            Text(
                                "No more eligible posts, photos or albums are available.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            candidates.forEach { candidate ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(NexoSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!candidate.mediaUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = candidate.mediaUrl,
                                        contentDescription = candidate.fileName ?: candidate.title,
                                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(8.dp)),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        Modifier.size(46.dp).clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.AddPhotoAlternate, contentDescription = null)
                                    }
                                }
                                Column(Modifier.weight(1f).padding(horizontal = NexoSpacing.xs)) {
                                    Text(candidate.title.ifBlank { candidate.itemType }, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(
                                        "${candidate.itemType.replaceFirstChar { it.uppercase() }} · ${candidate.summary.orEmpty()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                                NexoTextButton(
                                    enabled = featuredItems.size < 6 && !isActionWorking,
                                    onClick = {
                                        scope.launch {
                                            performFeaturedMutation(
                                                fallbackMessage = "This item could not be featured.",
                                                action = { addFeaturedItem(candidate.itemType, candidate.sourceId) },
                                                onSuccess = {
                                                    refreshFeatured()
                                                    refreshCandidates()
                                                }
                                            )
                                        }
                                    }
                                ) { Text("Add") }
                            }
                        }
                    }
                    }
                    if (featuredItems.size >= 6) {
                        Text("You have reached the six-item limit.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    actionErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { isManaging = false }, enabled = !isActionWorking) { Text("Done") }
            }
        )
    }
}
