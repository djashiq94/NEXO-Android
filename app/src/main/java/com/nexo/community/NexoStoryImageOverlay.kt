package com.nexo.community

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream

private val NEXO_STORY_STICKERS = setOf("✨", "🎉", "❤️", "🌈", "🔥", "😂")

internal fun buildNexoStoryOverlayContent(text: String, sticker: String?): String? {
    val safeSticker = sticker?.takeIf { it in NEXO_STORY_STICKERS }
    val safeText = text.trim().take(160)
    return listOfNotNull(safeSticker, safeText.takeIf { it.isNotBlank() })
        .joinToString(" ")
        .takeIf { it.isNotBlank() }
}

internal fun renderNexoStoryImageOverlay(
    sourceFile: File,
    outputFile: File,
    overlayContent: String
) {
    require(overlayContent.isNotBlank()) { "Add overlay text or choose a sticker." }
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

    try {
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
            24f * scale,
            24f * scale,
            backgroundPaint
        )
        val firstBaseline = top + padding - textPaint.fontMetrics.ascent
        visibleLines.forEachIndexed { index, line ->
            canvas.drawText(line, left + padding, firstBaseline + index * lineHeight, textPaint)
        }

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, output)) {
                "The edited Story photo could not be saved."
            }
            output.flush()
        }
        require(outputFile.length() in 1..(25L * 1024L * 1024L)) {
            "The edited Story photo must be 25 MB or smaller."
        }
    } finally {
        bitmap.recycle()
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
