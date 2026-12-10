package com.nexo.community

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private data class PreparedProfileAlbumPhoto(
    val file: File,
    val fileName: String,
    val mimeType: String
)

private suspend fun copyProfileAlbumPhotoToCache(
    context: Context,
    uri: Uri
): PreparedProfileAlbumPhoto = withContext(Dispatchers.IO) {
    val mimeType = context.contentResolver.getType(uri)
        ?: error("The selected photo type could not be identified.")
    require(mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) {
        "Albums support JPG, PNG, WebP and GIF photos."
    }
    val displayName = context.contentResolver.query(
        uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
    )?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }?.substringAfterLast('/')?.substringAfterLast('\\')
        ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
        ?.take(140)
        ?.takeIf { it.isNotBlank() } ?: "photo"

    val file = File(context.cacheDir, "profile-album-${UUID.randomUUID()}.tmp")
    try {
        val input = context.contentResolver.openInputStream(uri)
            ?: error("The selected photo could not be opened.")
        input.use { source ->
            FileOutputStream(file).use { output ->
                val buffer = ByteArray(8192)
                var total = 0L
                while (true) {
                    val read = source.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= 25L * 1024L * 1024L) {
                        "Each photo must be 25 MB or smaller."
                    }
                    output.write(buffer, 0, read)
                }
            }
        }
        require(file.length() > 0L) { "The selected photo is empty." }
        PreparedProfileAlbumPhoto(file, displayName, mimeType)
    } catch (cancelled: CancellationException) {
        file.delete()
        throw cancelled
    } catch (e: Exception) {
        file.delete()
        throw e
    }
}

