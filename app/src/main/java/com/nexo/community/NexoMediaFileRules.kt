package com.nexo.community

/**
 * Lightweight client-side media integrity checks. Server-side authorization and
 * Storage policies remain authoritative; this only rejects obvious MIME/header mismatches.
 */
object NexoMediaFileRules {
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

    fun isValidSize(sizeBytes: Int): Boolean =
        sizeBytes in 1..MAX_FILE_SIZE_BYTES

    fun hasValidSignature(mimeType: String, header: ByteArray): Boolean {
        fun startsWith(vararg expected: Int): Boolean =
            header.size >= expected.size && expected.indices.all { index ->
                (header[index].toInt() and 0xff) == expected[index]
            }

        return when (mimeType.lowercase()) {
            "image/jpeg" -> startsWith(0xff, 0xd8, 0xff)
            "image/png" -> startsWith(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)
            "image/webp" -> header.size >= 12 &&
                startsWith(0x52, 0x49, 0x46, 0x46) &&
                header.sliceArray(8..11).contentEquals(byteArrayOf(0x57, 0x45, 0x42, 0x50))
            "image/gif" -> header.size >= 6 &&
                startsWith(0x47, 0x49, 0x46, 0x38) &&
                ((header[4].toInt() and 0xff) == 0x37 || (header[4].toInt() and 0xff) == 0x39) &&
                (header[5].toInt() and 0xff) == 0x61
            "video/mp4" -> header.size >= 12 &&
                header.sliceArray(4..7).contentEquals(byteArrayOf(0x66, 0x74, 0x79, 0x70))
            else -> false
        }
    }

    fun isValidContent(mimeType: String, bytes: ByteArray): Boolean =
        isSupportedMimeType(mimeType) &&
            isValidSize(bytes.size) &&
            hasValidSignature(mimeType, bytes.copyOfRange(0, minOf(bytes.size, 12)))
}
