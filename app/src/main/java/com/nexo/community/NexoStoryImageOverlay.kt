package com.nexo.community

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

private val NEXO_STORY_STICKERS = setOf("✨", "🎉", "❤️", "🌈", "🔥", "😂")

data class NexoStoryPhotoEdits(
    val overlayContent: String?,
    val rotationDegrees: Int,
    val cropMode: String,
    val filter: String = "original"
)

internal fun buildNexoStoryOverlayContent(text: String, sticker: String?): String? {
    val safeSticker = sticker?.takeIf { it in NEXO_STORY_STICKERS }
    val safeText = text.trim().take(160)
    return listOfNotNull(safeSticker, safeText.takeIf { it.isNotBlank() })
        .joinToString(" ")
        .takeIf { it.isNotBlank() }
}

internal fun buildNexoStoryPhotoEdits(
    text: String,
    sticker: String?,
    rotationDegrees: Int,
    cropMode: String,
    filter: String = "original"
): NexoStoryPhotoEdits? {
    require(rotationDegrees in setOf(0, 90, 180, 270)) { "Choose a valid photo rotation." }
    nexoStoryCropAspectRatio(cropMode)
    require(filter in setOf("original", "monochrome", "invert")) {
        "Choose a supported Story photo effect."
    }
    val overlay = buildNexoStoryOverlayContent(text, sticker)
    return if (overlay == null && rotationDegrees == 0 && cropMode == "original" && filter == "original") {
        null
    } else {
        NexoStoryPhotoEdits(overlay, rotationDegrees, cropMode, filter)
    }
}

internal fun nexoStoryCropAspectRatio(cropMode: String): Float? = when (cropMode) {
    "original" -> null
    "square" -> 1f
    "portrait" -> 9f / 16f
    "landscape" -> 16f / 9f
    else -> throw IllegalArgumentException("Choose a supported photo crop.")
}

data class NexoStoryVideoCrop(
    val left: Float,
    val right: Float,
    val bottom: Float,
    val top: Float
)

internal fun buildNexoStoryVideoCrop(
    sourceWidth: Int,
    sourceHeight: Int,
    rotationDegrees: Int,
    cropMode: String
): NexoStoryVideoCrop? {
    val targetRatio = nexoStoryCropAspectRatio(cropMode) ?: return null
    require(sourceWidth > 0 && sourceHeight > 0) { "Video dimensions must be positive." }
    require(rotationDegrees in setOf(0, 90, 180, 270)) { "Choose a supported video orientation." }
    val displayWidth = if (rotationDegrees == 90 || rotationDegrees == 270) sourceHeight else sourceWidth
    val displayHeight = if (rotationDegrees == 90 || rotationDegrees == 270) sourceWidth else sourceHeight
    val sourceRatio = displayWidth.toFloat() / displayHeight.toFloat()
    return if (sourceRatio > targetRatio) {
        val halfWidth = (targetRatio / sourceRatio).coerceIn(0.01f, 1f)
        NexoStoryVideoCrop(-halfWidth, halfWidth, -1f, 1f)
    } else {
        val halfHeight = (sourceRatio / targetRatio).coerceIn(0.01f, 1f)
        NexoStoryVideoCrop(-1f, 1f, -halfHeight, halfHeight)
    }
}

