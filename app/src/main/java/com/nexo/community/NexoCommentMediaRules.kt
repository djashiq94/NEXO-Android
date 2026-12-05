package com.nexo.community

object NexoCommentMediaRules {
    const val MAX_FILE_SIZE_BYTES: Int = 25 * 1024 * 1024

    val supportedMimeTypes: Set<String> = setOf(
        "image/jpeg",
        "image/png",
        "image/webp",
        "image/gif",
        "video/mp4"
    )

    fun isSupportedMimeType(mimeType: String): Boolean =
        mimeType.lowercase() in supportedMimeTypes

    fun mediaTypeFor(mimeType: String): String? = when {
        !isSupportedMimeType(mimeType) -> null
        mimeType.lowercase().startsWith("image/") -> "image"
        mimeType.lowercase() == "video/mp4" -> "video"
        else -> null
    }

    fun isValidFileSize(sizeBytes: Int): Boolean =
        sizeBytes in 1..MAX_FILE_SIZE_BYTES
}
