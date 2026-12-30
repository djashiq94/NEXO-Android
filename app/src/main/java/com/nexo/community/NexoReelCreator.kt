package com.nexo.community

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.File

import androidx.media3.common.MediaItem
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.RgbAdjustment
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer

private const val NEXO_REEL_MAX_BYTES = 25 * 1024 * 1024

internal data class NexoVideoRgbScales(
    val red: Float,
    val green: Float,
    val blue: Float
)

internal val NEXO_VIDEO_FILTER_OPTIONS = listOf(
    "original" to "Original",
    "monochrome" to "Monochrome",
    "invert" to "Invert",
    "warm" to "Warm",
    "cool" to "Cool"
)

internal fun isNexoSupportedVideoFilter(filter: String): Boolean =
    filter in setOf("original", "monochrome", "invert", "warm", "cool")

internal fun buildNexoVideoRgbScales(filter: String): NexoVideoRgbScales? =
    when (filter) {
        "warm" -> NexoVideoRgbScales(red = 1.12f, green = 1.02f, blue = 0.88f)
        "cool" -> NexoVideoRgbScales(red = 0.88f, green = 1.02f, blue = 1.12f)
        else -> null
    }

internal fun validateNexoReelMedia(mimeType: String?, byteCount: Long) {
    require(mimeType?.lowercase() == "video/mp4") {
        "Choose an MP4 video to create a Reel."
    }
    require(byteCount in 1..NEXO_REEL_MAX_BYTES.toLong()) {
        "Reel videos must be between 1 byte and 25 MB."
    }
}

internal fun validateNexoReelMediaContent(mimeType: String?, bytes: ByteArray) {
    validateNexoReelMedia(mimeType, bytes.size.toLong())
    val normalizedMimeType = mimeType?.lowercase()
        ?: throw IllegalArgumentException("Choose an MP4 video to create a Reel.")
    val header = bytes.copyOfRange(0, minOf(bytes.size, 12))
    require(NexoMediaFileRules.hasValidSignature(normalizedMimeType, header)) {
        "The selected file does not contain a valid MP4 video header."
    }
}

internal suspend fun readNexoReelBytes(
    input: InputStream,
    maxBytes: Int = NEXO_REEL_MAX_BYTES
): ByteArray {
    require(maxBytes > 0) { "The Reel upload limit must be positive." }
    val context = currentCoroutineContext()
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)

    while (true) {
        context.ensureActive()
        val read = input.read(buffer)
        context.ensureActive()
        if (read < 0) break
        if (read == 0) continue

        require(output.size() <= maxBytes - read) {
            "Reel videos must be 25 MB or smaller."
        }
        output.write(buffer, 0, read)
    }

    context.ensureActive()
    return output.toByteArray()
}

internal data class NexoReelSourceInfo(
    val durationMs: Long,
    val fileName: String,
    val width: Int,
    val height: Int,
    val rotationDegrees: Int
)

internal fun inspectNexoReelSource(context: Context, uri: Uri): NexoReelSourceInfo {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri)?.lowercase()
    validateNexoReelMedia(mimeType, 1L)

    val header = ByteArray(12)
    val input = resolver.openInputStream(uri)
        ?: throw IllegalArgumentException("The selected video could not be opened.")
    input.use { stream ->
        var offset = 0
        while (offset < header.size) {
            val read = stream.read(header, offset, header.size - offset)
            if (read < 0) break
            if (read > 0) offset += read
        }
        require(offset == header.size) {
            "The selected file does not contain a complete MP4 header."
        }
    }
    require(NexoMediaFileRules.hasValidSignature("video/mp4", header)) {
        "The selected file does not contain a valid MP4 video header."
    }

    val retriever = MediaMetadataRetriever()
    val metadata = try {
        retriever.setDataSource(context, uri)
        val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?: throw IllegalArgumentException("The selected video duration could not be read.")
        val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: 0
        val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: 0
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        Triple(duration, width to height, rotation)
    } finally {
        retriever.release()
    }
    val durationMs = metadata.first
    val width = metadata.second.first
    val height = metadata.second.second
    val rotationDegrees = ((metadata.third % 360) + 360) % 360
    require(rotationDegrees in setOf(0, 90, 180, 270)) {
        "The selected video has an unsupported orientation."
    }
    require(durationMs >= NEXO_REEL_MIN_TRIM_DURATION_MS) {
        "The selected video must be at least one second long."
    }

    val name = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        } else null
    } ?: "nexo_reel.mp4"

    return NexoReelSourceInfo(
        durationMs = durationMs,
        fileName = name,
        width = width,
        height = height,
        rotationDegrees = rotationDegrees
    )
}

