package com.nexo.community

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.createOrContinueUpload
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

@Serializable
data class NexoStoryRow(
    @SerialName("story_id") val storyId: String,
    @SerialName("user_id") val userId: String,
    @SerialName("first_name") val firstName: String? = null,
    @SerialName("last_name") val lastName: String? = null,
    val username: String? = null,
    @SerialName("story_type") val storyType: String,
    val caption: String = "",
    @SerialName("media_path") val mediaPath: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    val visibility: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("expires_at") val expiresAt: String,
    @SerialName("viewed_by_me") val viewedByMe: Boolean = false,
    @SerialName("view_count") val viewCount: Long = 0L,
    @SerialName("shared_post_id") val sharedPostId: String? = null,
    @SerialName("shared_post_author_name") val sharedPostAuthorName: String? = null,
    @SerialName("shared_post_content") val sharedPostContent: String? = null,
    @SerialName("shared_post_created_at") val sharedPostCreatedAt: String? = null,
    @SerialName("shared_post_visibility") val sharedPostVisibility: String? = null
)

@Serializable
data class NexoStoryReactionSummary(
    val reaction: String? = null,
    @SerialName("reaction_count") val reactionCount: Long = 0L,
    @SerialName("viewer_reaction") val viewerReaction: String? = null
)

@Serializable
data class NexoStoryViewer(
    @SerialName("viewer_id") val viewerId: String,
    @SerialName("viewer_name") val viewerName: String,
    @SerialName("viewer_photo_url") val viewerPhotoUrl: String? = null,
    @SerialName("viewed_at") val viewedAt: String
)

@Serializable
data class NexoStoryReply(
    @SerialName("reply_id") val replyId: String,
    @SerialName("story_id") val storyId: String,
    @SerialName("sender_id") val senderId: String,
    @SerialName("sender_name") val senderName: String,
    @SerialName("sender_photo_url") val senderPhotoUrl: String? = null,
    val body: String,
    @SerialName("created_at") val createdAt: String
)

object StoriesRepository {
    private const val BUCKET = "nexo-story-media"
    private const val MAX_MEDIA_BYTES = 25L * 1024L * 1024L
    private val allowedImageTypes = setOf("image/jpeg", "image/png", "image/webp")

    fun currentUserId(): String? =
        NexoSupabase.client.auth.currentUserOrNull()?.id

