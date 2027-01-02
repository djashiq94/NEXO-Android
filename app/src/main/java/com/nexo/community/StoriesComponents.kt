package com.nexo.community

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.CancellationException
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Accessible story position and navigation controls. The final forward action
 * closes the viewer and is labelled accordingly for screen-reader users.
 */
@Composable
internal fun NexoStoryViewerNavigation(
    currentIndex: Int,
    storyCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (storyCount <= 0) return
    val safeIndex = currentIndex.coerceIn(0, storyCount - 1)
    val canMoveNext = safeIndex < storyCount - 1

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexoIconActionButton(
            image = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Previous story",
            onClick = onPrevious,
            enabled = safeIndex > 0
        )
        Text(
            "${safeIndex + 1} of $storyCount",
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = "Story ${safeIndex + 1} of $storyCount"
                },
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        NexoIconActionButton(
            image = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = if (canMoveNext) "Next story" else "Close story viewer",
            onClick = {
                if (canMoveNext) onNext() else onDismiss()
            }
        )
    }
}

data class NexoStoryVideoEdits(
    val durationMs: Long,
    val startMs: Long,
    val endMs: Long,
    val cropMode: String = "original",
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val rotationDegrees: Int = 0,
    val filter: String = "original",
    val brightness: Float = 0f,
    val contrast: Float = 0f
)

internal fun buildNexoStoryVideoEdits(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    cropMode: String = "original",
    sourceWidth: Int = 0,
    sourceHeight: Int = 0,
    rotationDegrees: Int = 0,
    filter: String = "original",
    brightness: Float = 0f,
    contrast: Float = 0f
): NexoStoryVideoEdits? {
    require(isNexoSupportedVideoFilter(filter)) {
        "Choose a supported Story video effect."
    }
    require(brightness.isFinite() && brightness in -1f..1f) {
        "Choose a valid Story video brightness."
    }
    require(contrast.isFinite() && contrast in -1f..1f) {
        "Choose a valid Story video contrast."
    }
    val range = validateNexoReelTrimRange(durationMs, startMs, endMs)
    val crop = buildNexoStoryVideoCrop(sourceWidth, sourceHeight, rotationDegrees, cropMode)
    return if (
        isNexoReelTrimRequired(durationMs, range) || crop != null ||
        filter != "original" || brightness != 0f || contrast != 0f
    ) {
        NexoStoryVideoEdits(
            durationMs, range.startMs, range.endMs,
            cropMode, sourceWidth, sourceHeight, rotationDegrees, filter, brightness, contrast
        )
    } else {
        null
    }
}