@Composable
fun NexoProfileAlbumsScreen(
    memberUserId: String,
    isOwnProfile: Boolean,
    modifier: Modifier = Modifier,
    loadAlbums: suspend (String) -> Result<List<NexoProfileAlbum>> = { id ->
        ProfileAlbumsRepository.loadAlbums(id)
    },
    loadAlbumItems: suspend (String) -> Result<List<NexoProfileAlbumItem>> = { albumId ->
        ProfileAlbumsRepository.loadItems(albumId)
    }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var albums by remember(memberUserId) { mutableStateOf(emptyList<NexoProfileAlbum>()) }
    var isLoading by remember(memberUserId) { mutableStateOf(false) }
    var isUploading by remember(memberUserId) { mutableStateOf(false) }
    var isWorking by remember(memberUserId) { mutableStateOf(false) }
    var loadErrorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var actionErrorMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var statusMessage by remember(memberUserId) { mutableStateOf<String?>(null) }
    var selectedAlbumId by rememberSaveable(memberUserId) { mutableStateOf<String?>(null) }
    var albumItems by remember(memberUserId) { mutableStateOf(emptyList<NexoProfileAlbumItem>()) }
    var itemsLoading by remember(memberUserId) { mutableStateOf(false) }
    var selectedMedia by remember(memberUserId) { mutableStateOf<NexoPostAttachment?>(null) }
    var showAlbumDialog by remember(memberUserId) { mutableStateOf(false) }
    var editingAlbum by remember(memberUserId) { mutableStateOf<NexoProfileAlbum?>(null) }
    var albumTitle by remember(memberUserId) { mutableStateOf("") }
    var albumDescription by remember(memberUserId) { mutableStateOf("") }
    var albumVisibility by remember(memberUserId) { mutableStateOf("friends") }
    var visibilityMenu by remember(memberUserId) { mutableStateOf(false) }
    var savingAlbum by remember(memberUserId) { mutableStateOf(false) }
    var itemToRemove by remember(memberUserId) { mutableStateOf<NexoProfileAlbumItem?>(null) }
    var confirmDeleteEmptyAlbum by remember(memberUserId) { mutableStateOf(false) }

    suspend fun refreshAlbums() {
        isLoading = true
        loadErrorMessage = null
        try {
            val result = loadAlbums(memberUserId)
            if (result.isSuccess) {
                albums = result.getOrDefault(emptyList())
                loadErrorMessage = null
            } else {
                loadErrorMessage = result.exceptionOrNull()?.message
                    ?: "Albums could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadErrorMessage = error.message?.takeIf { it.isNotBlank() }
                ?: "Albums could not be loaded. Please try again."
        } finally {
            isLoading = false
        }
    }

    suspend fun refreshItems(albumId: String, clearBeforeLoad: Boolean = false) {
        if (clearBeforeLoad) {
            // Do not carry the previous album's private media into the newly
            // selected album while its own authorized item list is loading.
            albumItems = emptyList()
            loadErrorMessage = null
        }
        itemsLoading = true
        try {
            val result = loadAlbumItems(albumId)
            if (result.isSuccess) {
                albumItems = result.getOrDefault(emptyList())
                loadErrorMessage = null
            } else {
                loadErrorMessage = result.exceptionOrNull()?.message
                    ?: "Album photos could not be loaded."
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            loadErrorMessage = error.message?.takeIf { it.isNotBlank() }
                ?: "Album photos could not be loaded. Please try again."
        } finally {
            itemsLoading = false
        }
    }

    suspend fun performAlbumAction(
        fallbackMessage: String,
        action: suspend () -> Result<Boolean>,
        onSuccess: suspend () -> Unit
    ) {
        if (isWorking || isUploading || savingAlbum) return
        isWorking = true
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
            isWorking = false
        }
    }

    LaunchedEffect(memberUserId) { refreshAlbums() }
    LaunchedEffect(selectedAlbumId) {
        val id = selectedAlbumId
        if (id != null) {
            refreshItems(id, clearBeforeLoad = true)
        } else {
            albumItems = emptyList()
            itemsLoading = false
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        val albumId = selectedAlbumId
        if (albumId != null && uris.isNotEmpty()) {
            scope.launch {
                isUploading = true
                actionErrorMessage = null
                statusMessage = null
                try {
                    if (albumItems.size + uris.size > 200) {
                        actionErrorMessage = "An album can contain up to 200 photos. Select fewer photos."
                        return@launch
                    }
                    var uploaded = 0
                    var uploadFailure: String? = null
                    uris.forEachIndexed { index, uri ->
                        var prepared: PreparedProfileAlbumPhoto? = null
                        try {
                            val photo = copyProfileAlbumPhotoToCache(context, uri)
                            prepared = photo
                            val result = ProfileAlbumsRepository.uploadAlbumItem(
                                albumId = albumId,
                                originalFileName = photo.fileName,
                                mimeType = photo.mimeType,
                                file = photo.file,
                                sortOrder = albumItems.size + index
                            )
                            if (result.isSuccess) uploaded++
                            else if (uploadFailure == null) {
                                uploadFailure = result.exceptionOrNull()?.message ?: "A photo could not be uploaded."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            if (uploadFailure == null) {
                                uploadFailure = error.message ?: "A selected photo could not be uploaded."
                            }
                        } finally {
                            prepared?.file?.delete()
                        }
                    }
                    refreshItems(albumId)
                    refreshAlbums()
                    if (uploaded > 0) statusMessage = "$uploaded photo${if (uploaded == 1) "" else "s"} added."
                    if (uploadFailure != null) actionErrorMessage = uploadFailure
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    actionErrorMessage = error.message?.takeIf { it.isNotBlank() }
                        ?: "Selected photos could not be uploaded. Please try again."
                } finally {
                    isUploading = false
                }
            }
        }
    }

    selectedMedia?.let { media ->
        NexoMediaViewer(media = media, onDismiss = { selectedMedia = null })
    }

    val selectedAlbum = albums.firstOrNull { it.albumId == selectedAlbumId }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        if (selectedAlbum == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    NexoHeadingText(
                        "Photo albums",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (isOwnProfile) "Organize photos into albums and choose who can see them."
                        else "Albums shared with you by this member.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isOwnProfile) {
                    NexoPrimaryButton(
                        text = "Create album",
                        onClick = {
                            editingAlbum = null
                            albumTitle = ""
                            albumDescription = ""
                            albumVisibility = "friends"
                            loadErrorMessage = null
                            actionErrorMessage = null
                            showAlbumDialog = true
                        }
                    )
                }
            }

            if (isLoading && albums.isEmpty()) {
                NexoLoadingState(message = "Loading photo albums…")
            }
            if (loadErrorMessage != null) {
                NexoErrorState(
                    message = loadErrorMessage.orEmpty(),
                    onRetry = {
                        if (!isLoading) scope.launch { refreshAlbums() }
                    }
                )
            }
            if (!isLoading && albums.isEmpty() && loadErrorMessage == null) {
                NexoEmptyState(
                    title = "No photo albums yet",
                    message = if (isOwnProfile) "Create an album to organize your photos."
                        else "This member has no albums visible to you.",
                    icon = Icons.Default.AddPhotoAlternate,
                    modifier = Modifier.heightIn(min = 120.dp)
                )
            }

            albums.forEach { album ->
                NexoSurfaceCard(
                    modifier = Modifier.fillMaxWidth().clickable(
                        onClickLabel = "Open album ${album.title}",
                        role = Role.Button
                    ) {
                        selectedAlbumId = album.albumId
                        // Clear the previous selection immediately in this tap
                        // handler, before the new LaunchedEffect starts its RPC.
                        albumItems = emptyList()
                        itemsLoading = true
                        statusMessage = null
                        loadErrorMessage = null
                        actionErrorMessage = null
                    },
                    shape = RoundedCornerShape(NexoRadii.large)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(92.dp).clip(RoundedCornerShape(NexoRadii.medium))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!album.coverSignedUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = album.coverSignedUrl,
                                    contentDescription = album.coverFileName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(32.dp))
                            }
                        }
                        Column(
                            Modifier.weight(1f).padding(start = NexoSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(NexoSpacing.xxs)
                        ) {
                            Text(album.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                            if (album.description.isNotBlank()) {
                                Text(album.description, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "${album.itemCount} photos · ${album.visibility.replace("_", " ")}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NexoIconActionButton(
                    image = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to albums",
                    onClick = {
                        selectedAlbumId = null
                        albumItems = emptyList()
                        itemsLoading = false
                        statusMessage = null
                        loadErrorMessage = null
                        actionErrorMessage = null
                    }
                )
                Column(Modifier.weight(1f)) {
                    NexoHeadingText(
                        selectedAlbum.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${albumItems.size} photos · ${selectedAlbum.visibility.replace("_", " ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isOwnProfile) {
                    NexoTextButton(
                        enabled = !isWorking && !isUploading,
                        onClick = {
                            editingAlbum = selectedAlbum
                            albumTitle = selectedAlbum.title
                            albumDescription = selectedAlbum.description
                            albumVisibility = selectedAlbum.visibility
                            loadErrorMessage = null
                            actionErrorMessage = null
                            showAlbumDialog = true
                        }
                    ) { Text("Edit") }
                }
            }
            if (selectedAlbum.description.isNotBlank()) {
                Text(selectedAlbum.description, style = MaterialTheme.typography.bodyMedium)
            }
            if (isOwnProfile) {
                NexoPrimaryButton(
                    text = if (isUploading) "Uploading photos…" else "Add photos",
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploading,
                    loading = isUploading,
                    leadingIcon = if (isUploading) null else ({ Icon(Icons.Default.AddPhotoAlternate, contentDescription = null) })
                )
            }
            statusMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            actionErrorMessage?.let { message ->
                NexoInlineError(message, modifier = Modifier.fillMaxWidth())
            }
            loadErrorMessage?.let { message ->
                NexoErrorState(
                    message = message,
                    onRetry = {
                        scope.launch {
                            val albumId = selectedAlbumId
                            if (albumId != null) {
                                if (!itemsLoading) refreshItems(albumId)
                            } else if (!isLoading) {
                                refreshAlbums()
                            }
                        }
                    }
                )
            }
            if (itemsLoading && albumItems.isEmpty()) {
                NexoLoadingState(message = "Loading album photos…")
            } else if (!itemsLoading && albumItems.isEmpty() && loadErrorMessage == null) {
                NexoEmptyState(
                    title = "No photos in this album",
                    message = if (isOwnProfile) "Add photos to get started."
                        else "This album has no photos yet.",
                    icon = Icons.Default.AddPhotoAlternate,
                    modifier = Modifier.heightIn(min = 120.dp)
                )
            }

            albumItems.chunked(3).forEachIndexed { rowIndex, rowItems ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    rowItems.forEach { item ->
                        var menuExpanded by remember(item.itemId) { mutableStateOf(false) }
                        Box(
                            Modifier.weight(1f).aspectRatio(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(
                                    onClickLabel = "Open photo ${item.fileName ?: "from album"}",
                                    role = Role.Button
                                ) {
                                    if (!item.signedUrl.isNullOrBlank()) selectedMedia = item.asViewerMedia()
                                }
                        ) {
                            if (!item.signedUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = item.signedUrl,
                                    contentDescription = item.fileName,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.align(Alignment.Center))
                            }
                            if (isOwnProfile) {
                                Box(Modifier.align(Alignment.TopEnd)) {
                                    NexoIconActionButton(
                                        image = Icons.Default.MoreVert,
                                        contentDescription = "Photo options",
                                        onClick = { menuExpanded = true },
                                        enabled = !isWorking && !isUploading
                                    )
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Set as album cover") },
                                            enabled = !isWorking && !isUploading,
                                            onClick = {
                                                menuExpanded = false
                                                scope.launch {
                                                    performAlbumAction(
                                                        fallbackMessage = "Cover photo could not be updated.",
                                                        action = {
                                                            ProfileAlbumsRepository.updateAlbum(
                                                                selectedAlbum.albumId,
                                                                selectedAlbum.title,
                                                                selectedAlbum.description,
                                                                selectedAlbum.visibility,
                                                                item.itemId
                                                            )
                                                        },
                                                        onSuccess = {
                                                            statusMessage = "Album cover updated."
                                                            refreshAlbums()
                                                        }
                                                    )
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Move up") },
                                            enabled = !isWorking && !isUploading &&
                                                albumItems.indexOfFirst { it.itemId == item.itemId } > 0,
                                            onClick = {
                                                menuExpanded = false
                                                scope.launch {
                                                    val list = albumItems.toMutableList()
                                                    val index = list.indexOfFirst { it.itemId == item.itemId }
                                                    if (index > 0) {
                                                        val moved = list.removeAt(index)
                                                        list.add(index - 1, moved)
                                                        performAlbumAction(
                                                            fallbackMessage = "Photo order could not be changed.",
                                                            action = {
                                                                ProfileAlbumsRepository.reorderItems(
                                                                    selectedAlbum.albumId,
                                                                    list.map { it.itemId }
                                                                )
                                                            },
                                                            onSuccess = {
                                                                albumItems = list.mapIndexed { i, value ->
                                                                    value.copy(sortOrder = i)
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Move down") },
                                            enabled = !isWorking && !isUploading &&
                                                albumItems.indexOfFirst { it.itemId == item.itemId } < albumItems.lastIndex,
                                            onClick = {
                                                menuExpanded = false
                                                scope.launch {
                                                    val list = albumItems.toMutableList()
                                                    val index = list.indexOfFirst { it.itemId == item.itemId }
                                                    if (index in 0 until list.lastIndex) {
                                                        val moved = list.removeAt(index)
                                                        list.add(index + 1, moved)
                                                        performAlbumAction(
                                                            fallbackMessage = "Photo order could not be changed.",
                                                            action = {
                                                                ProfileAlbumsRepository.reorderItems(
                                                                    selectedAlbum.albumId,
                                                                    list.map { it.itemId }
                                                                )
                                                            },
                                                            onSuccess = {
                                                                albumItems = list.mapIndexed { i, value ->
                                                                    value.copy(sortOrder = i)
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Remove photo") },
                                            enabled = !isWorking && !isUploading,
                                            onClick = {
                                                menuExpanded = false
                                                itemToRemove = item
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f).aspectRatio(1f)) }
                }
            }
            if (isOwnProfile && selectedAlbum.itemCount == 0L && albumItems.isEmpty()) {
                NexoOutlinedActionButton(
                    text = "Delete empty album",
                    onClick = { confirmDeleteEmptyAlbum = true },
                    enabled = !isWorking && !isUploading,
                    loading = isWorking,
                    contentColor = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (showAlbumDialog) {
        NexoAlertDialog(
            onDismissRequest = { if (!savingAlbum) showAlbumDialog = false },
            title = { Text(if (editingAlbum == null) "Create photo album" else "Edit photo album") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    NexoOutlinedTextField(
                        value = albumTitle,
                        onValueChange = { albumTitle = it.take(80) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Album title") },
                        singleLine = true,
                        enabled = !savingAlbum
                    )
                    NexoOutlinedTextField(
                        value = albumDescription,
                        onValueChange = { albumDescription = it.take(500) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Description (optional)") },
                        minLines = 2,
                        maxLines = 4,
                        enabled = !savingAlbum
                    )
                    Box {
                        NexoOutlinedActionButton(
                            text = "Audience: " + when (albumVisibility) {
                                "public" -> "Public"
                                "followers" -> "Followers"
                                "only_me" -> "Only me"
                                else -> "Friends"
                            },
                            onClick = { visibilityMenu = true },
                            enabled = !savingAlbum
                        )
                        DropdownMenu(expanded = visibilityMenu, onDismissRequest = { visibilityMenu = false }) {
                            listOf(
                                "public" to "Public",
                                "friends" to "Friends",
                                "followers" to "Followers",
                                "only_me" to "Only me"
                            ).forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.second) },
                                    onClick = { albumVisibility = option.first; visibilityMenu = false }
                                )
                            }
                        }
                    }
                    Text(
                        "Album visibility is limited by your overall profile privacy. A public album cannot override a friends-only or only-me profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    actionErrorMessage?.let {
                        NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                NexoTextButton(
                    enabled = !savingAlbum && albumTitle.trim().isNotEmpty(),
                    onClick = {
                        scope.launch {
                            if (savingAlbum) return@launch
                            savingAlbum = true
                            try {
                                val old = editingAlbum
                                val result = if (old == null) {
                                    ProfileAlbumsRepository.createAlbum(albumTitle, albumDescription, albumVisibility)
                                } else {
                                    ProfileAlbumsRepository.updateAlbum(
                                        old.albumId, albumTitle, albumDescription, albumVisibility, old.coverItemId
                                    ).map { old.albumId }
                                }
                                if (result.isSuccess) {
                                    showAlbumDialog = false
                                    refreshAlbums()
                                    val id = result.getOrNull()
                                    if (old == null && id != null) selectedAlbumId = id
                                    statusMessage = if (old == null) "Album created." else "Album updated."
                                } else {
                                    actionErrorMessage = result.exceptionOrNull()?.message ?: "Album could not be saved."
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                actionErrorMessage = error.message?.takeIf { it.isNotBlank() }
                                    ?: "Album could not be saved. Please try again."
                            } finally {
                                savingAlbum = false
                            }
                        }
                    }
                ) {
                    if (savingAlbum) NexoInlineProgressIndicator(description = if (editingAlbum == null) "Creating photo album" else "Saving photo album", size = 16.dp)
                    else Text(if (editingAlbum == null) "Create" else "Save")
                }
            },
            dismissButton = {
                NexoTextButton(onClick = { showAlbumDialog = false }, enabled = !savingAlbum) { Text("Cancel") }
            }
        )
    }

    itemToRemove?.let { item ->
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!isWorking && !isUploading) itemToRemove = null },
            title = "Delete photo from album?",
            message = "This permanently deletes the selected private album photo file. This action cannot be undone.",
            confirmLabel = "Delete photo",
            dismissLabel = "Cancel",
            destructive = true,
            loading = isWorking,
            onConfirm = {
                if (!isWorking && !isUploading) {
                    scope.launch {
                        performAlbumAction(
                            fallbackMessage = "Photo could not be removed.",
                            action = { ProfileAlbumsRepository.removeAlbumItem(item) },
                            onSuccess = {
                                statusMessage = "Photo removed."
                                val albumId = selectedAlbumId
                                if (albumId != null) {
                                    refreshItems(albumId)
                                    refreshAlbums()
                                }
                            }
                        )
                        itemToRemove = null
                    }
                }
            }
        )
    }

    if (confirmDeleteEmptyAlbum) {
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!isWorking && !isUploading) confirmDeleteEmptyAlbum = false },
            title = "Delete empty album?",
            message = "This album contains no photos. The album itself will be deleted.",
            confirmLabel = "Delete album",
            dismissLabel = "Cancel",
            destructive = true,
            loading = isWorking,
            onConfirm = {
                val albumId = selectedAlbumId
                if (!isWorking && !isUploading && albumId != null) {
                    scope.launch {
                        performAlbumAction(
                            fallbackMessage = "Album could not be deleted.",
                            action = { ProfileAlbumsRepository.deleteEmptyAlbum(albumId) },
                            onSuccess = {
                                confirmDeleteEmptyAlbum = false
                                selectedAlbumId = null
                                refreshAlbums()
                            }
                        )
                        confirmDeleteEmptyAlbum = false
                    }
                }
            }
        )
    }
}