    suspend fun loadFeed(
        limit: Int = 100,
        offset: Int = 0
    ): List<NexoStoryRow> {
        require(currentUserId() != null) { "Please sign in again." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_feed",
            buildJsonObject {
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoStoryRow>()
    }

    suspend fun createTextStory(
        caption: String,
        visibility: String,
        customAudienceUserIds: Set<String> = emptySet()
    ): String {
        require(caption.isNotBlank()) { "Write something before sharing your story." }
        require(caption.length <= 1000) { "Stories can contain up to 1,000 characters." }
        require(visibility in setOf("public", "friends", "followers", "only_me", "custom")) {
            "Choose a valid Story audience."
        }
        require(visibility != "custom" || customAudienceUserIds.size in 1..500) {
            "Choose between 1 and 500 friends for your custom Story audience."
        }
        val function = if (visibility == "custom") {
            "nexo_stories_create_with_custom_audience"
        } else "nexo_stories_create"
        return NexoSupabase.client.postgrest.rpc(
            function,
            buildJsonObject {
                put("p_story_type", "text")
                put("p_caption", caption.trim())
                put("p_visibility", if (visibility == "custom") "friends" else visibility)
                put("p_media_path", JsonNull)
                put("p_mime_type", JsonNull)
                if (visibility == "custom") {
                    put("p_viewer_user_ids", JsonArray(customAudienceUserIds.map(::JsonPrimitive)))
                }
            }
        ).decodeAs<String>()
    }

    suspend fun createMediaStory(
        context: Context,
        uri: Uri,
        caption: String,
        visibility: String,
        photoEdits: NexoStoryPhotoEdits? = null,
        videoEdits: NexoStoryVideoEdits? = null,
        customAudienceUserIds: Set<String> = emptySet()
    ): String {
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id
            ?: throw IllegalStateException("Please sign in again.")
        require(caption.length <= 1000) { "Stories can contain up to 1,000 characters." }

        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri)?.lowercase()
            ?: throw IllegalArgumentException("The selected media type could not be identified.")
        val storyType = when {
            mimeType in allowedImageTypes -> "image"
            mimeType == "video/mp4" -> "video"
            else -> throw IllegalArgumentException("Choose a JPEG, PNG, WebP image or MP4 video.")
        }
        val originalName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else null
        } ?: "story_media"

        val normalizedOverlay = photoEdits?.overlayContent?.trim()?.takeIf { it.isNotBlank() }
        val rotationDegrees = photoEdits?.rotationDegrees ?: 0
        val cropMode = photoEdits?.cropMode ?: "original"
        val photoFilter = photoEdits?.filter ?: "original"
        require(photoFilter in setOf("original", "monochrome", "invert")) {
            "Choose a supported Story photo effect."
        }
        require(videoEdits == null || storyType == "video") {
            "Video edits can only be applied to MP4 Story media."
        }
        require(normalizedOverlay == null || storyType == "image") {
            "Photo overlays can only be added to image stories."
        }
        require(normalizedOverlay == null || normalizedOverlay.length <= 180) {
            "Story overlays can contain up to 180 characters."
        }
        require(rotationDegrees in setOf(0, 90, 180, 270)) { "Choose a valid photo rotation." }
        nexoStoryCropAspectRatio(cropMode)
        require(storyType == "image" || (rotationDegrees == 0 && cropMode == "original")) {
            "Photo crop and rotation are only available for image stories."
        }
        if (videoEdits != null) {
            nexoStoryCropAspectRatio(videoEdits.cropMode)
            if (videoEdits.cropMode != "original") {
                require(videoEdits.sourceWidth > 0 && videoEdits.sourceHeight > 0) {
                    "The selected Story video dimensions are invalid."
                }
            }
            require(videoEdits.rotationDegrees in setOf(0, 90, 180, 270)) {
                "The selected Story video orientation is invalid."
            }
        }
        val needsImageEdit = storyType == "image" &&
            (normalizedOverlay != null || rotationDegrees != 0 || cropMode != "original" || photoFilter != "original")

        val temp = File.createTempFile("nexo_story_", ".upload", context.cacheDir)
        var overlayTemp: File? = null
        var videoTemp: File? = null
        var uploadedPath: String? = null
        val coroutineContext = currentCoroutineContext()
        return try {
            coroutineContext.ensureActive()
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        coroutineContext.ensureActive()
                        if (count < 0) break
                        total += count
                        require(total <= MAX_MEDIA_BYTES) { "Story media must be 25 MB or smaller." }
                        output.write(buffer, 0, count)
                    }
                    require(total > 0L) { "The selected media file is empty." }
                }
            } ?: throw IllegalArgumentException("The selected media file could not be read.")

            coroutineContext.ensureActive()
            if (videoEdits != null) {
                val sourceHeader = temp.inputStream().use { input ->
                    val header = ByteArray(12)
                    var offset = 0
                    while (offset < header.size) {
                        val count = input.read(header, offset, header.size - offset)
                        if (count <= 0) break
                        offset += count
                    }
                    header.copyOf(offset)
                }
                require(NexoMediaFileRules.hasValidSignature("video/mp4", sourceHeader)) {
                    "The selected Story video does not contain a valid MP4 header."
                }
                val range = validateNexoReelTrimRange(
                    videoEdits.durationMs,
                    videoEdits.startMs,
                    videoEdits.endMs
                )
                val crop = buildNexoStoryVideoCrop(
                    videoEdits.sourceWidth,
                    videoEdits.sourceHeight,
                    videoEdits.rotationDegrees,
                    videoEdits.cropMode
                )
                require(isNexoSupportedVideoFilter(videoEdits.filter)) {
                    "Choose a supported Story video effect."
                }
                require(videoEdits.brightness.isFinite() && videoEdits.brightness in -1f..1f) {
                    "Choose a valid Story video brightness."
                }
                require(videoEdits.contrast.isFinite() && videoEdits.contrast in -1f..1f) {
                    "Choose a valid Story video contrast."
                }
                require(
                    isNexoReelTrimRequired(videoEdits.durationMs, range) ||
                        crop != null || videoEdits.filter != "original" ||
                        videoEdits.brightness != 0f || videoEdits.contrast != 0f
                ) {
                    "Choose a shorter video segment, crop or effect."
                }
                videoTemp = exportNexoReelClip(
                    context,
                    Uri.fromFile(temp),
                    range,
                    crop,
                    videoEdits.filter,
                    videoEdits.brightness,
                    videoEdits.contrast
                )
                require(videoTemp!!.isFile && videoTemp!!.length() in 1..MAX_MEDIA_BYTES.toLong()) {
                    "The trimmed Story video must be between 1 byte and 25 MB."
                }
                coroutineContext.ensureActive()
            }
            if (needsImageEdit) {
                overlayTemp = File.createTempFile("nexo_story_edit_", ".jpg", context.cacheDir)
                withContext(Dispatchers.IO) {
                    renderNexoStoryImageOverlay(
                        sourceFile = temp,
                        outputFile = overlayTemp!!,
                        overlayContent = normalizedOverlay,
                        rotationDegrees = rotationDegrees,
                        cropMode = cropMode,
                        filter = photoFilter
                    )
                }
                coroutineContext.ensureActive()
            }
            val uploadFile = videoTemp ?: overlayTemp ?: temp
            val uploadMimeType = if (overlayTemp != null) "image/jpeg" else mimeType

            val mediaHeader = ByteArray(12)
            val headerBytes = uploadFile.inputStream().use { input ->
                var offset = 0
                while (offset < mediaHeader.size) {
                    val count = input.read(mediaHeader, offset, mediaHeader.size - offset)
                    if (count <= 0) break
                    offset += count
                }
                mediaHeader.copyOf(offset)
            }
            require(NexoMediaFileRules.hasValidSignature(uploadMimeType, headerBytes)) {
                "The selected Story media does not match its file type."
            }

            val originalSafeName = originalName.substringAfterLast('/').substringAfterLast('\\')
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "story_media" }
            val safeName = when {
                overlayTemp != null ->
                    originalSafeName.substringBeforeLast('.', originalSafeName).take(90) + ".jpg"
                videoTemp != null ->
                    originalSafeName.substringBeforeLast('.', originalSafeName).take(82) + "_edited.mp4"
                else -> originalSafeName.take(100)
            }
            val path = "$userId/${UUID.randomUUID()}/$safeName"
            uploadedPath = path

            coroutineContext.ensureActive()
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry the upload."
            }
            val bucket = client.storage.from(BUCKET)
            retryNexoResumableUpload {
                val upload = bucket.resumable.createOrContinueUpload(path, uploadFile) {
                    contentType = ContentType.parse(uploadMimeType)
                }
                upload.startOrResumeUploading()
                upload.stateFlow.first { it.isDone }
            }
            coroutineContext.ensureActive()
            check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
                "The active account changed. Please retry the upload."
            }

            try {
                require(visibility in setOf("public", "friends", "followers", "only_me", "custom")) {
                    "Choose a valid Story audience."
                }
                require(visibility != "custom" || customAudienceUserIds.size in 1..500) {
                    "Choose between 1 and 500 friends for your custom Story audience."
                }
                val function = if (visibility == "custom") {
                    "nexo_stories_create_with_custom_audience"
                } else "nexo_stories_create"
                client.postgrest.rpc(
                    function,
                    buildJsonObject {
                        put("p_story_type", storyType)
                        put("p_caption", caption.trim())
                        put("p_visibility", if (visibility == "custom") "friends" else visibility)
                        put("p_media_path", path)
                        put("p_mime_type", uploadMimeType)
                        if (visibility == "custom") {
                            put("p_viewer_user_ids", JsonArray(customAudienceUserIds.map(::JsonPrimitive)))
                        }
                    }
                ).decodeAs<String>()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                try {
                    bucket.delete(path)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Keep the original registration error; cleanup is best effort.
                }
                throw error
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (uploadedPath != null) {
                try {
                    client.storage.from(BUCKET).delete(uploadedPath!!)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The scheduled cleanup worker handles registered expired stories.
                }
            }
            throw error
        } finally {
            overlayTemp?.delete()
            videoTemp?.delete()
            temp.delete()
        }
    }

    suspend fun createPostShareStory(
        postId: String,
        caption: String,
        visibility: String,
        customAudienceUserIds: Set<String> = emptySet()
    ): String {
        require(postId.isNotBlank()) { "The original post is unavailable." }
        require(caption.length <= 1000) { "Story captions can contain up to 1,000 characters." }
        require(visibility in setOf("public", "friends", "followers", "only_me", "custom")) {
            "Choose a valid story audience."
        }
        require(visibility != "custom" || customAudienceUserIds.size in 1..500) {
            "Choose between 1 and 500 friends for your custom Story audience."
        }
        require(currentUserId() != null) { "Please sign in again." }
        val function = if (visibility == "custom") {
            "nexo_stories_create_post_share_custom"
        } else "nexo_stories_create_post_share"
        return NexoSupabase.client.postgrest.rpc(
            function,
            buildJsonObject {
                put("p_post_id", postId)
                put("p_caption", caption.trim())
                put("p_visibility", if (visibility == "custom") "friends" else visibility)
                if (visibility == "custom") {
                    put("p_viewer_user_ids", JsonArray(customAudienceUserIds.map(::JsonPrimitive)))
                }
            }
        ).decodeAs<String>()
    }

    suspend fun getSignedMediaUrl(path: String): String {
        require(path.isNotBlank()) { "Story media is unavailable." }
        val client = NexoSupabase.client
        val accountSlotId = NexoSupabase.activeAccountSlotId()
        val userId = client.auth.currentUserOrNull()?.id ?: error("Please sign in again.")
        val url = client.storage
            .from(BUCKET)
            .createSignedUrl(path, expiresIn = 30.minutes)
        check(NexoSupabase.isCurrentAccount(client, accountSlotId, userId)) {
            "The active account changed. Please retry."
        }
        return url
    }

    suspend fun markViewed(storyId: String): Boolean {
        require(storyId.isNotBlank()) { "Invalid story." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_mark_viewed",
            buildJsonObject { put("p_story_id", storyId) }
        ).decodeAs<Boolean>()
    }

    suspend fun loadReactionSummary(storyId: String): List<NexoStoryReactionSummary> {
        require(storyId.isNotBlank()) { "Invalid story." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_get_reactions",
            buildJsonObject { put("p_story_id", storyId) }
        ).decodeList<NexoStoryReactionSummary>()
    }

    suspend fun setReaction(storyId: String, reaction: String?): List<NexoStoryReactionSummary> {
        require(storyId.isNotBlank()) { "Invalid story." }
        require(reaction == null || reaction in setOf("like", "love", "haha", "wow", "sad", "angry")) {
            "Choose a valid reaction."
        }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_set_reaction",
            buildJsonObject {
                put("p_story_id", storyId)
                if (reaction == null) put("p_reaction", JsonNull) else put("p_reaction", reaction)
            }
        ).decodeList<NexoStoryReactionSummary>()
    }

    suspend fun loadViewers(
        storyId: String,
        limit: Int = 50,
        offset: Int = 0
    ): List<NexoStoryViewer> {
        require(storyId.isNotBlank()) { "Invalid story." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_get_viewers",
            buildJsonObject {
                put("p_story_id", storyId)
                put("p_limit", limit.coerceIn(1, 100))
                put("p_offset", offset.coerceAtLeast(0))
            }
        ).decodeList<NexoStoryViewer>()
    }

    suspend fun sendReply(storyId: String, body: String): String {
        require(storyId.isNotBlank()) { "Invalid story." }
        require(body.trim().length in 1..1000) { "Replies must contain 1–1,000 characters." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_reply",
            buildJsonObject {
                put("p_story_id", storyId)
                put("p_body", body.trim())
            }
        ).decodeAs<String>()
    }

    suspend fun loadReplies(storyId: String): List<NexoStoryReply> {
        require(storyId.isNotBlank()) { "Invalid story." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_get_replies",
            buildJsonObject { put("p_story_id", storyId) }
        ).decodeList<NexoStoryReply>()
    }

    suspend fun deleteStory(storyId: String): String {
        require(storyId.isNotBlank()) { "Invalid story." }
        return NexoSupabase.client.postgrest.rpc(
            "nexo_stories_delete",
            buildJsonObject { put("p_story_id", storyId) }
        ).decodeAs<String>()
    }
}
