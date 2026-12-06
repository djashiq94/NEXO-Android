package com.nexo.community

object NexoCommentMediaRules {
    const val MAX_ATTACHMENTS: Int = 4
    const val MAX_FILE_SIZE_BYTES: Int = 25 * 1024 * 1024

    /**
     * The Android composer keeps prepared media bytes in memory while a comment
     * is submitted. Keep the aggregate selection bounded to one per-file cap.
     * The server independently enforces the per-file cap and four-row limit.
     */
    const val MAX_TOTAL_SELECTION_SIZE_BYTES: Long = 25L * 1024L * 1024L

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

    fun isValidSelection(fileSizes: List<Int>): Boolean {
        if (fileSizes.isEmpty() || fileSizes.size > MAX_ATTACHMENTS) return false
        if (fileSizes.any { !isValidFileSize(it) }) return false
        val totalBytes = fileSizes.sumOf { it.toLong() }
        return totalBytes <= MAX_TOTAL_SELECTION_SIZE_BYTES
    }
}
