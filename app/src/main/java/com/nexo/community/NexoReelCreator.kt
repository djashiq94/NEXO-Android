package com.nexo.community

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.ByteArrayOutputStream
import java.io.InputStream

private const val NEXO_REEL_MAX_BYTES = 25 * 1024 * 1024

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
    var caption by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("friends") }
    var audienceMenuExpanded by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideo = uri
            errorMessage = null
        }
    }

    AlertDialog(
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
                        uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                            ?: "Video selected",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                OutlinedTextField(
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
                            "only_me" to "Only me"
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.second) },
                                onClick = {
                                    visibility = option.first
                                    audienceMenuExpanded = false
                                },
                                enabled = !isPublishing
                            )
                        }
                    }
                }
                errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    "MP4 only · maximum 25 MB. Music tracks, custom thumbnails and advanced editing are not part of this creator yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        },
        confirmButton = {
            NexoPrimaryButton(
                text = if (isPublishing) "Publishing" else "Publish Reel",
                loading = isPublishing,
                enabled = selectedVideo != null && !isPublishing,
                onClick = {
                    val videoUri = selectedVideo ?: return@NexoPrimaryButton
                    val reelCaption = caption.trim()
                    val reelVisibility = visibility
                    scope.launch {
                        isPublishing = true
                        errorMessage = null
                        try {
                            val video = withContext(Dispatchers.IO) {
                                readSelectedReel(context, videoUri)
                            }
                            publishNexoReelDraft(
                                video = video,
                                caption = reelCaption,
                                visibility = reelVisibility,
                                createDraft = { content, audience ->
                                    PostsRepository.createPostDraft(content, audience).getOrThrow()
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