internal suspend fun exportNexoReelClip(
    context: Context,
    sourceUri: Uri,
    range: NexoReelTrimRange,
    crop: NexoStoryVideoCrop? = null,
    filter: String = "original",
    brightness: Float = 0f,
    contrast: Float = 0f
): File = suspendCancellableCoroutine { continuation ->
    val clipping = MediaItem.ClippingConfiguration.Builder()
        .setStartPositionMs(range.startMs)
        .setEndPositionMs(range.endMs)
        .setStartsAtKeyFrame(false)
        .build()
    val mediaItem = MediaItem.Builder()
        .setUri(sourceUri)
        .setClippingConfiguration(clipping)
        .build()
    require(brightness.isFinite() && brightness in -1f..1f) {
        "Choose a valid Story video brightness."
    }
    require(contrast.isFinite() && contrast in -1f..1f) {
        "Choose a valid Story video contrast."
    }
    val videoEffects = buildList {
        if (crop != null) add(Crop(crop.left, crop.right, crop.bottom, crop.top))
        when (filter) {
            "original" -> Unit
            "monochrome" -> add(RgbFilter.createGrayscaleFilter())
            "invert" -> add(RgbFilter.createInvertedFilter())
            "warm", "cool" -> {
                val scales = buildNexoVideoRgbScales(filter)
                    ?: throw IllegalArgumentException("Choose a supported Story video effect.")
                add(
                    RgbAdjustment.Builder()
                        .setRedScale(scales.red)
                        .setGreenScale(scales.green)
                        .setBlueScale(scales.blue)
                        .build()
                )
            }
            else -> throw IllegalArgumentException("Choose a supported Story video effect.")
        }
        if (brightness != 0f) add(Brightness(brightness))
        if (contrast != 0f) add(Contrast(contrast))
    }
    val editedBuilder = EditedMediaItem.Builder(mediaItem)
    if (videoEffects.isNotEmpty()) {
        editedBuilder.setEffects(Effects(emptyList(), videoEffects))
    }
    val editedMediaItem = editedBuilder.build()
    val outputFile = File.createTempFile("nexo_reel_edit_", ".mp4", context.cacheDir)
    val mainHandler = Handler(Looper.getMainLooper())

    val transformer = Transformer.Builder(context)
        .addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                if (continuation.isActive) {
                    continuation.resumeWith(Result.success(outputFile))
                } else {
                    outputFile.delete()
                }
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                outputFile.delete()
                if (continuation.isActive) {
                    continuation.resumeWith(Result.failure(exportException))
                }
            }
        })
        .build()

    continuation.invokeOnCancellation {
        mainHandler.post {
            runCatching { transformer.cancel() }
            outputFile.delete()
        }
    }

    try {
        transformer.start(editedMediaItem, outputFile.absolutePath)
    } catch (error: Exception) {
        outputFile.delete()
        if (continuation.isActive) {
            continuation.resumeWith(Result.failure(error))
        }
    }
}

private suspend fun readEditedNexoReel(
    context: Context,
    sourceUri: Uri,
    sourceInfo: NexoReelSourceInfo,
    range: NexoReelTrimRange,
    crop: NexoStoryVideoCrop?,
    filter: String,
    brightness: Float,
    contrast: Float
): NexoSelectedReel {
    val editedFile = exportNexoReelClip(
        context, sourceUri, range, crop, filter, brightness, contrast
    )
    try {
        val bytes = withContext(Dispatchers.IO) {
            require(editedFile.isFile && editedFile.length() in 1..NEXO_REEL_MAX_BYTES.toLong()) {
                "The edited video must be 25 MB or smaller."
            }
            editedFile.inputStream().use { input ->
                readNexoReelBytes(input)
            }
        }
        validateNexoReelMediaContent("video/mp4", bytes)
        val safeBaseName = sourceInfo.fileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.', "nexo_reel")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(80)
            .ifBlank { "nexo_reel" }
        return NexoSelectedReel(
            bytes = bytes,
            fileName = "${safeBaseName}_edited.mp4"
        )
    } finally {
        withContext(NonCancellable + Dispatchers.IO) {
            editedFile.delete()
        }
    }
}

