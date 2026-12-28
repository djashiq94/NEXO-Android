package com.nexo.community

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

internal object NexoMessengerPhotoSaver {
    private const val MAX_IMAGE_BYTES = 50L * 1024L * 1024L
    private const val PREFERENCES = "nexo_messenger_saved_photos"

    fun wasSaved(context: Context, attachmentId: String): Boolean =
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getBoolean(attachmentId, false)

    fun markSaved(context: Context, attachmentId: String) {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(attachmentId, true)
            .apply()
    }

    suspend fun save(
        context: Context,
        signedUrl: String,
        fileName: String?,
        mimeType: String?
    ): Uri = withContext(Dispatchers.IO) {
        require(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Automatic photo saving requires Android 10 or later."
        }
        require(signedUrl.startsWith("https://")) { "Invalid photo URL." }
        require(mimeType != null && mimeType in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) {
            "Unsupported photo format."
        }

        val safeName = fileName.orEmpty()
            .substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .take(100)
            .ifBlank { "NEXO_${System.currentTimeMillis()}.jpg" }

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, safeName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/NEXO")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val resolver = context.contentResolver
        val destination = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create a gallery item.")

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(signedUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            check(connection.responseCode in 200..299) { "Photo download failed." }
            val contentLength = connection.contentLengthLong
            require(contentLength <= MAX_IMAGE_BYTES || contentLength < 0) {
                "Photo exceeds the 50 MB limit."
            }

            resolver.openOutputStream(destination, "w")?.use { output ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_IMAGE_BYTES) { "Photo exceeds the 50 MB limit." }
                        output.write(buffer, 0, count)
                    }
                }
            } ?: error("Could not write the photo to your gallery.")

            resolver.update(
                destination,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null
            )
            destination
        } catch (error: Exception) {
            resolver.delete(destination, null, null)
            throw error
        } finally {
            connection?.disconnect()
        }
    }
}