@Composable
fun NexoStoriesStrip(
    stories: List<NexoStoryRow>,
    currentUserId: String?,
    loading: Boolean,
    onCreateStory: () -> Unit,
    onOpenStories: (List<NexoStoryRow>) -> Unit,
    currentUserPhotoPath: String? = null,
    authorPhotoMap: Map<String, String?> = emptyMap()
) {
    val grouped = stories
        .groupBy { it.userId }
        .mapValues { (_, rows) -> rows.sortedByDescending { it.createdAt } }
    val ordered = grouped.entries.sortedWith(
        compareBy<Map.Entry<String, List<NexoStoryRow>>> {
            if (it.key == currentUserId) 0 else 1
        }.thenByDescending { it.value.firstOrNull()?.createdAt.orEmpty() }
    )
    val resolvedMyPhoto = rememberResolvedProfilePhotoUrl(currentUserId, currentUserPhotoPath)
    val fbBlue = Color(0xFF1877F2)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        if (loading && stories.isEmpty()) {
            NexoLoadingState(
                message = "Loading stories…",
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
            )
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                item(key = "add-story") {
                    Surface(
                        modifier = Modifier
                            .width(112.dp)
                            .height(194.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                onClickLabel = "Create a story",
                                role = Role.Button,
                                onClick = onCreateStory
                            ),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        shadowElevation = 1.dp
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.68f)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF1D4ED8), Color(0xFF7C3AED), Color(0xFFEC4899))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!resolvedMyPhoto.isNullOrBlank()) {
                                        AsyncImage(
                                            model = resolvedMyPhoto,
                                            contentDescription = "Your photo",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.32f)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(top = 14.dp, bottom = 6.dp, start = 6.dp, end = 6.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Text(
                                        text = "Create story",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                            // Iconic overlapping centered blue + badge
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 42.dp)
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(3.5.dp)
                                    .clip(CircleShape)
                                    .background(fbBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Create story",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                items(ordered, key = { it.key }) { entry ->
                    val rows = entry.value
                    val latest = rows.first()
                    val ownerName = listOfNotNull(
                        latest.firstName?.takeIf { it.isNotBlank() },
                        latest.lastName?.takeIf { it.isNotBlank() }
                    ).joinToString(" ").ifBlank { latest.username ?: "NEXO member" }
                    val initials = computeAvatarInitials(ownerName)
                    val allViewed = rows.all { it.viewedByMe }
                    val authorRawPhoto = if (entry.key == currentUserId) {
                        currentUserPhotoPath
                    } else {
                        authorPhotoMap[entry.key]
                    }
                    var previewUrl by remember(latest.storyId) { mutableStateOf<String?>(null) }

                    LaunchedEffect(latest.storyId, latest.mediaPath) {
                        previewUrl = null
                        val path = latest.mediaPath?.takeIf { it.isNotBlank() }
                        if (path != null && latest.storyType in setOf("image", "video")) {
                            previewUrl = try {
                                StoriesRepository.getSignedMediaUrl(path)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(112.dp)
                            .height(194.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1E3A8A),
                                        Color(0xFF7C3AED),
                                        Color(0xFFDB2777)
                                    )
                                )
                            )
                            .clickable(
                                onClickLabel = "Open $ownerName's story",
                                role = Role.Button
                            ) { onOpenStories(rows) }
                    ) {
                        if (latest.storyType == "image" && !previewUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = previewUrl,
                                contentDescription = "$ownerName story preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else if (latest.storyType == "video" && !previewUrl.isNullOrBlank()) {
                            NexoVideoPoster(
                                source = previewUrl.orEmpty(),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                description = "$ownerName video story preview"
                            )
                        } else if (latest.storyType == "text" && latest.caption.isNotBlank()) {
                            Text(
                                latest.caption,
                                modifier = Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 10.dp, vertical = 28.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 5,
                                textAlign = TextAlign.Center
                            )
                        } else if (latest.storyType == "video") {
                            Icon(
                                Icons.Default.PlayCircleOutline,
                                contentDescription = "Video story",
                                tint = Color.White,
                                modifier = Modifier.align(Alignment.Center).size(38.dp)
                            )
                        } else if (latest.storyType == "post_share") {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    contentDescription = "Shared post story",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    "Shared post",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else {
                            Text(
                                initials,
                                modifier = Modifier.align(Alignment.Center),
                                color = Color.White.copy(alpha = .92f),
                                style = NexoTypographyTokens.storyAvatarInitials
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = .80f))
                                    )
                                )
                        )

                        // Top-left blue-ringed circular author avatar
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (allViewed) Color.White.copy(alpha = 0.72f) else fbBlue)
                                .padding(2.5.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            NexoMessengerMemberAvatar(
                                userId = entry.key,
                                displayName = ownerName,
                                rawPhotoPath = authorRawPhoto,
                                size = 35.dp,
                                isGroup = false,
                                presenceStatus = null
                            )
                        }

                        Text(
                            if (entry.key == currentUserId) "Your story" else ownerName,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 9.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun NexoStoryOverlayEditor(
    mediaUri: Uri,
    overlayText: String,
    onOverlayTextChange: (String) -> Unit,
    selectedSticker: String?,
    onStickerChange: (String?) -> Unit,
    rotationDegrees: Int,
    onRotate: () -> Unit,
    cropMode: String,
    onCropModeChange: (String) -> Unit,
    photoFilter: String,
    onPhotoFilterChange: (String) -> Unit
) {
    val overlayContent = buildNexoStoryOverlayContent(overlayText, selectedSticker)
    Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
        Text("Photo text overlay", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        NexoOutlinedTextField(
            value = overlayText,
            onValueChange = { onOverlayTextChange(it.take(160)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Overlay text") },
            placeholder = { Text("Add words to your photo…") },
            singleLine = false,
            maxLines = 3,
            supportingText = { Text("${overlayText.length}/160") }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sticker", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            NexoTextButton(onClick = onRotate) {
                Text("Rotate 90° · $rotationDegrees°")
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
            item {
                FilterChip(
                    selected = selectedSticker == null,
                    onClick = { onStickerChange(null) },
                    label = { Text("None") }
                )
            }
            items(listOf("✨", "🎉", "❤️", "🌈", "🔥", "😂")) { sticker ->
                FilterChip(
                    selected = selectedSticker == sticker,
                    onClick = { onStickerChange(if (selectedSticker == sticker) null else sticker) },
                    label = { Text(sticker) }
                )
            }
        }
        Text("Crop", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
            listOf(
                "original" to "Original",
                "square" to "Square",
                "portrait" to "Portrait 9:16",
                "landscape" to "Landscape 16:9"
            ).forEach { (value, label) ->
                item {
                    FilterChip(
                        selected = cropMode == value,
                        onClick = { onCropModeChange(value) },
                        label = { Text(label) }
                    )
                }
            }
        }
        Text("Photo effects", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
            listOf(
                "original" to "Original",
                "monochrome" to "Monochrome",
                "invert" to "Invert"
            ).forEach { (value, label) ->
                item {
                    FilterChip(
                        selected = photoFilter == value,
                        onClick = { onPhotoFilterChange(value) },
                        label = { Text(label) }
                    )
                }
            }
        }
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            val cropRatio = nexoStoryCropAspectRatio(cropMode)
            val previewWidth = if (cropRatio == null) maxWidth else minOf(maxWidth, 160.dp * cropRatio)
            val previewHeight = if (cropRatio == null) 160.dp else previewWidth / cropRatio
            Box(
                modifier = Modifier.width(previewWidth).height(previewHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF182033))
                    .semantics {
                        contentDescription = "Story photo preview, $cropMode crop, rotated $rotationDegrees degrees"
                    }
            ) {
                AsyncImage(
                    model = mediaUri,
                    contentDescription = "Story photo",
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        rotationZ = rotationDegrees.toFloat()
                    },
                    contentScale = ContentScale.Crop
                )
                if (overlayContent != null) {
                    Text(
                        text = overlayContent,
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(NexoSpacing.sm)
                            .clip(RoundedCornerShape(NexoRadii.medium))
                            .background(Color.Black.copy(alpha = 0.64f))
                            .padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.sm),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 3
                    )
                }
            }
        }
        Text(
            "Your photo edits are saved into the uploaded copy. The original picker image is not changed.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun NexoStoryCreateDialog(
    onDismiss: () -> Unit,
    onSubmit: suspend (Uri?, String, String, NexoStoryPhotoEdits?, NexoStoryVideoEdits?) -> Unit,
    friends: List<NexoCustomFriendAudienceMember> = emptyList(),
    defaultVisibility: String = "friends",
    onSubmitCustom: (suspend (Uri?, String, Set<String>, NexoStoryPhotoEdits?, NexoStoryVideoEdits?) -> Unit)? = null
) {
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var selectedMedia by remember { mutableStateOf<Uri?>(null) }
    var overlayText by remember { mutableStateOf("") }
    var selectedSticker by remember { mutableStateOf<String?>(null) }
    var rotationDegrees by remember { mutableIntStateOf(0) }
    var cropMode by remember { mutableStateOf("original") }
    var photoFilter by remember { mutableStateOf("original") }
    var visibility by remember(defaultVisibility) { mutableStateOf(defaultVisibility) }
    var customAudienceUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var audienceExpanded by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var videoInfo by remember { mutableStateOf<NexoReelSourceInfo?>(null) }
    var inspectingVideo by remember { mutableStateOf(false) }
    var videoTrimStartMs by remember { mutableLongStateOf(0L) }
    var videoTrimEndMs by remember { mutableLongStateOf(0L) }
    var videoCropMode by remember { mutableStateOf("original") }
    var videoFilter by remember { mutableStateOf("original") }
    var videoBrightness by remember { mutableFloatStateOf(0f) }
    var videoContrast by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        selectedMedia = uri
        videoInfo = null
        videoTrimStartMs = 0L
        videoTrimEndMs = 0L
        videoCropMode = "original"
        videoFilter = "original"
        videoBrightness = 0f
        videoContrast = 0f
        val mimeType = uri?.let { runCatching { context.contentResolver.getType(it)?.lowercase() }.getOrNull() }
        val isImage = mimeType?.startsWith("image/") == true
        if (!isImage) {
            overlayText = ""
            selectedSticker = null
            rotationDegrees = 0
            cropMode = "original"
            photoFilter = "original"
        }
        error = null
        if (uri != null && mimeType == "video/mp4") {
            inspectingVideo = true
            scope.launch {
                try {
                    val info = withContext(Dispatchers.IO) {
                        inspectNexoReelSource(context, uri)
                    }
                    if (selectedMedia == uri) {
                        videoInfo = info
                        videoTrimEndMs = info.durationMs
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    if (selectedMedia == uri) {
                        error = exception.message ?: "The selected video could not be inspected."
                    }
                } finally {
                    if (selectedMedia == uri) inspectingVideo = false
                }
            }
        } else {
            inspectingVideo = false
        }
    }

    NexoAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Create a story") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NexoOutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Caption or text") },
                    placeholder = { Text("Share a moment…") },
                    minLines = 2,
                    maxLines = 5,
                    enabled = !saving,
                    supportingText = { Text("${caption.length}/1000") }
                )
                NexoOutlinedActionButton(
                    text = if (selectedMedia == null) "Add photo or video" else "Change photo or video",
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                        )
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Image, contentDescription = null) }
                )
                selectedMedia?.let { uri ->
                    val selectedMimeType = runCatching { context.contentResolver.getType(uri)?.lowercase() }
                        .getOrNull()
                    if (selectedMimeType?.startsWith("image/") == true) {
                        NexoStoryOverlayEditor(
                            mediaUri = uri,
                            overlayText = overlayText,
                            onOverlayTextChange = { overlayText = it },
                            selectedSticker = selectedSticker,
                            onStickerChange = { selectedSticker = it },
                            rotationDegrees = rotationDegrees,
                            onRotate = { rotationDegrees = (rotationDegrees + 90) % 360 },
                            cropMode = cropMode,
                            onCropModeChange = { cropMode = it },
                            photoFilter = photoFilter,
                            onPhotoFilterChange = { photoFilter = it }
                        )
                    } else if (selectedMimeType == "video/mp4") {
                        when {
                            inspectingVideo -> NexoLoadingState(
                                message = "Inspecting Story video…",
                                modifier = Modifier.fillMaxWidth()
                            )
                            videoInfo != null -> {
                                NexoInlineVideoPreview(
                                    source = uri.toString(),
                                    modifier = Modifier.fillMaxWidth().height(220.dp),
                                    contentScale = ContentScale.Fit,
                                    description = "Selected Story video"
                                )
                                Text(
                                    "Video selected · 25 MB maximum.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                NexoReelTrimEditor(
                                    durationMs = videoInfo!!.durationMs,
                                    startMs = videoTrimStartMs,
                                    endMs = videoTrimEndMs,
                                    enabled = !saving,
                                    rangeDescription = "Story video trim range",
                                    onRangeChange = { range ->
                                        videoTrimStartMs = range.startMs
                                        videoTrimEndMs = range.endMs
                                    }
                                )
                                Text(
                                    "Video crop",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                                    listOf(
                                        "original" to "Original",
                                        "square" to "Square",
                                        "portrait" to "Portrait 9:16",
                                        "landscape" to "Landscape 16:9"
                                    ).forEach { (value, label) ->
                                        item {
                                            FilterChip(
                                                selected = videoCropMode == value,
                                                onClick = { videoCropMode = value },
                                                enabled = !saving,
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "Crop is applied to the exported video; the original file stays unchanged.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Video effects",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                                    NEXO_VIDEO_FILTER_OPTIONS.forEach { (value, label) ->
                                        item {
                                            FilterChip(
                                                selected = videoFilter == value,
                                                onClick = { videoFilter = value },
                                                enabled = !saving,
                                                label = { Text(label) }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "Brightness · ${(videoBrightness * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = videoBrightness,
                                    onValueChange = { videoBrightness = it },
                                    valueRange = -0.5f..0.5f,
                                    enabled = !saving
                                )
                                Text(
                                    "Contrast · ${(videoContrast * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Slider(
                                    value = videoContrast,
                                    onValueChange = { videoContrast = it },
                                    valueRange = -0.5f..0.5f,
                                    enabled = !saving
                                )
                            }
                            else -> Text(
                                "The selected video could not be inspected. Choose it again to retry.",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Text(
                            "Choose a supported JPEG, PNG, WebP image or MP4 video.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Box {
                    NexoOutlinedActionButton(
                        text = "Audience: " + when (visibility) {
                            "public" -> "Public"
                            "followers" -> "Followers"
                            "only_me" -> "Only me"
                            "custom" -> "Custom"
                            else -> "Friends"
                        },
                        onClick = { audienceExpanded = true },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(
                        expanded = audienceExpanded,
                        onDismissRequest = { audienceExpanded = false }
                    ) {
                        listOf(
                            "friends" to "Friends",
                            "followers" to "Followers",
                            "public" to "Public",
                            "only_me" to "Only me",
                            "custom" to "Custom"
                        ).forEach { (value, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    visibility = value
                                    audienceExpanded = false
                                }
                            )
                        }
                    }
                }
                if (visibility == "custom") {
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("Choose friends who can view this Story", style = MaterialTheme.typography.labelMedium)
                        if (friends.isEmpty()) {
                            Text("Add friends before creating a custom audience.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            friends.forEach { friend ->
                                val selected = friend.userId in customAudienceUserIds
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        customAudienceUserIds = if (selected) {
                                            customAudienceUserIds - friend.userId
                                        } else if (customAudienceUserIds.size < 500) {
                                            customAudienceUserIds + friend.userId
                                        } else customAudienceUserIds
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { checked ->
                                            customAudienceUserIds = when {
                                                checked && customAudienceUserIds.size < 500 ->
                                                    customAudienceUserIds + friend.userId
                                                !checked -> customAudienceUserIds - friend.userId
                                                else -> customAudienceUserIds
                                            }
                                        },
                                        enabled = !saving
                                    )
                                    Text(
                                        listOfNotNull(friend.firstName, friend.lastName)
                                            .joinToString(" ").ifBlank { friend.username ?: "NEXO member" }
                                    )
                                }
                            }
                        }
                        Text("${customAudienceUserIds.size}/500 selected", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(
                    "Stories disappear after 24 hours. Your audience and blocked-member settings are enforced by NEXO.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let {
                    NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            NexoTextButton(
                enabled = run {
                    val mediaUri = selectedMedia
                    !saving && !inspectingVideo &&
                        (mediaUri != null || caption.isNotBlank()) &&
                        (visibility != "custom" || (onSubmitCustom != null && customAudienceUserIds.isNotEmpty())) &&
                        (mediaUri == null ||
                            context.contentResolver.getType(mediaUri)?.lowercase()
                                ?.let { it.startsWith("image/") || (it == "video/mp4" && videoInfo != null) } == true)
                },
                onClick = {
                    scope.launch {
                        saving = true
                        error = null
                        try {
                            val photoEdits = if (selectedMedia != null) {
                                buildNexoStoryPhotoEdits(
                                    overlayText, selectedSticker, rotationDegrees, cropMode, photoFilter
                                )
                            } else null
                            val videoEdits = selectedMedia
                                ?.takeIf { selectedUri ->
                                    context.contentResolver.getType(selectedUri)?.lowercase() == "video/mp4"
                                }
                                ?.let {
                                    videoInfo?.let { info ->
                                        buildNexoStoryVideoEdits(
                                            info.durationMs,
                                            videoTrimStartMs,
                                            videoTrimEndMs,
                                            videoCropMode,
                                            info.width,
                                            info.height,
                                            info.rotationDegrees,
                                            videoFilter,
                                            videoBrightness,
                                            videoContrast
                                        )
                                    }
                                }
                            if (visibility == "custom") {
                                onSubmitCustom?.invoke(
                                    selectedMedia,
                                    caption.trim(),
                                    customAudienceUserIds,
                                    photoEdits,
                                    videoEdits
                                ) ?: throw IllegalStateException("Custom Story audiences are unavailable.")
                            } else {
                                onSubmit(selectedMedia, caption.trim(), visibility, photoEdits, videoEdits)
                            }
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            error = e.message ?: "Story could not be shared."
                        } finally {
                            saving = false
                        }
                    }
                }
            ) {
                if (saving) {
                    NexoInlineProgressIndicator(
                        description = "Publishing story",
                        size = 16.dp
                    )
                } else {
                    Text("Share story")
                }
            }
        },
        dismissButton = {
            NexoTextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
        }
    )
}

@Composable
internal fun NexoStoryReactionButton(
    label: String,
    emoji: String,
    count: Long,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val reactionDescription = if (count > 0L) "$label reaction, $count total" else "$label reaction"
    NexoTextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics {
            contentDescription = reactionDescription
            stateDescription = if (selected) "Selected" else "Not selected"
        },
        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 0.dp)
    ) {
        Text(if (selected) "$emoji✓" else emoji)
        if (count > 0L) Text(count.toString(), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun NexoStoryReplySendButton(
    isSending: Boolean,
    canSend: Boolean,
    onSend: () -> Unit
) {
    NexoTextButton(
        enabled = !isSending && canSend,
        onClick = onSend,
        modifier = Modifier.semantics {
            if (isSending) {
                contentDescription = "Sending private story reply"
                stateDescription = "Sending"
            }
        }
    ) {
        if (isSending) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
        } else {
            Text("Send")
        }
    }
}

@Composable
fun NexoStoryViewerDialog(
    stories: List<NexoStoryRow>,
    currentUserId: String?,
    onDismiss: () -> Unit,
    onMarkViewed: suspend (String) -> Unit,
    onDelete: suspend (String) -> Unit,
    onOpenSharedPost: (String) -> Unit = {},
    onLoadMedia: suspend (String) -> String = { path ->
        StoriesRepository.getSignedMediaUrl(path)
    },
    onLoadViewers: suspend (String, Int, Int) -> List<NexoStoryViewer> = { storyId, limit, offset ->
        StoriesRepository.loadViewers(storyId, limit, offset)
    },
    onLoadReactionSummary: suspend (String) -> List<NexoStoryReactionSummary> = { storyId ->
        StoriesRepository.loadReactionSummary(storyId)
    },
    onSetReaction: suspend (String, String?) -> List<NexoStoryReactionSummary> = { storyId, reaction ->
        StoriesRepository.setReaction(storyId, reaction)
    },
    onLoadReplies: suspend (String) -> List<NexoStoryReply> = { storyId ->
        StoriesRepository.loadReplies(storyId)
    },
    onSendReply: suspend (String, String) -> String = { storyId, body ->
        StoriesRepository.sendReply(storyId, body)
    }
) {
    if (stories.isEmpty()) return

    var index by remember(stories) { mutableIntStateOf(0) }
    var mediaUrl by remember { mutableStateOf<String?>(null) }
    var loadingMedia by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var viewTrackingError by remember { mutableStateOf<String?>(null) }
    var mediaRetryToken by remember(stories) { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val story = stories[index.coerceIn(0, stories.lastIndex)]
    val isOwnStory = story.userId == currentUserId
    val ownerName = listOfNotNull(
        story.firstName?.takeIf { it.isNotBlank() },
        story.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ").ifBlank { story.username ?: "NEXO member" }
    var reactionSummary by remember(story.storyId) { mutableStateOf<List<NexoStoryReactionSummary>>(emptyList()) }
    var reactionSaving by remember(story.storyId) { mutableStateOf(false) }
    var reactionPickerVisible by remember(story.storyId) { mutableStateOf(false) }
    var replyDraft by remember(story.storyId) { mutableStateOf("") }
    var storyReplies by remember(story.storyId) { mutableStateOf<List<NexoStoryReply>>(emptyList()) }
    var replySending by remember(story.storyId) { mutableStateOf(false) }
    var interactionError by remember(story.storyId) { mutableStateOf<String?>(null) }
    var showViewerList by remember(story.storyId) { mutableStateOf(false) }
    var storyViewers by remember(story.storyId) { mutableStateOf<List<NexoStoryViewer>>(emptyList()) }
    var viewerOffset by remember(story.storyId) { mutableIntStateOf(0) }
    var viewerHasMore by remember(story.storyId) { mutableStateOf(false) }
    var viewerLoading by remember(story.storyId) { mutableStateOf(false) }
    var viewerError by remember(story.storyId) { mutableStateOf<String?>(null) }

    fun loadStoryViewers(loadMore: Boolean) {
        if (viewerLoading) return
        val requestedOffset = if (loadMore) viewerOffset else 0
        viewerLoading = true
        viewerError = null
        scope.launch {
            try {
                val page = onLoadViewers(story.storyId, 30, requestedOffset)
                storyViewers = if (loadMore) storyViewers + page else page
                viewerOffset = requestedOffset + page.size
                viewerHasMore = page.size == 30
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                viewerError = exception.message
                    ?.takeIf { it.isNotBlank() }
                    ?: if (loadMore) "More viewers could not be loaded." else "Viewer list could not be loaded."
            } finally {
                viewerLoading = false
            }
        }
    }

    LaunchedEffect(story.storyId) {
        try {
            reactionSummary = onLoadReactionSummary(story.storyId)
            storyReplies = onLoadReplies(story.storyId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The story may expire or become inaccessible while the viewer is open.
        }
    }

    // View tracking is best-effort and must not hold up media authorization.
    // Keeping it in its own effect lets the media request complete even when
    // the view-recording RPC is slow or unavailable.
    LaunchedEffect(story.storyId) {
        viewTrackingError = null
        try {
            onMarkViewed(story.storyId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            viewTrackingError = "This story view could not be recorded."
        }
    }

    LaunchedEffect(story.storyId, mediaRetryToken) {
        mediaUrl = null
        error = null

        val path = story.mediaPath
        if (!path.isNullOrBlank()) {
            loadingMedia = true
            try {
                mediaUrl = onLoadMedia(path)
                error = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                error = exception.message?.takeIf { it.isNotBlank() }
                    ?: "Story media could not be opened."
            } finally {
                loadingMedia = false
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth().heightIn(min = 420.dp, max = 680.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(NexoSpacing.md),
                verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ownerName, fontWeight = FontWeight.Bold)
                        Text(
                            "24-hour story · ${story.visibility.replace("_", " ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isOwnStory) {
                        NexoTextButton(
                            onClick = {
                                showViewerList = true
                                if (storyViewers.isEmpty() && !viewerLoading) {
                                    loadStoryViewers(loadMore = false)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                "${story.viewCount} views",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        NexoIconActionButton(
                            image = Icons.Default.DeleteOutline,
                            contentDescription = "Delete story",
                            onClick = { confirmDelete = true }
                        )
                    }
                    NexoIconActionButton(
                        image = Icons.Default.Close,
                        contentDescription = "Close story",
                        onClick = onDismiss
                    )
                }

                Box(
                    modifier = Modifier.fillMaxWidth().height(420.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF182033)),
                    contentAlignment = Alignment.Center
                ) {
                    when (story.storyType) {
                        "image" -> {
                            if (loadingMedia) {
                                NexoMediaLoadingPlaceholder(
                                    modifier = Modifier.fillMaxSize(),
                                    description = "Loading story photo",
                                    shape = RoundedCornerShape(18.dp)
                                )
                            } else if (!mediaUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = mediaUrl,
                                    contentDescription = "Story photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            } else {
                                Text(error ?: "Photo unavailable", color = Color.White)
                            }
                        }
                        "video" -> {
                            val playableMediaUrl = mediaUrl?.takeIf { it.isNotBlank() }
                            if (loadingMedia) {
                                NexoMediaLoadingPlaceholder(
                                    modifier = Modifier.fillMaxSize(),
                                    description = "Loading story video",
                                    shape = RoundedCornerShape(18.dp)
                                )
                            } else if (playableMediaUrl != null) {
                                key(mediaRetryToken) {
                                    NexoVideoPlayer(
                                        url = playableMediaUrl,
                                        modifier = Modifier.fillMaxSize(),
                                        shouldPlay = true,
                                        repeat = false,
                                        muted = false,
                                        showControls = true,
                                        contentScale = ContentScale.Fit,
                                        onFirstFrame = { error = null },
                                        onError = { error = "This story video couldn't be played. Check your connection and retry." }
                                    )
                                }
                                if (error != null) {
                                    Column(
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(Color.Black.copy(alpha = 0.74f))
                                            .padding(NexoSpacing.sm),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        NexoInlineError(error.orEmpty())
                                        NexoTextButton(onClick = {
                                            error = null
                                            mediaRetryToken++
                                        }) {
                                            Text("Retry video", color = Color.White)
                                        }
                                    }
                                }
                            } else {
                                Text(error ?: "Video unavailable", color = Color.White)
                            }
                        }
                        "post_share" -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
                            ) {
                                Text(
                                    "Shared a post",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(NexoRadii.large),
                                    color = Color.White
                                ) {
                                    Column(
                                        modifier = Modifier.padding(NexoSpacing.md),
                                        verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                                    ) {
                                        Text(
                                            story.sharedPostAuthorName?.takeIf { it.isNotBlank() } ?: "NEXO member",
                                            color = Color(0xFF172033),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            story.sharedPostContent?.takeIf { it.isNotBlank() }
                                                ?: "Photo or video post",
                                            color = Color(0xFF273449),
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 7
                                        )
                                        Text(
                                            "Original audience: ${story.sharedPostVisibility?.replaceFirstChar { it.uppercase() } ?: "restricted"}",
                                            color = Color(0xFF5A6575),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                NexoTextButton(
                                    onClick = {
                                        val originalId = story.sharedPostId
                                        if (originalId.isNullOrBlank()) {
                                            error = "The original post is no longer available."
                                        } else {
                                            onDismiss()
                                            onOpenSharedPost(originalId)
                                        }
                                    },
                                    enabled = !story.sharedPostId.isNullOrBlank()
                                ) {
                                    Text("Open original post", color = Color.White)
                                }
                            }
                        }
                        else -> {
                            Text(
                                story.caption,
                                modifier = Modifier.fillMaxWidth().padding(NexoSpacing.xl),
                                color = Color.White,
                                style = NexoTypographyTokens.storyTextCaption,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (story.storyType != "text" && story.caption.isNotBlank()) {
                    Text(story.caption, style = MaterialTheme.typography.bodyMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                    Text("Reactions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Box {
                        val selectedReaction = reactionSummary.firstOrNull()?.viewerReaction
                        val selectedOption = NexoCommentReactions.find(selectedReaction)
                        NexoTextButton(
                            enabled = !reactionSaving,
                            onClick = { reactionPickerVisible = true }
                        ) {
                            Text(selectedOption?.emoji ?: "👍", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(5.dp))
                            Text(selectedOption?.label ?: "React")
                            val total = reactionSummary.sumOf { it.reactionCount }
                            if (total > 0L) {
                                Spacer(Modifier.width(NexoSpacing.xxs))
                                Text(total.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        NexoReactionPicker(
                            visible = reactionPickerVisible,
                            selectedReaction = selectedReaction,
                            onDismiss = { reactionPickerVisible = false },
                            onSelect = { value ->
                                scope.launch {
                                    if (reactionSaving) return@launch
                                    reactionSaving = true
                                    interactionError = null
                                    try {
                                        reactionSummary = onSetReaction(
                                            story.storyId,
                                            if (selectedReaction == value) null else value
                                        )
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (exception: Exception) {
                                        interactionError = nexoUserMessage(
                                            exception.message,
                                            "Reaction could not be saved. Please try again."
                                        )
                                    } finally {
                                        reactionSaving = false
                                    }
                                }
                            }
                        )
                    }
                }
                if (!isOwnStory) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                    ) {
                        NexoOutlinedTextField(
                            value = replyDraft,
                            onValueChange = { replyDraft = it.take(1000) },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Reply privately…") },
                            maxLines = 2,
                            enabled = !replySending
                        )
                        NexoStoryReplySendButton(
                            isSending = replySending,
                            canSend = replyDraft.isNotBlank(),
                            onSend = {
                                scope.launch {
                                    replySending = true
                                    interactionError = null
                                    try {
                                        onSendReply(story.storyId, replyDraft)
                                        replyDraft = ""
                                        storyReplies = onLoadReplies(story.storyId)
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (exception: Exception) {
                                        interactionError = nexoUserMessage(exception.message, "Reply could not be sent. Please try again.")
                                    } finally {
                                        replySending = false
                                    }
                                }
                            }
                        )
                    }
                }
                if (storyReplies.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (isOwnStory) "Private replies" else "Your replies",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        storyReplies.takeLast(3).forEach { reply ->
                            Text(
                                "${reply.senderName}: ${reply.body}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                    }
                }
                interactionError?.let {
                    NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                }

                NexoStoryViewerNavigation(
                    currentIndex = index,
                    storyCount = stories.size,
                    onPrevious = { if (index > 0) index-- },
                    onNext = { if (index < stories.lastIndex) index++ else onDismiss() },
                    onDismiss = onDismiss
                )
                error?.takeIf {
                    story.storyType == "text" || story.storyType == "post_share"
                }?.let {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                        NexoOutlinedActionButton(
                            text = "Try again",
                            onClick = { mediaRetryToken++ },
                            enabled = !loadingMedia
                        )
                    }
                }
                viewTrackingError?.let {
                    NexoInlineError(
                        it,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showViewerList && isOwnStory) {
        NexoAlertDialog(
            onDismissRequest = { if (!viewerLoading) showViewerList = false },
            title = { Text("Story viewers") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    when {
                        viewerLoading && storyViewers.isEmpty() -> NexoLoadingState(
                            message = "Loading story viewers…",
                            modifier = Modifier.height(100.dp)
                        )
                        viewerError != null && storyViewers.isEmpty() -> NexoErrorState(
                            message = viewerError ?: "Viewer list could not be loaded.",
                            onRetry = { loadStoryViewers(loadMore = false) }
                        )
                        storyViewers.isEmpty() -> NexoEmptyState(
                            title = "No views yet",
                            message = "Viewers will appear here after someone watches your story."
                        )
                        else -> {
                            if (viewerError != null) {
                                NexoErrorState(
                                    message = viewerError ?: "More viewers could not be loaded.",
                                    onRetry = { loadStoryViewers(loadMore = true) }
                                )
                            }
                            storyViewers.forEach { viewer ->
                                Text(
                                    viewer.viewerName,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (viewerLoading) {
                                NexoLoadingState(
                                    message = "Loading more viewers…",
                                    modifier = Modifier.height(64.dp)
                                )
                            } else if (viewerHasMore && viewerError == null) {
                                NexoTextButton(
                                    onClick = { loadStoryViewers(loadMore = true) }
                                ) {
                                    Text("Load more")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NexoTextButton(onClick = { showViewerList = false }) { Text("Close") }
            }
        )
    }

    if (confirmDelete) {
        NexoConfirmationDialog(
            visible = true,
            onDismiss = { if (!deleting) confirmDelete = false },
            title = "Delete this story?",
            message = "This story will disappear for everyone. Its private media will be removed by the cleanup worker.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            destructive = true,
            loading = deleting,
            onConfirm = {
                if (!deleting) {
                    scope.launch {
                        deleting = true
                        try {
                            onDelete(story.storyId)
                            confirmDelete = false
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (exception: Exception) {
                            error = exception.message?.takeIf { it.isNotBlank() }
                                ?: "Story could not be deleted."
                            confirmDelete = false
                        } finally {
                            deleting = false
                        }
                    }
                }
            }
        )
    }
}