internal data class NexoSelectedReel(
    val bytes: ByteArray,
    val fileName: String
)

internal suspend fun publishNexoReelDraft(
    video: NexoSelectedReel,
    caption: String,
    visibility: String,
    createDraft: suspend (String, String) -> String,
    uploadAttachment: suspend (String, NexoSelectedReel) -> Unit,
    publishDraft: suspend (String) -> Boolean,
    discardDraft: suspend (String) -> Unit
): String {
    var draftId: String? = null
    var published = false
    try {
        val createdDraftId = createDraft(caption, visibility)
        draftId = createdDraftId
        uploadAttachment(createdDraftId, video)
        check(publishDraft(createdDraftId)) {
            "The Reel could not be published. Please try again."
        }
        published = true
        return createdDraftId
    } catch (cancelled: CancellationException) {
        if (!published) {
            draftId?.let { createdDraftId ->
                withContext(NonCancellable) {
                    try {
                        discardDraft(createdDraftId)
                    } catch (cleanupError: Exception) {
                        cancelled.addSuppressed(cleanupError)
                    }
                }
            }
        }
        throw cancelled
    } catch (exception: Exception) {
        if (!published) {
            draftId?.let { createdDraftId ->
                withContext(NonCancellable) {
                    try {
                        discardDraft(createdDraftId)
                    } catch (cleanupError: Exception) {
                        exception.addSuppressed(cleanupError)
                    }
                }
            }
        }
        throw exception
    }
}

private suspend fun readSelectedReel(context: Context, uri: Uri): NexoSelectedReel {
    val resolver = context.contentResolver
    val mimeType = resolver.getType(uri)?.lowercase()
    validateNexoReelMedia(mimeType, 1L)

    val name = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
        } else null
    } ?: "nexo_reel.mp4"

    val input = resolver.openInputStream(uri)
        ?: throw IllegalArgumentException("The selected video could not be opened.")
    val bytes = input.use { stream ->
        readNexoReelBytes(stream)
    }
    validateNexoReelMediaContent(mimeType, bytes)
    return NexoSelectedReel(bytes = bytes, fileName = name)
}

/**
 * Creates a Reel using the existing post-draft and private MP4 attachment flow.
 * The current server treats eligible MP4 video posts as Reels; no client-only
 * Reel record or placeholder publishing state is created.
 */