internal fun renderNexoStoryImageOverlay(
    sourceFile: File,
    outputFile: File,
    overlayContent: String?,
    rotationDegrees: Int = 0,
    cropMode: String = "original",
    filter: String = "original"
) {
    require(rotationDegrees in setOf(0, 90, 180, 270)) { "Choose a valid photo rotation." }
    require(filter in setOf("original", "monochrome", "invert")) {
        "Choose a supported Story photo effect."
    }
    val cropRatio = nexoStoryCropAspectRatio(cropMode)
    require(overlayContent == null || overlayContent.isNotBlank()) {
        "Add overlay text or choose a sticker."
    }
    require(sourceFile.isFile && sourceFile.length() > 0L) { "The selected photo is unavailable." }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "The selected photo could not be decoded." }

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 2048 || bounds.outHeight / sampleSize > 2048) {
        sampleSize *= 2
    }
    val decoded = BitmapFactory.decodeFile(
        sourceFile.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sampleSize }
    ) ?: throw IllegalArgumentException("The selected photo could not be decoded.")
    val bitmap = decoded.copy(Bitmap.Config.ARGB_8888, true) ?: run {
        decoded.recycle()
        throw IllegalStateException("The selected photo could not be prepared for editing.")
    }
    if (bitmap !== decoded) decoded.recycle()

    val exifRotation = runCatching { ExifInterface(sourceFile.absolutePath).rotationDegrees }
        .getOrDefault(0)
    val totalRotation = (exifRotation + rotationDegrees) % 360
    var workingBitmap = bitmap
    try {
        if (totalRotation != 0) {
            val rotated = Bitmap.createBitmap(
                workingBitmap, 0, 0, workingBitmap.width, workingBitmap.height,
                Matrix().apply { postRotate(totalRotation.toFloat()) }, true
            )
            if (rotated !== workingBitmap && workingBitmap !== bitmap) workingBitmap.recycle()
            workingBitmap = rotated
        }

        if (cropRatio != null) {
            val currentRatio = workingBitmap.width.toFloat() / workingBitmap.height.toFloat()
            val cropWidth: Int
            val cropHeight: Int
            if (currentRatio > cropRatio) {
                cropHeight = workingBitmap.height
                cropWidth = (cropHeight * cropRatio).roundToInt().coerceIn(1, workingBitmap.width)
            } else {
                cropWidth = workingBitmap.width
                cropHeight = (cropWidth / cropRatio).roundToInt().coerceIn(1, workingBitmap.height)
            }
            val cropLeft = (workingBitmap.width - cropWidth) / 2
            val cropTop = (workingBitmap.height - cropHeight) / 2
            val cropped = Bitmap.createBitmap(workingBitmap, cropLeft, cropTop, cropWidth, cropHeight)
            if (cropped !== workingBitmap && workingBitmap !== bitmap) workingBitmap.recycle()
            workingBitmap = cropped
        }

        if (filter != "original") {
            val filtered = Bitmap.createBitmap(
                workingBitmap.width,
                workingBitmap.height,
                Bitmap.Config.ARGB_8888
            )
            val colorMatrix = when (filter) {
                "monochrome" -> ColorMatrix().apply { setSaturation(0f) }
                "invert" -> ColorMatrix(
                    floatArrayOf(
                        -1f, 0f, 0f, 0f, 255f,
                        0f, -1f, 0f, 0f, 255f,
                        0f, 0f, -1f, 0f, 255f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                else -> throw IllegalArgumentException("Choose a supported Story photo effect.")
            }
            Canvas(filtered).drawBitmap(
                workingBitmap,
                0f,
                0f,
                Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = ColorMatrixColorFilter(colorMatrix)
                }
            )
            if (workingBitmap !== bitmap) workingBitmap.recycle()
            workingBitmap = filtered
        }

        if (overlayContent != null) drawStoryTextOverlay(workingBitmap, overlayContent)

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { output ->
            check(workingBitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                "The edited Story photo could not be saved."
            }
            output.flush()
        }
        require(outputFile.length() in 1..(25L * 1024L * 1024L)) {
            "The edited Story photo must be 25 MB or smaller."
        }
    } finally {
        if (workingBitmap !== bitmap) workingBitmap.recycle()
        bitmap.recycle()
    }
}

private fun drawStoryTextOverlay(bitmap: Bitmap, overlayContent: String) {
    val canvas = Canvas(bitmap)
    val scale = (bitmap.width / 1080f).coerceAtLeast(0.75f)
    val padding = 28f * scale
    val margin = bitmap.width * 0.055f
    val maxTextWidth = (bitmap.width - margin * 2f - padding * 2f).coerceAtLeast(80f)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = (bitmap.width * 0.052f).coerceIn(30f, 72f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(3f * scale, 0f, 2f * scale, android.graphics.Color.BLACK)
    }
    val lines = wrapStoryOverlayLines(overlayContent, textPaint, maxTextWidth)
    val visibleLines = lines.take(4).toMutableList()
    if (lines.size > 4 && visibleLines.isNotEmpty()) {
        var last = visibleLines.last()
        while (last.isNotEmpty() && textPaint.measureText("$last…") > maxTextWidth) {
            last = last.dropLast(1)
        }
        visibleLines[visibleLines.lastIndex] = "$last…"
    }
    val lineHeight = textPaint.fontMetrics.run { descent - ascent } * 1.08f
    val boxWidth = (visibleLines.maxOfOrNull(textPaint::measureText) ?: 0f) + padding * 2f
    val boxHeight = lineHeight * visibleLines.size + padding * 2f
    val left = ((bitmap.width - boxWidth) / 2f).coerceAtLeast(margin)
    val top = (bitmap.height - margin - boxHeight).coerceAtLeast(margin)
    val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(176, 8, 13, 25)
        style = Paint.Style.FILL
    }
    canvas.drawRoundRect(
        RectF(left, top, left + boxWidth, top + boxHeight),
        24f * scale, 24f * scale, backgroundPaint
    )
    val firstBaseline = top + padding - textPaint.fontMetrics.ascent
    visibleLines.forEachIndexed { index, line ->
        canvas.drawText(line, left + padding, firstBaseline + index * lineHeight, textPaint)
    }
}

private fun wrapStoryOverlayLines(text: String, paint: Paint, maxWidth: Float): List<String> {
    val result = mutableListOf<String>()
    var current = ""
    fun flush() {
        if (current.isNotBlank()) result += current
        current = ""
    }
    text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { word ->
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (paint.measureText(candidate) <= maxWidth) {
            current = candidate
            return@forEach
        }
        flush()
        if (paint.measureText(word) <= maxWidth) {
            current = word
        } else {
            var chunk = ""
            word.forEach { character ->
                val next = chunk + character
                if (chunk.isNotEmpty() && paint.measureText(next) > maxWidth) {
                    result += chunk
                    chunk = character.toString()
                } else {
                    chunk = next
                }
            }
            current = chunk
        }
    }
    flush()
    return result.ifEmpty { listOf(text.take(40)) }
}