@Composable
fun NexoReelCreatorDialog(
    onDismiss: () -> Unit,
    onPublished: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var selectedVideoInfo by remember { mutableStateOf<NexoReelSourceInfo?>(null) }
    var trimStartMs by remember { mutableStateOf(0L) }
    var trimEndMs by remember { mutableStateOf(0L) }
    var cropMode by remember { mutableStateOf("original") }
    var videoFilter by remember { mutableStateOf("original") }
    var videoBrightness by remember { mutableFloatStateOf(0f) }
    var videoContrast by remember { mutableFloatStateOf(0f) }
    var isLoadingMediaInfo by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var caption by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("friends") }
    var audienceMenuExpanded by remember { mutableStateOf(false) }
    var customAudienceFriends by remember { mutableStateOf(emptyList<NexoCustomFriendAudienceMember>()) }
    var customAudienceUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var customAudienceLoading by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideo = uri
            selectedVideoInfo = null
            trimStartMs = 0L
            trimEndMs = 0L
            cropMode = "original"
            videoFilter = "original"
            videoBrightness = 0f
            videoContrast = 0f
            isLoadingMediaInfo = true
            errorMessage = null
            scope.launch {
                try {
                    val info = withContext(Dispatchers.IO) {
                        inspectNexoReelSource(context, uri)
                    }
                    if (selectedVideo == uri) {
                        selectedVideoInfo = info
                        trimEndMs = info.durationMs
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (selectedVideo == uri) {
                        errorMessage = error.message?.takeIf { it.isNotBlank() }
                            ?: "The selected video could not be inspected."
                    }
                } finally {
                    if (selectedVideo == uri) isLoadingMediaInfo = false
                }
            }
        }
    }

    NexoAlertDialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        title = { Text("Create Reel") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Choose one MP4 video. The published video will appear in the Reels feed and your profile's Reels section, using the audience you select.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NexoOutlinedActionButton(
                    text = if (selectedVideo == null) "Choose video" else "Choose a different video",
                    onClick = {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    enabled = !isPublishing
                )
                selectedVideo?.let { uri ->
                    Text(
                        selectedVideoInfo?.fileName ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                            ?: "Video selected",
                        style = MaterialTheme.typography.bodySmall
                    )
                    when {
                        isLoadingMediaInfo -> NexoLoadingState(
                            message = "Inspecting video…",
                            modifier = Modifier.fillMaxWidth()
                        )
                        selectedVideoInfo != null -> {
                            NexoInlineVideoPreview(
                                source = uri.toString(),
                                modifier = Modifier.fillMaxWidth().height(220.dp),
                                description = "Selected Reel video"
                            )
                            NexoReelTrimEditor(
                                durationMs = selectedVideoInfo!!.durationMs,
                                startMs = trimStartMs,
                                endMs = trimEndMs,
                                enabled = !isPublishing,
                                onRangeChange = { range ->
                                    trimStartMs = range.startMs
                                    trimEndMs = range.endMs
                                }
                            )
                            Text("Crop", style = MaterialTheme.typography.labelMedium)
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
                                            onClick = { cropMode = value },
                                            enabled = !isPublishing,
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                            Text("Video effects", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                                NEXO_VIDEO_FILTER_OPTIONS.forEach { (value, label) ->
                                    item {
                                        FilterChip(
                                            selected = videoFilter == value,
                                            onClick = { videoFilter = value },
                                            enabled = !isPublishing,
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
                                enabled = !isPublishing
                            )
                            Text(
                                "Contrast · ${(videoContrast * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = videoContrast,
                                onValueChange = { videoContrast = it },
                                valueRange = -0.5f..0.5f,
                                enabled = !isPublishing
                            )
                        }
                    }
                }
                if (isEditing) {
                    NexoLoadingState(
                        message = "Preparing edited video…",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                NexoOutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(5000) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPublishing,
                    label = { Text("Caption") },
                    minLines = 2,
                    maxLines = 5,
                    supportingText = { Text("${caption.length}/5000") }
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NexoOutlinedActionButton(
                        text = "Audience: " + when (visibility) {
                            "public" -> "Public"
                            "followers" -> "Followers"
                            "only_me" -> "Only me"
                            "custom" -> "Custom"
                            else -> "Friends"
                        },
                        onClick = { audienceMenuExpanded = true },
                        enabled = !isPublishing
                    )
                    DropdownMenu(
                        expanded = audienceMenuExpanded,
                        onDismissRequest = { audienceMenuExpanded = false }
                    ) {
                        listOf(
                            "public" to "Public",
                            "friends" to "Friends",
                            "followers" to "Followers",
                            "only_me" to "Only me",
                            "custom" to "Custom"
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.second) },
                                onClick = {
                                    visibility = option.first
                                    audienceMenuExpanded = false
                                    if (option.first == "custom" && customAudienceFriends.isEmpty() && !customAudienceLoading) {
                                        scope.launch {
                                            customAudienceLoading = true
                                            try {
                                                customAudienceFriends = FriendsRepository.loadAllCustomFriendAudienceMembers()
                                            } catch (cancelled: CancellationException) {
                                                throw cancelled
                                            } catch (exception: Exception) {
                                                errorMessage = exception.message
                                                    ?: "Friends could not be loaded for the custom Reel audience."
                                            } finally {
                                                customAudienceLoading = false
                                            }
                                        }
                                    }
                                },
                                enabled = !isPublishing
                            )
                        }
                    }
                }
                if (visibility == "custom") {
                    Text(
                        "Custom audience · only selected friends can view this Reel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        customAudienceLoading -> NexoLoadingState(
                            message = "Loading friends…",
                            modifier = Modifier.fillMaxWidth()
                        )
                        customAudienceFriends.isEmpty() -> Text(
                            "You need active friends before creating a custom Reel audience.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            customAudienceFriends.forEach { friend ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = friend.userId in customAudienceUserIds,
                                        enabled = !isPublishing && (
                                            friend.userId in customAudienceUserIds ||
                                                customAudienceUserIds.size < 500
                                            ),
                                        onCheckedChange = { checked ->
                                            customAudienceUserIds = if (checked) {
                                                customAudienceUserIds + friend.userId
                                            } else {
                                                customAudienceUserIds - friend.userId
                                            }
                                        }
                                    )
                                    Text(
                                        listOfNotNull(friend.firstName?.trim(), friend.lastName?.trim())
                                            .filter { it.isNotBlank() }.joinToString(" ")
                                            .ifBlank { friend.username ?: "NEXO member" },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "${customAudienceUserIds.size}/500 selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                errorMessage?.let {
                    NexoInlineError(it, modifier = Modifier.fillMaxWidth())
                }
                Text(
                    "MP4 only · maximum 25 MB after editing. Crop and color adjustments are baked into the uploaded copy. Music tracks and custom thumbnails remain unavailable.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        confirmButton = {
            NexoPrimaryButton(
                text = when { isEditing -> "Preparing…"; isPublishing -> "Publishing"; else -> "Publish Reel" },
                loading = isPublishing,
                enabled = selectedVideo != null && selectedVideoInfo != null &&
                    !isLoadingMediaInfo && !isPublishing && !customAudienceLoading &&
                    (visibility != "custom" || customAudienceUserIds.isNotEmpty()),
                onClick = {
                    val videoUri = selectedVideo ?: return@NexoPrimaryButton
                    val reelCaption = caption.trim()
                    val reelVisibility = visibility
                    scope.launch {
                        isPublishing = true
                        errorMessage = null
                        try {
                            val sourceInfo = selectedVideoInfo
                                ?: throw IllegalStateException("Inspect the selected video again before publishing.")
                            val range = validateNexoReelTrimRange(
                                durationMs = sourceInfo.durationMs,
                                startMs = trimStartMs,
                                endMs = trimEndMs
                            )
                            val crop = buildNexoStoryVideoCrop(
                                sourceInfo.width,
                                sourceInfo.height,
                                sourceInfo.rotationDegrees,
                                cropMode
                            )
                            val needsEdits = isNexoReelTrimRequired(sourceInfo.durationMs, range) ||
                                crop != null || videoFilter != "original" ||
                                videoBrightness != 0f || videoContrast != 0f
                            val video = if (needsEdits) {
                                isEditing = true
                                try {
                                    readEditedNexoReel(
                                        context,
                                        videoUri,
                                        sourceInfo,
                                        range,
                                        crop,
                                        videoFilter,
                                        videoBrightness,
                                        videoContrast
                                    )
                                } finally {
                                    isEditing = false
                                }
                            } else {
                                withContext(Dispatchers.IO) {
                                    readSelectedReel(context, videoUri)
                                }
                            }
                            publishNexoReelDraft(
                                video = video,
                                caption = reelCaption,
                                visibility = reelVisibility,
                                createDraft = { content, audience ->
                                    PostsRepository.createPostDraft(
                                        content,
                                        if (audience == "custom") "only_me" else audience
                                    ).getOrThrow()
                                },
                                uploadAttachment = { draftId, selected ->
                                    PostsRepository.uploadPostAttachment(
                                        context = context,
                                        postId = draftId,
                                        originalFileName = selected.fileName,
                                        mimeType = "video/mp4",
                                        bytes = selected.bytes,
                                        sortOrder = 0
                                    ).getOrThrow()
                                    if (reelVisibility == "custom") {
                                        check(
                                            PostsRepository.setPostCustomAudience(
                                                draftId,
                                                customAudienceUserIds
                                            ).getOrThrow()
                                        ) { "The custom Reel audience could not be saved." }
                                    }
                                },
                                publishDraft = { draftId ->
                                    PostsRepository.publishPostDraft(draftId).getOrThrow()
                                },
                                discardDraft = { draftId ->
                                    PostsRepository.discardPostDraft(draftId).getOrThrow()
                                }
                            )
                            onPublished()
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (exception: Exception) {
                            errorMessage = exception.message?.takeIf { it.isNotBlank() }
                                ?: "The Reel could not be published. Please try again."
                        } finally {
                            isPublishing = false
                        }
                    }
                }
            )
        },
        dismissButton = {
            NexoTextButton(
                onClick = onDismiss,
                enabled = !isPublishing
            ) {
                Text("Cancel")
            }
        }
    )
}
